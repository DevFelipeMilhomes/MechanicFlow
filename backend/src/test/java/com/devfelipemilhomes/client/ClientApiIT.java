package com.devfelipemilhomes.client;

import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.ParameterizedTest;
import com.devfelipemilhomes.support.CrudApiContract;
import org.junit.jupiter.api.Test;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ClientApiIT extends CrudApiContract {
    @Override protected boolean requiresPrivacyRequestForDeletion() { return true; }
    protected String path() { return "/api/clients"; }
    protected String displayField() { return "name"; }
    protected String originalValue() { return "Oficina Alfa"; }
    protected String changedValue() { return "Oficina Beta"; }

    protected String validBody() {
        return """
                {"name":"Oficina Alfa","cpf":"00000000191","phone":"11900000000","email":"teste@example.invalid"}
                """;
    }

    protected String changedBody() {
        return validBody().replace(originalValue(), changedValue());
    }

    protected long seed() {
        return db.queryForObject("""
                INSERT INTO client(name,cpf,phone,email) VALUES ('Oficina Alfa','00000000191','11900000000','teste@example.invalid')
                RETURNING id
                """, Long.class);
    }

    @ParameterizedTest
    @CsvSource({"name,Ausente", "email,teste", "phone,119"})
    void excludesRecordsThatDoNotMatchTheFilter(String field, String value) throws Exception {
        seed();

        mvc.perform(as(MANAGER, get(path()).param(field, value)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void combinesPartialAndExactSearchFilters() throws Exception {
        long id = seed();
        var query = get(path()).param("name", "CINA").param("cpf", "00000000191").param("phone", "11900000000").param("email", "TESTE@example.invalid");

        mvc.perform(as(MANAGER, query)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].id").value((int) id));
        mvc.perform(as(MANAGER, get(path()).param("cpf", "0000")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }
}
