package com.devfelipemilhomes.role;

import com.devfelipemilhomes.support.PostgresITSupport;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class RoleApiIT extends PostgresITSupport {
    private static final String PATH = "/api/roles";

    private long seed(String name) {
        return db.queryForObject("INSERT INTO role(name,description) VALUES (?, 'Acesso') RETURNING id", Long.class, name);
    }

    @Test
    void managerCanCreateListUpdateAndDeleteRoles() throws Exception {
        var response = mvc.perform(post(PATH).header("Authorization", bearer("GERENTE", "mechanicflow.api"))
                .contentType("application/json").content("{" + "\"name\":\"estoquista\",\"description\":\"Estoque\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse();
        String location = response.getHeader("Location");
        assertThat(location).matches("http://localhost/api/roles/[0-9]+");
        mvc.perform(get(location).header("Authorization", bearer("GERENTE", "mechanicflow.api")))
                .andExpect(jsonPath("$.name").value("ESTOQUISTA"));
        mvc.perform(get(PATH).header("Authorization", bearer("GERENTE", "mechanicflow.api")))
                .andExpect(jsonPath("$[0].name").value("ESTOQUISTA"));
        mvc.perform(put(location).header("Authorization", bearer("GERENTE", "mechanicflow.api"))
                .contentType("application/json").content("{" + "\"name\":\"auditor\",\"description\":\"Auditoria\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(get(location).header("Authorization", bearer("GERENTE", "mechanicflow.api")))
                .andExpect(jsonPath("$.name").value("AUDITOR"));
        mvc.perform(delete(location).header("Authorization", bearer("GERENTE", "mechanicflow.api")))
                .andExpect(status().isNoContent());
        mvc.perform(get(location).header("Authorization", bearer("GERENTE", "mechanicflow.api")))
                .andExpect(status().isNotFound());
    }

    @Test
    void duplicateAndInvalidRoleAreRejected() throws Exception {
        seed("ESTOQUISTA");
        mvc.perform(post(PATH).header("Authorization", bearer("GERENTE", "mechanicflow.api"))
                .contentType("application/json").content("{" + "\"name\":\"estoquista\"}"))
                .andExpect(status().isConflict());
        mvc.perform(post(PATH).header("Authorization", bearer("GERENTE", "mechanicflow.api"))
                .contentType("application/json").content("{" + "\"name\":\" \"}"))
                .andExpect(status().isBadRequest());
        assertThat(db.queryForObject("SELECT count(*) FROM role", Integer.class)).isOne();
    }

    @Test
    void onlyManagerWithApiScopeCanReadOrChangeRoles() throws Exception {
        long id = seed("ESTOQUISTA");
        mvc.perform(get(PATH)).andExpect(status().isUnauthorized());
        mvc.perform(get(PATH).header("Authorization", bearer("GERENTE", "openid"))).andExpect(status().isForbidden());
        mvc.perform(get(PATH + "/" + id).header("Authorization", bearer("MECANICO", "mechanicflow.api")))
                .andExpect(status().isForbidden());
        mvc.perform(delete(PATH + "/" + id).header("Authorization", bearer("MECANICO", "mechanicflow.api")))
                .andExpect(status().isForbidden());
        assertThatThrownBy(() -> seed("ESTOQUISTA")).isInstanceOf(DuplicateKeyException.class);
        assertThatThrownBy(() -> db.update("INSERT INTO role(name) VALUES (' ')"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
