package com.devfelipemilhomes.professional;

import java.util.stream.Stream;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.ParameterizedTest;
import com.devfelipemilhomes.support.CrudApiContract;
import org.junit.jupiter.api.Test;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ProfessionalApiIT extends CrudApiContract {
    protected String path() { return "/api/professionals"; }
    protected String displayField() { return "name"; }
    protected String originalValue() { return "Oficina Alfa"; }
    protected String changedValue() { return "Oficina Beta"; }

    protected String validBody() {
        return """
                {"name":"Oficina Alfa","cpf":"00000000191","phone":"11900000000","email":"teste@example.invalid","roleIds":[]}
                """;
    }

    protected String changedBody() {
        return validBody().replace(originalValue(), changedValue());
    }

    protected long seed() {
        return db.queryForObject("""
                INSERT INTO professional(name,cpf,phone,email) VALUES ('Oficina Alfa','00000000191','11900000000','teste@example.invalid')
                RETURNING id
                """, Long.class);
    }

    protected static Stream<String> readers() {
        return Stream.of(MANAGER);
    }

    @Test
    void rejectsReadByReceptionist() throws Exception {
        mvc.perform(as("RECEPCIONISTA", get(path()))).andExpect(status().isForbidden());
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

    @Test
    void assignsAndRemovesRolesAcrossRequests() throws Exception {
        long id = seed();
        long role = db.queryForObject("INSERT INTO role(name) VALUES ('TECNICO') RETURNING id", Long.class);
        String url = path() + "/" + id;

        mvc.perform(as(MANAGER, post(url + "/roles")).content("{\"roleId\":" + role + "}"))
                .andExpect(status().isAccepted());
        mvc.perform(as(MANAGER, get(url))).andExpect(jsonPath("$.roles[0].name").value("TECNICO"));

        mvc.perform(as(MANAGER, delete(url + "/roles/" + role))).andExpect(status().isNoContent());
        mvc.perform(as(MANAGER, get(url))).andExpect(jsonPath("$.roles").isEmpty());
    }

    @Test
    void replacesRolesAndPreservesThemWhenNextUpdateIsRejected() throws Exception {
        long id = seed();
        long oldRole = db.queryForObject("INSERT INTO role(name) VALUES ('ANTES') RETURNING id", Long.class);
        long newRole = db.queryForObject("INSERT INTO role(name) VALUES ('DEPOIS') RETURNING id", Long.class);
        db.update("INSERT INTO professional_role(professional_id, role_id) VALUES (?, ?)", id, oldRole);
        String url = path() + "/" + id;

        mvc.perform(as(MANAGER, put(url)).content(changedBody().replace("[]", "[" + newRole + "]")))
                .andExpect(status().isNoContent());
        mvc.perform(as(MANAGER, put(url)).content(validBody().replace("[]", "[-1]")))
                .andExpect(status().isNotFound());

        mvc.perform(as(MANAGER, get(url))).andExpect(jsonPath("$.roles.length()").value(1))
                .andExpect(jsonPath("$.roles[0].name").value("DEPOIS"))
                .andExpect(jsonPath("$.name").value(changedValue()));
    }

    @Test
    void unknownRoleOrProfessionalReturnsNotFound() throws Exception {
        long id = seed();
        mvc.perform(as(MANAGER, post(path() + "/" + id + "/roles")).content("{\"roleId\":-1}"))
                .andExpect(status().isNotFound());
        mvc.perform(as(MANAGER, delete(path() + "/-1/roles/1"))).andExpect(status().isNotFound());
    }

}
