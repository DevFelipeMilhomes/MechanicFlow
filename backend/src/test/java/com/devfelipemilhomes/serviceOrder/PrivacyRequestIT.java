package com.devfelipemilhomes.serviceOrder;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PrivacyRequestIT extends ServiceOrderITSupport {
    @Test
    void receptionistRegistersRequestAndManagerDecidesOnceWithoutAutomaticErasure() throws Exception {
        String body = "{\"subjectType\":\"CLIENT\",\"subjectId\":" + client
                + ",\"requestType\":\"ERASURE\",\"details\":\"Pedido recebido presencialmente\"}";
        String location = mvc.perform(post("/api/privacy-requests")
                        .header("Authorization", bearerFor("RECEPCIONISTA", null, "mechanicflow.api"))
                        .contentType("application/json").content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getHeader("Location");
        mvc.perform(post(location + "/decision")
                        .header("Authorization", bearerFor("RECEPCIONISTA", null, "mechanicflow.api"))
                        .contentType("application/json")
                        .content("{\"decision\":\"DENIED\",\"reason\":\"Histórico em análise\"}"))
                .andExpect(status().isForbidden());
        String manager = bearerFor("GERENTE", responsible, "mechanicflow.api");
        mvc.perform(post(location + "/decision").header("Authorization", manager)
                        .contentType("application/json")
                        .content("{\"decision\":\"DENIED\",\"reason\":\"Histórico em análise\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(post(location + "/decision").header("Authorization", manager)
                        .contentType("application/json")
                        .content("{\"decision\":\"APPROVED\",\"reason\":\"Revisão\"}"))
                .andExpect(status().isConflict());
        mvc.perform(get(location).header("Authorization", manager))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("DENIED"));
        assertThat(db.queryForObject("SELECT count(*) FROM client WHERE id=?", Integer.class, client)).isOne();
    }

    @Test
    void approvedErasureExecutesOnlyForUnreferencedClient() throws Exception {
        String manager = bearerFor("GERENTE", responsible, "mechanicflow.api");
        String body = "{\"subjectType\":\"CLIENT\",\"subjectId\":" + client
                + ",\"requestType\":\"ERASURE\",\"details\":\"Pedido do titular\"}";
        String location = mvc.perform(post("/api/privacy-requests").header("Authorization", manager)
                .contentType("application/json").content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getHeader("Location");
        mvc.perform(post(location + "/execute-erasure").header("Authorization", manager))
                .andExpect(status().isConflict());
        mvc.perform(post(location + "/decision").header("Authorization", manager)
                .contentType("application/json")
                .content("{\"decision\":\"APPROVED\",\"reason\":\"Sem vínculo histórico\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(post(location + "/execute-erasure").header("Authorization", manager))
                .andExpect(status().isNoContent());
        assertThat(db.queryForObject("SELECT count(*) FROM client WHERE id=?", Integer.class, client)).isZero();
        mvc.perform(get(location).header("Authorization", manager))
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    void relatedOrderBlocksApprovedErasureWithoutPartialWrites() throws Exception {
        long orderId = order(responsible);
        String manager = bearerFor("GERENTE", responsible, "mechanicflow.api");
        String location = mvc.perform(post("/api/privacy-requests").header("Authorization", manager)
                .contentType("application/json")
                .content("{\"subjectType\":\"CLIENT\",\"subjectId\":" + client
                        + ",\"requestType\":\"ERASURE\",\"details\":\"Pedido do titular\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getHeader("Location");
        mvc.perform(post(location + "/decision").header("Authorization", manager)
                .contentType("application/json")
                .content("{\"decision\":\"APPROVED\",\"reason\":\"Análise inicial\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(post(location + "/execute-erasure").header("Authorization", manager))
                .andExpect(status().isConflict());
        assertThat(db.queryForObject("SELECT count(*) FROM client WHERE id=?", Integer.class, client)).isOne();
        assertThat(db.queryForObject("SELECT count(*) FROM service_order WHERE id=?", Integer.class, orderId)).isOne();
        mvc.perform(get(location).header("Authorization", manager))
                .andExpect(jsonPath("$.status").value("APPROVED"));
    }
}
