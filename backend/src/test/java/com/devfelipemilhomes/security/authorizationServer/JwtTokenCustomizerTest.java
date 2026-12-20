package com.devfelipemilhomes.security.authorizationServer;

import com.devfelipemilhomes.security.user.CustomUserDetails;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext;

import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class JwtTokenCustomizerTest {
    private final AuthorizationServerConfig config = new AuthorizationServerConfig();

    @Test
    void authorizationCodeAccessTokenCarriesApplicationIdentity() {
        var details = new CustomUserDetails(7L, 5L, "alice", null, List.of("MECANICO"), true);
        var authentication = new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities());
        var claims = JwtClaimsSet.builder();
        var context = mock(JwtEncodingContext.class);
        when(context.getTokenType()).thenReturn(OAuth2TokenType.ACCESS_TOKEN);
        when(context.getAuthorizationGrantType()).thenReturn(AuthorizationGrantType.AUTHORIZATION_CODE);
        when(context.getPrincipal()).thenReturn(authentication);
        when(context.getClaims()).thenReturn(claims);

        config.jwtTokenCustomizer().customize(context);

        assertThat(claims.build().getClaims())
                .containsEntry("sub", "5")
                .containsEntry("app_user_id", "5")
                .containsEntry("professional_id", 7L)
                .containsEntry("roles", List.of("MECANICO"));
    }

    @Test
    void otherTokenTypesDoNotReceiveApplicationClaims() {
        var context = mock(JwtEncodingContext.class);
        when(context.getTokenType()).thenReturn(OAuth2TokenType.REFRESH_TOKEN);

        config.jwtTokenCustomizer().customize(context);

        verify(context, never()).getPrincipal();
        verify(context, never()).getClaims();
    }
}
