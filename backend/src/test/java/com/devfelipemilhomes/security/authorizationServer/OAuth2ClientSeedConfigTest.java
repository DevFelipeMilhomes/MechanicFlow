package com.devfelipemilhomes.security.authorizationServer;

import org.junit.jupiter.api.Test;
import org.springframework.boot.ApplicationArguments;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class OAuth2ClientSeedConfigTest {
    private final OAuth2ClientSeedConfig config = new OAuth2ClientSeedConfig();
    private final RegisteredClientRepository repository = mock(RegisteredClientRepository.class);
    private final ApplicationArguments arguments = mock(ApplicationArguments.class);

    @Test
    void postmanClientUsesEncodedSecretPkceAndRotatingRefreshTokens() throws Exception {
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        when(encoder.encode("synthetic-secret")).thenReturn("encoded-synthetic-secret");

        config.registerPostmanClient(repository, encoder, "synthetic-secret").run(arguments);

        var captor = org.mockito.ArgumentCaptor.forClass(RegisteredClient.class);
        verify(repository).save(captor.capture());
        var client = captor.getValue();
        assertThat(client.getClientId()).isEqualTo("mechanicflow-postman");
        assertThat(client.getClientSecret()).isEqualTo("encoded-synthetic-secret");
        assertThat(client.getClientAuthenticationMethods()).contains(ClientAuthenticationMethod.CLIENT_SECRET_BASIC);
        assertThat(client.getAuthorizationGrantTypes()).contains(AuthorizationGrantType.AUTHORIZATION_CODE,
                AuthorizationGrantType.REFRESH_TOKEN);
        assertThat(client.getClientSettings().isRequireProofKey()).isTrue();
        assertThat(client.getTokenSettings().isReuseRefreshTokens()).isFalse();
        assertThat(client.getTokenSettings().getAccessTokenTimeToLive()).isEqualTo(Duration.ofMinutes(10));
        assertThat(client.getTokenSettings().getRefreshTokenTimeToLive()).isEqualTo(Duration.ofDays(7));
    }

    @Test
    void publicSwaggerClientRequiresPkceAndHasNoRefreshGrant() throws Exception {
        config.registerSwaggerClient(repository).run(arguments);

        var captor = org.mockito.ArgumentCaptor.forClass(RegisteredClient.class);
        verify(repository).save(captor.capture());
        var client = captor.getValue();
        assertThat(client.getClientId()).isEqualTo("mechanicflow-swagger-ui");
        assertThat(client.getClientAuthenticationMethods()).containsExactly(ClientAuthenticationMethod.NONE);
        assertThat(client.getAuthorizationGrantTypes()).containsExactly(AuthorizationGrantType.AUTHORIZATION_CODE);
        assertThat(client.getClientSettings().isRequireProofKey()).isTrue();
    }

    @Test
    void existingClientIsNotOverwritten() throws Exception {
        when(repository.findByClientId("mechanicflow-swagger-ui")).thenReturn(mock(RegisteredClient.class));

        config.registerSwaggerClient(repository).run(arguments);

        verify(repository, never()).save(any());
    }
}
