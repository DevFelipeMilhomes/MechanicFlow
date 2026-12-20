package com.devfelipemilhomes.appUser;

import com.devfelipemilhomes.support.PostgresITSupport;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class UserApiIT extends PostgresITSupport {
    private long professional() {
        return db.queryForObject("""
                INSERT INTO professional(name,cpf,phone,email)
                VALUES ('Profissional teste','00000000191','11900000000','profissional@example.invalid') RETURNING id
                """, Long.class);
    }

    @Test
    void managerCreatesNormalizedUserWithEncodedPasswordAndReadsPublicFields() throws Exception {
        long professionalId = professional();
        long roleId = db.queryForObject("INSERT INTO role(name) VALUES ('GERENTE') RETURNING id", Long.class);
        db.update("INSERT INTO professional_role(professional_id,role_id) VALUES (?,?)", professionalId, roleId);
        String body = "{" + "\"username\":\"  Alice  \",\"password\":\"secret123\",\"ProfessionalId\":" + professionalId
                + ",\"email\":\"alice@example.invalid\"}";

        var response = mvc.perform(post("/api/users").header("Authorization", bearer("GERENTE", "mechanicflow.api"))
                .contentType("application/json").content(body)).andExpect(status().isCreated()).andReturn().getResponse();
        String location = response.getHeader("Location");
        assertThat(location).matches("http://localhost/api/users/[0-9]+");
        mvc.perform(get(location).header("Authorization", bearer("GERENTE", "mechanicflow.api")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.username").value("alice"))
                .andExpect(jsonPath("$.professionalId").value((int) professionalId))
                .andExpect(jsonPath("$.roles[0]").value("GERENTE"))
                .andExpect(jsonPath("$.password").doesNotExist());
        assertThat(db.queryForObject("SELECT password_hash FROM app_user WHERE username='alice'", String.class))
                .isNotEqualTo("secret123").isNotBlank();
    }

    @Test
    void duplicateUsernameMissingProfessionalAndInvalidBodyAreRejected() throws Exception {
        long professionalId = professional();
        db.update("INSERT INTO app_user(username,password_hash,professional_id,email) VALUES ('alice','hash',?,'alice@example.invalid')", professionalId);
        String body = "{" + "\"username\":\" ALICE \",\"password\":\"secret123\",\"ProfessionalId\":" + professionalId
                + ",\"email\":\"other@example.invalid\"}";
        mvc.perform(post("/api/users").header("Authorization", bearer("GERENTE", "mechanicflow.api"))
                .contentType("application/json").content(body)).andExpect(status().isConflict());
        mvc.perform(post("/api/users").header("Authorization", bearer("GERENTE", "mechanicflow.api"))
                .contentType("application/json").content(body.replace("ALICE", "bob").replace("\"ProfessionalId\":" + professionalId, "\"ProfessionalId\":999999")))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/users").header("Authorization", bearer("GERENTE", "mechanicflow.api"))
                .contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest());
        assertThat(db.queryForObject("SELECT count(*) FROM app_user", Integer.class)).isOne();
    }

    @Test
    void onlyManagerWithScopeCanUseUserApiAndDatabaseProtectsIdentity() throws Exception {
        long professionalId = professional();
        long otherProfessionalId = db.queryForObject("""
                INSERT INTO professional(name,cpf,phone,email)
                VALUES ('Outro profissional','00000000272','11900000001','outro@example.invalid') RETURNING id
                """, Long.class);
        mvc.perform(get("/api/users/1")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users/1").header("Authorization", bearer("GERENTE", "openid")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/users/1").header("Authorization", bearer("MECANICO", "mechanicflow.api")))
                .andExpect(status().isForbidden());
        db.update("INSERT INTO app_user(username,password_hash,professional_id,email) VALUES ('alice','hash',?,'alice@example.invalid')", professionalId);
        assertThatThrownBy(() -> db.update("INSERT INTO app_user(username,password_hash,professional_id,email) VALUES ('alice','hash',?,'other@example.invalid')", otherProfessionalId))
                .isInstanceOf(DuplicateKeyException.class);
        assertThatThrownBy(() -> db.update("INSERT INTO app_user(username,password_hash,professional_id,email) VALUES ('bob','hash',?,'ALICE@example.invalid')", otherProfessionalId))
                .isInstanceOf(DuplicateKeyException.class);
        assertThatThrownBy(() -> db.update("INSERT INTO app_user(username,password_hash,professional_id,email) VALUES ('bob','hash',?,'bob@example.invalid')", professionalId))
                .isInstanceOf(DuplicateKeyException.class);
        assertThatThrownBy(() -> db.update("DELETE FROM professional WHERE id=?", professionalId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
