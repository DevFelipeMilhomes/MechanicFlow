package com.devfelipemilhomes.security.authorizationServer;

import com.devfelipemilhomes.support.PostgresITSupport;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.web.util.UriComponentsBuilder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class OAuth2GrantIT extends PostgresITSupport {
    private static final String CLIENT_ID = "mechanicflow-postman";
    private static final String REDIRECT_URI = "https://oauth.pstmn.io/v1/callback";
    private static final String VERIFIER = "synthetic-verifier-with-sufficient-length-for-pkce-123456";

    @Autowired private PasswordEncoder encoder;
    @Autowired private JwtDecoder decoder;

    @Test
    void authorizationCodeWithPkceIssuesClaimsAndRotatesRefreshToken() throws Exception {
        long professionalId = db.queryForObject("""
                INSERT INTO professional(name,cpf,phone,email)
                VALUES ('Profissional teste','00000000191','11900000000','profissional@example.invalid') RETURNING id
                """, Long.class);
        long roleId = db.queryForObject("INSERT INTO role(name) VALUES ('MECANICO') RETURNING id", Long.class);
        db.update("INSERT INTO professional_role(professional_id,role_id) VALUES (?,?)", professionalId, roleId);
        long userId = db.queryForObject("""
                INSERT INTO app_user(username,password_hash,professional_id,email)
                VALUES (?,?,?,?) RETURNING id
                """, Long.class, "mechanic", encoder.encode("synthetic-password"), professionalId,
                "mechanic@example.invalid");

        var login = mvc.perform(post("/login").with(csrf()).param("username", "mechanic")
                        .param("password", "synthetic-password"))
                .andExpect(status().is3xxRedirection()).andReturn();
        var session = (MockHttpSession) login.getRequest().getSession(false);
        assertThat(session).isNotNull();

        String challenge = Base64.getUrlEncoder().withoutPadding().encodeToString(
                MessageDigest.getInstance("SHA-256").digest(VERIFIER.getBytes(StandardCharsets.US_ASCII)));
        String redirect = mvc.perform(get("/oauth2/authorize").session(session)
                        .queryParam("response_type", "code")
                        .queryParam("client_id", CLIENT_ID)
                        .queryParam("redirect_uri", REDIRECT_URI)
                        .queryParam("scope", "mechanicflow.api")
                        .queryParam("state", "synthetic-state")
                        .queryParam("code_challenge", challenge)
                        .queryParam("code_challenge_method", "S256"))
                .andExpect(status().is3xxRedirection()).andReturn().getResponse().getRedirectedUrl();
        assertThat(redirect).startsWith(REDIRECT_URI);
        var query = UriComponentsBuilder.fromUriString(redirect).build().getQueryParams();
        assertThat(query.getFirst("state")).isEqualTo("synthetic-state");
        String code = query.getFirst("code");
        assertThat(code).isNotBlank();

        String basic = "Basic " + Base64.getEncoder().encodeToString(
                (CLIENT_ID + ":unused-in-tests").getBytes(StandardCharsets.UTF_8));
        String tokenBody = mvc.perform(post("/oauth2/token")
                        .header("Authorization", basic)
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("grant_type", "authorization_code")
                        .param("code", code)
                        .param("redirect_uri", REDIRECT_URI)
                        .param("code_verifier", VERIFIER))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String accessToken = JsonPath.read(tokenBody, "$.access_token");
        String refreshToken = JsonPath.read(tokenBody, "$.refresh_token");
        var jwt = decoder.decode(accessToken);
        assertThat(jwt.getSubject()).isEqualTo(Long.toString(userId));
        assertThat(jwt.getClaimAsString("app_user_id")).isEqualTo(Long.toString(userId));
        assertThat(((Number) jwt.getClaim("professional_id")).longValue()).isEqualTo(professionalId);
        assertThat(jwt.getClaimAsStringList("roles")).containsExactly("MECANICO");

        String refreshedBody = mvc.perform(post("/oauth2/token")
                        .header("Authorization", basic)
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("grant_type", "refresh_token")
                        .param("refresh_token", refreshToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String refreshedAccessToken = JsonPath.read(refreshedBody, "$.access_token");
        String rotatedRefreshToken = JsonPath.read(refreshedBody, "$.refresh_token");
        assertThat(rotatedRefreshToken).isNotEqualTo(refreshToken);
        assertThat(decoder.decode(refreshedAccessToken).getClaimAsStringList("roles"))
                .containsExactly("MECANICO");
    }
}
