package com.devfelipemilhomes.support;

import org.hamcrest.Matchers;
import org.assertj.core.api.Assertions;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

public abstract class CrudApiContract extends PostgresITSupport {
    protected static final String MANAGER = "GERENTE";
    protected abstract String path();
    protected abstract String validBody();
    protected abstract String changedBody();
    protected abstract String displayField();
    protected abstract String originalValue();
    protected abstract String changedValue();
    protected abstract long seed();
    protected boolean requiresPrivacyRequestForDeletion() { return false; }

    protected static Stream<String> readers() {
        return Stream.of("GERENTE", "MECANICO", "RECEPCIONISTA");
    }

    protected MockHttpServletRequestBuilder as(String role, MockHttpServletRequestBuilder request) throws Exception {
        return request.header("Authorization", bearer(role, "mechanicflow.api")).contentType("application/json");
    }

    @ParameterizedTest
    @MethodSource("readers")
    void authorizedRoleCanCreateAndReadResource(String role) throws Exception {
        var request = as(role, post(path())).content(validBody());

        var created = mvc.perform(request).andExpect(status().isCreated()).andReturn().getResponse();
        String location = created.getHeader("Location");

        Assertions.assertThat(location).matches("http://localhost" + path() + "/[0-9]+");
        mvc.perform(as(role, get(location)))
                .andExpect(status().isOk()).andExpect(jsonPath("$." + displayField()).value(originalValue()));
    }

    @Test
    void managerCanUpdateAndDelete() throws Exception {
        String url = path() + "/" + seed();

        mvc.perform(as(MANAGER, put(url)).content(changedBody())).andExpect(status().isNoContent());
        mvc.perform(as(MANAGER, get(url))).andExpect(jsonPath("$." + displayField()).value(changedValue()));

        if (requiresPrivacyRequestForDeletion()) {
            mvc.perform(as(MANAGER, delete(url))).andExpect(status().isConflict());
            mvc.perform(as(MANAGER, get(url))).andExpect(status().isOk());
        } else {
            mvc.perform(as(MANAGER, delete(url))).andExpect(status().isNoContent());
            mvc.perform(as(MANAGER, get(url))).andExpect(status().isNotFound()).andExpect(jsonPath("$.status").value(404));
        }
    }

    @Test
    void duplicateReturnsConflictAndPreservesOriginal() throws Exception {
        String existing = path() + "/" + seed();

        mvc.perform(as(MANAGER, post(path())).content(changedBody()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.status").value(409));

        mvc.perform(as(MANAGER, get(existing))).andExpect(jsonPath("$." + displayField()).value(originalValue()));
    }

    @Test
    void missingFieldsReturnValidationErrors() throws Exception {
        mvc.perform(as(MANAGER, post(path())).content("{}")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", Matchers.hasItem(displayField())));
    }

    @Test
    void requiresBearerAndApiScope() throws Exception {
        mvc.perform(get(path())).andExpect(status().isUnauthorized());
        mvc.perform(get(path()).header("Authorization", bearer(MANAGER, "openid"))).andExpect(status().isForbidden());
        mvc.perform(as("OUTRA", get(path()))).andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @ValueSource(strings = {"MECANICO", "RECEPCIONISTA"})
    void deniesChangesFromNonManagers(String role) throws Exception {
        String url = path() + "/" + seed();

        mvc.perform(as(role, put(url)).content(changedBody())).andExpect(status().isForbidden());
        mvc.perform(as(role, delete(url))).andExpect(status().isForbidden());

        mvc.perform(as(MANAGER, get(url))).andExpect(jsonPath("$." + displayField()).value(originalValue()));
    }
}
