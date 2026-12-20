package com.devfelipemilhomes.part;

import com.devfelipemilhomes.support.PostgresITSupport;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PartApiIT extends PostgresITSupport {
    private static final String PATH = "/api/parts";
    private static final String BODY = """
            {"name":"Filtro de óleo","description":"Motor","unitPrice":43.50}
            """;

    private long seed(String name) {
        return db.queryForObject("INSERT INTO part(name,description,unit_price) VALUES (?, 'Motor', 43.50) RETURNING id", Long.class, name);
    }

    @Test
    void managerCanCreateReadUpdateAndDelete() throws Exception {
        var response = mvc.perform(post(PATH).header("Authorization", bearer("GERENTE", "mechanicflow.api"))
                .contentType("application/json").content(BODY)).andExpect(status().isCreated()).andReturn().getResponse();
        String location = response.getHeader("Location");
        assertThat(location).matches("http://localhost/api/parts/[0-9]+");

        mvc.perform(get(location).header("Authorization", bearer("MECANICO", "mechanicflow.api")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("filtro de óleo"))
                .andExpect(jsonPath("$.unitPrice").value(43.50));
        mvc.perform(put(location).header("Authorization", bearer("GERENTE", "mechanicflow.api"))
                .contentType("application/json").content(BODY.replace("Filtro de óleo", "Filtro de ar")))
                .andExpect(status().isNoContent());
        mvc.perform(get(location).header("Authorization", bearer("RECEPCIONISTA", "mechanicflow.api")))
                .andExpect(jsonPath("$.name").value("filtro de ar"));
        mvc.perform(delete(location).header("Authorization", bearer("GERENTE", "mechanicflow.api")))
                .andExpect(status().isNoContent());
        mvc.perform(get(location).header("Authorization", bearer("GERENTE", "mechanicflow.api")))
                .andExpect(status().isNotFound());
    }

    @Test
    void searchCombinesCaseInsensitiveTextAndExactPrice() throws Exception {
        seed("filtro de óleo");
        seed("correia");
        mvc.perform(get(PATH).header("Authorization", bearer("MECANICO", "mechanicflow.api"))
                .param("name", "ÓLEO").param("description", "mot").param("unitPrice", "43.50"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("filtro de óleo"));
        mvc.perform(get(PATH).header("Authorization", bearer("MECANICO", "mechanicflow.api"))
                .param("unitPrice", "43.51"))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void invalidAndDuplicateNamesDoNotCreateAnotherPart() throws Exception {
        seed("filtro de óleo");
        mvc.perform(post(PATH).header("Authorization", bearer("GERENTE", "mechanicflow.api"))
                .contentType("application/json").content(BODY)).andExpect(status().isConflict());
        mvc.perform(post(PATH).header("Authorization", bearer("GERENTE", "mechanicflow.api"))
                .contentType("application/json").content("{" + "\"name\":\" \",\"unitPrice\":-1}"))
                .andExpect(status().isBadRequest());
        assertThat(db.queryForObject("SELECT count(*) FROM part", Integer.class)).isOne();
    }

    @Test
    void authorizationAndDatabaseConstraintsProtectParts() throws Exception {
        long id = seed("filtro de óleo");
        mvc.perform(get(PATH)).andExpect(status().isUnauthorized());
        mvc.perform(get(PATH).header("Authorization", bearer("GERENTE", "openid"))).andExpect(status().isForbidden());
        mvc.perform(delete(PATH + "/" + id).header("Authorization", bearer("MECANICO", "mechanicflow.api")))
                .andExpect(status().isForbidden());
        assertThatThrownBy(() -> seed("filtro de óleo")).isInstanceOf(DuplicateKeyException.class);
        assertThatThrownBy(() -> db.update("INSERT INTO part(name,unit_price) VALUES ('negativo',-1)"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
