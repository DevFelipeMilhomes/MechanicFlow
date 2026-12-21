package com.devfelipemilhomes.serviceOrder;

import com.devfelipemilhomes.support.PostgresITSupport;
import com.nimbusds.jwt.JWTClaimsSet;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ServiceOrderSecurityIT extends PostgresITSupport {
    private String mechanicToken(Long professionalId) throws Exception {
        Instant now = Instant.now();
        var claims = new JWTClaimsSet.Builder().subject("5").issuer("https://issuer.invalid")
                .issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(300)))
                .claim("scope", "mechanicflow.api").claim("roles", List.of("MECANICO"));
        if (professionalId != null) {
            claims.claim("professional_id", professionalId);
        }
        return bearer(claims.build());
    }

    @Test
    void mechanicCreatesOrderAndOnlyResponsibleProfessionalCanUpdateIt() throws Exception {
        long responsible = db.queryForObject("""
                INSERT INTO professional(name,cpf,phone,email)
                VALUES ('Responsavel','00000000191','11900000000','responsavel@example.invalid') RETURNING id
                """, Long.class);
        long other = db.queryForObject("""
                INSERT INTO professional(name,cpf,phone,email)
                VALUES ('Outro','00000000272','11900000001','outro@example.invalid') RETURNING id
                """, Long.class);
        long client = db.queryForObject("""
                INSERT INTO client(name,cpf,phone,email)
                VALUES ('Cliente','00000000353','11900000002','cliente@example.invalid') RETURNING id
                """, Long.class);
        long vehicle = db.queryForObject("""
                INSERT INTO vehicle(plate,brand,model,proprietor)
                VALUES ('ABC1D23','Marca','Modelo','Cliente') RETURNING id
                """, Long.class);
        String body = "{\"vehicleId\":" + vehicle + ",\"clientId\":" + client
                + ",\"reportedProblem\":\"Ruido no motor\",\"odometer\":12000}";

        mvc.perform(post("/api/service-orders").header("Authorization", mechanicToken(null))
                        .contentType("application/json").content(body))
                .andExpect(status().isForbidden());
        assertThat(db.queryForObject("SELECT count(*) FROM service_order", Integer.class)).isZero();

        String location = mvc.perform(post("/api/service-orders")
                        .header("Authorization", mechanicToken(responsible))
                        .contentType("application/json").content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getHeader("Location");
        assertThat(location).isNotBlank();
        long orderId = Long.parseLong(location.substring(location.lastIndexOf('/') + 1));
        assertThat(db.queryForObject("SELECT professional_id FROM service_order WHERE id=?", Long.class, orderId))
                .isEqualTo(responsible);

        String completed = "{\"status\":\"COMPLETED\"}";
        mvc.perform(put(location).header("Authorization", mechanicToken(other))
                        .contentType("application/json").content(completed))
                .andExpect(status().isForbidden());
        assertThat(db.queryForObject("SELECT status FROM service_order WHERE id=?", String.class, orderId))
                .isEqualTo("OPEN");

        mvc.perform(put(location).header("Authorization", mechanicToken(responsible))
                        .contentType("application/json").content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(put(location).header("Authorization", mechanicToken(responsible))
                        .contentType("application/json").content(completed))
                .andExpect(status().isNoContent());
        assertThat(db.queryForObject("SELECT status FROM service_order WHERE id=?", String.class, orderId))
                .isEqualTo("COMPLETED");
    }
}
