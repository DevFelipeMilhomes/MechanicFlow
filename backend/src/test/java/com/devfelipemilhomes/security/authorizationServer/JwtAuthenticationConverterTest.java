package com.devfelipemilhomes.security.authorizationServer;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class JwtAuthenticationConverterTest {
    private final AuthorizationServerConfig config = new AuthorizationServerConfig();

    @Test
    void convertsScopeAndNormalizedRolesWithoutDuplicates() {
        var jwt = Jwt.withTokenValue("synthetic-token").header("alg", "RS256")
                .claim("sub", "5").claim("scope", "mechanicflow.api")
                .claim("roles", List.of(" MECANICO ", "ROLE_MECANICO", " "))
                .build();

        var authentication = config.jwtAuthenticationConverter().convert(jwt);

        assertThat(authentication.getAuthorities()).extracting("authority")
                .contains("SCOPE_mechanicflow.api", "ROLE_MECANICO");
        assertThat(authentication.getAuthorities())
                .filteredOn(authority -> authority.getAuthority().startsWith("ROLE_"))
                .extracting("authority").containsExactly("ROLE_MECANICO");
    }

    @Test
    void missingRolesDoNotProduceRoleAuthority() {
        var jwt = Jwt.withTokenValue("synthetic-token").header("alg", "RS256")
                .claim("sub", "5").claim("scope", "mechanicflow.api").build();

        var authentication = config.jwtAuthenticationConverter().convert(jwt);

        assertThat(authentication.getAuthorities()).extracting("authority")
                .contains("SCOPE_mechanicflow.api");
        assertThat(authentication.getAuthorities())
                .noneMatch(authority -> authority.getAuthority().startsWith("ROLE_"));
    }
}
