package com.devfelipemilhomes.vehicle;

import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.ParameterizedTest;
import com.devfelipemilhomes.support.CrudApiContract;
import org.junit.jupiter.api.Test;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class VehicleApiIT extends CrudApiContract {
    @Override protected boolean requiresPrivacyRequestForDeletion() { return true; }
    protected String path() { return "/api/vehicles"; }
    protected String displayField() { return "brand"; }
    protected String originalValue() { return "Oficina Alfa"; }
    protected String changedValue() { return "Oficina Beta"; }

    protected String validBody() {
        return """
                {"brand":"Oficina Alfa","plate":"abc-1234","model":"Modelo","proprietor":"Teste"}
                """;
    }

    protected String changedBody() {
        return validBody().replace(originalValue(), changedValue());
    }

    protected long seed() {
        return db.queryForObject("""
                INSERT INTO vehicle(brand,plate,model,proprietor) VALUES ('Oficina Alfa','ABC1234','Modelo','Teste')
                RETURNING id
                """, Long.class);
    }

    @ParameterizedTest
    @CsvSource({"brand,Fabricante", "model,Ausente", "proprietor,Outro"})
    void excludesRecordsThatDoNotMatchTheFilter(String field, String value) throws Exception {
        seed();

        mvc.perform(as(MANAGER, get(path()).param(field, value)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void combinesPartialAndExactSearchFilters() throws Exception {
        long id = seed();
        var query = get(path()).param("brand", "CINA").param("plate", "ABC1234").param("model", "DEL").param("proprietor", "EST");

        mvc.perform(as(MANAGER, query)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].id").value((int) id));
        mvc.perform(as(MANAGER, get(path()).param("plate", "ABC1")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void creationNormalizesPlateBeforeCheckingUniqueness() throws Exception {
        mvc.perform(as(MANAGER, post(path())).content(validBody())).andExpect(status().isCreated());

        mvc.perform(as(MANAGER, get(path()).param("plate", "ABC1234")))
                .andExpect(jsonPath("$[0].plate").value("ABC1234"));
        mvc.perform(as(MANAGER, post(path())).content(validBody().replace("abc-1234", "ABC1234")))
                .andExpect(status().isConflict());
    }
}
