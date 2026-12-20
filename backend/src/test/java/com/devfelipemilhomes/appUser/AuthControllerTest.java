package com.devfelipemilhomes.appUser;

import com.devfelipemilhomes.security.user.CustomOidcUser;
import com.devfelipemilhomes.security.user.CustomUserDetails;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class AuthControllerTest {
    @Test
    void currentUserExposesOnlyApplicationIdentityAndRoles() {
        var now = Instant.now();
        var token = new OidcIdToken("test-token", now, now.plusSeconds(60), Map.of("sub", "google-sub"));
        var principal = new CustomOidcUser(List.of(), token, 5L, 7L, List.of("GERENTE"));

        var response = new AuthController().currentUser(principal);

        assertThat(response.appUserId()).isEqualTo(5L);
        assertThat(response.professionalId()).isEqualTo(7L);
        assertThat(response.roles()).containsExactly("GERENTE");
    }

    @Test
    void currentUserAlsoAcceptsLocalLoginPrincipal() {
        var principal = new CustomUserDetails(7L, 5L, "alice", "encoded-test-password", List.of("MECANICO"), true);

        var response = new AuthController().currentUser(principal);

        assertThat(response.appUserId()).isEqualTo(5L);
        assertThat(response.professionalId()).isEqualTo(7L);
        assertThat(response.roles()).containsExactly("MECANICO");
    }
}
