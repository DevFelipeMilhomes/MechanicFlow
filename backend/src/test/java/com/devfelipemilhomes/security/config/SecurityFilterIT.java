package com.devfelipemilhomes.security.config;

import com.devfelipemilhomes.support.PostgresITSupport;
import com.nimbusds.jwt.JWTClaimsSet;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.mock.web.MockHttpSession;

import java.time.Instant;
import java.util.Date;
import java.util.List;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class SecurityFilterIT extends PostgresITSupport {
    private static final String USERS = "/api/users/999999";
    @Autowired private PasswordEncoder encoder;

    private String token(String issuer, Instant expiration) throws Exception {
        return bearer(new JWTClaimsSet.Builder()
                .subject("5").issuer(issuer)
                .issueTime(Date.from(Instant.now().minusSeconds(60)))
                .expirationTime(Date.from(expiration))
                .claim("scope", "mechanicflow.api")
                .claim("roles", List.of("GERENTE"))
                .build());
    }

    @Test
    void apiRequiresValidBearerScopeAndRole() throws Exception {
        mvc.perform(get(USERS)).andExpect(status().isUnauthorized());
        mvc.perform(get(USERS).header("Authorization", "Bearer malformed"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get(USERS).header("Authorization", bearer("GERENTE", "openid")))
                .andExpect(status().isForbidden());
        mvc.perform(get(USERS).header("Authorization", bearer("MECANICO", "mechanicflow.api")))
                .andExpect(status().isForbidden());
        mvc.perform(get(USERS).header("Authorization", bearer("GERENTE", "mechanicflow.api")))
                .andExpect(status().isNotFound());
    }

    @Test
    void invalidIssuerExpiredAndTamperedTokensAreRejected() throws Exception {
        mvc.perform(get(USERS).header("Authorization", token("https://other.invalid", Instant.now().plusSeconds(300))))
                .andExpect(status().isUnauthorized());
        mvc.perform(get(USERS).header("Authorization", token("https://issuer.invalid", Instant.now().minusSeconds(120))))
                .andExpect(status().isUnauthorized());
        String valid = token("https://issuer.invalid", Instant.now().plusSeconds(300));
        String tampered = valid.substring(0, valid.length() - 10) + "AAAAAAAAAA";
        mvc.perform(get(USERS).header("Authorization", tampered))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void documentationIsPublicButManagementEndpointIsNotOnTheApiPort() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
        mvc.perform(get("/actuator/health")).andExpect(status().isUnauthorized());
    }

    @Test
    void sessionLoginRequiresCsrfToken() throws Exception {
        mvc.perform(post("/login").param("username", "missing").param("password", "synthetic-password"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/login").with(csrf()).param("username", "missing")
                        .param("password", "synthetic-password"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    void disabledLocalAccountCannotLogIn() throws Exception {
        long professionalId = db.queryForObject("""
                INSERT INTO professional(name,cpf,phone,email)
                VALUES ('Profissional teste','00000000191','11900000000','profissional@example.invalid') RETURNING id
                """, Long.class);
        db.update("""
                INSERT INTO app_user(username,password_hash,professional_id,email,enabled)
                VALUES (?,?,?,?,false)
                """, "disabled", encoder.encode("synthetic-password"), professionalId, "disabled@example.invalid");

        mvc.perform(post("/login").with(csrf()).param("username", "disabled")
                        .param("password", "synthetic-password"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void localLoginCanReadApplicationIdentityFromSession() throws Exception {
        long professionalId = db.queryForObject("""
                INSERT INTO professional(name,cpf,phone,email)
                VALUES ('Profissional teste','00000000191','11900000000','profissional@example.invalid') RETURNING id
                """, Long.class);
        long roleId = db.queryForObject("INSERT INTO role(name) VALUES ('GERENTE') RETURNING id", Long.class);
        db.update("INSERT INTO professional_role(professional_id,role_id) VALUES (?,?)", professionalId, roleId);
        long userId = db.queryForObject("""
                INSERT INTO app_user(username,password_hash,professional_id,email,enabled)
                VALUES (?,?,?,?,true) RETURNING id
                """, Long.class, "alice", encoder.encode("synthetic-password"), professionalId,
                "alice@example.invalid");

        var login = mvc.perform(post("/login").with(csrf()).param("username", "alice")
                        .param("password", "synthetic-password"))
                .andExpect(status().is3xxRedirection()).andReturn();
        var session = (MockHttpSession) login.getRequest().getSession(false);
        org.assertj.core.api.Assertions.assertThat(session).isNotNull();

        mvc.perform(get("/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.appUserId").value((int) userId))
                .andExpect(jsonPath("$.professionalId").value((int) professionalId))
                .andExpect(jsonPath("$.roles[0]").value("GERENTE"));
    }

    @Test
    void oauthClientsAreSeededInDatabaseWithEncodedSecret() {
        String encoded = db.queryForObject("""
                SELECT client_secret FROM oauth2_registered_client WHERE client_id='mechanicflow-postman'
                """, String.class);
        org.assertj.core.api.Assertions.assertThat(encoded).isNotBlank().isNotEqualTo("unused-in-tests");
        org.assertj.core.api.Assertions.assertThat(encoder.matches("unused-in-tests", encoded)).isTrue();
        org.assertj.core.api.Assertions.assertThat(db.queryForObject("""
                SELECT count(*) FROM oauth2_registered_client WHERE client_id='mechanicflow-swagger-ui'
                """, Integer.class)).isOne();
    }
}
