package com.devfelipemilhomes.serviceItem;

import com.devfelipemilhomes.support.PostgresITSupport;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ServiceItemApiIT extends PostgresITSupport {
    private static final String PATH = "/api/serviceItems";
    private static final String BODY = "{" + "\"name\":\"Troca de filtro\",\"description\":\"Motor\",\"basePrice\":20.00}";

    private long seed(String name, int price) {
        return db.queryForObject("INSERT INTO service_item(name,description,base_price) VALUES (?, 'Motor', ?) RETURNING id", Long.class, name, price);
    }

    @Test
    void managerCanCreateUpdateAndDeleteWhileOtherRolesCanRead() throws Exception {
        var response = mvc.perform(post(PATH).header("Authorization", bearer("GERENTE", "mechanicflow.api"))
                .contentType("application/json").content(BODY)).andExpect(status().isCreated()).andReturn().getResponse();
        String location = response.getHeader("Location");
        assertThat(location).matches("http://localhost/api/serviceItems/[0-9]+");
        mvc.perform(get(location).header("Authorization", bearer("MECANICO", "mechanicflow.api")))
                .andExpect(jsonPath("$.name").value("troca de filtro"))
                .andExpect(jsonPath("$.basePrice").value(20.00));
        mvc.perform(put(location).header("Authorization", bearer("GERENTE", "mechanicflow.api"))
                .contentType("application/json").content(BODY.replace("Troca de filtro", "Troca de óleo")))
                .andExpect(status().isNoContent());
        mvc.perform(get(location).header("Authorization", bearer("RECEPCIONISTA", "mechanicflow.api")))
                .andExpect(jsonPath("$.name").value("troca de óleo"));
        mvc.perform(delete(location).header("Authorization", bearer("GERENTE", "mechanicflow.api")))
                .andExpect(status().isNoContent());
        mvc.perform(get(location).header("Authorization", bearer("GERENTE", "mechanicflow.api")))
                .andExpect(status().isNotFound());
    }

    @Test
    void searchUsesPartialCaseInsensitiveTextAndExactPrice() throws Exception {
        seed("troca de filtro", 20);
        seed("alinhamento", 30);
        mvc.perform(get(PATH).header("Authorization", bearer("MECANICO", "mechanicflow.api"))
                .param("name", "FILTRO").param("description", "mot").param("basePrice", "20.00"))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("troca de filtro"));
        mvc.perform(get(PATH).header("Authorization", bearer("MECANICO", "mechanicflow.api"))
                .param("basePrice", "20.01"))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void duplicateInvalidAndUnauthorizedChangesAreRejected() throws Exception {
        long id = seed("troca de filtro", 20);
        mvc.perform(post(PATH).header("Authorization", bearer("GERENTE", "mechanicflow.api"))
                .contentType("application/json").content(BODY)).andExpect(status().isConflict());
        mvc.perform(post(PATH).header("Authorization", bearer("GERENTE", "mechanicflow.api"))
                .contentType("application/json").content("{" + "\"name\":\"X\",\"basePrice\":-1}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get(PATH)).andExpect(status().isUnauthorized());
        mvc.perform(get(PATH).header("Authorization", bearer("GERENTE", "openid"))).andExpect(status().isForbidden());
        mvc.perform(delete(PATH + "/" + id).header("Authorization", bearer("MECANICO", "mechanicflow.api")))
                .andExpect(status().isForbidden());
        assertThat(db.queryForObject("SELECT count(*) FROM service_item", Integer.class)).isOne();
    }

    @Test
    void databaseKeepsUniqueNameAndNonnegativePrice() {
        seed("troca de filtro", 20);
        assertThatThrownBy(() -> seed("troca de filtro", 30)).isInstanceOf(DuplicateKeyException.class);
        assertThatThrownBy(() -> seed("preço inválido", -1)).isInstanceOf(DataIntegrityViolationException.class);
    }
}
