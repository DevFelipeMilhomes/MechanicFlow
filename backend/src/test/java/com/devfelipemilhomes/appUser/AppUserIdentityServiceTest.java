package com.devfelipemilhomes.appUser;

import com.devfelipemilhomes.professional.Professional;
import com.devfelipemilhomes.role.Role;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class AppUserIdentityServiceTest {
    private final UserRepository repository = mock(UserRepository.class);
    private final AppUserIdentityService service = new AppUserIdentityService(repository);

    private AppUser user(String googleSub, String... names) {
        var professional = new Professional();
        professional.setId(7L);
        for (String name : names) {
            var role = new Role();
            role.setName(name);
            professional.getRoles().add(role);
        }
        var user = new AppUser();
        user.setId(5L);
        user.setGoogleSub(googleSub);
        user.setProfessional(professional);
        return user;
    }

    @Test
    void knownGoogleIdentityReturnsNormalizedDistinctRolesWithoutRelinking() {
        var existing = user("sub-1", " gerente ", "ROLE_GERENTE", "mecanico", " ");
        when(repository.findByGoogleSub("sub-1")).thenReturn(Optional.of(existing));

        var resolved = service.resolveGoogleUser("sub-1", null, false);

        assertThat(resolved.userId()).isEqualTo(5L);
        assertThat(resolved.professionalId()).isEqualTo(7L);
        assertThat(resolved.roles()).containsExactlyInAnyOrder("GERENTE", "MECANICO");
        verify(repository, never()).save(any());
    }

    @Test
    void verifiedEmailLinksExistingAccountAfterNormalization() {
        var existing = user(null, "GERENTE");
        when(repository.findByGoogleSub("sub-2")).thenReturn(Optional.empty(), Optional.of(existing));
        when(repository.findByEmailIgnoreCase("alice@example.invalid")).thenReturn(Optional.of(existing));

        var resolved = service.resolveGoogleUser("sub-2", "  ALICE@EXAMPLE.INVALID  ", true);

        assertThat(resolved.userId()).isEqualTo(5L);
        assertThat(existing.getGoogleSub()).isEqualTo("sub-2");
        verify(repository).save(existing);
    }

    @Test
    void missingIdentityUnverifiedEmailAndUnknownAccountAreRejected() {
        assertThatThrownBy(() -> service.resolveGoogleUser(" ", "alice@example.invalid", true))
                .isInstanceOf(OAuth2AuthenticationException.class);
        assertThatThrownBy(() -> service.resolveGoogleUser("sub", "alice@example.invalid", false))
                .isInstanceOf(OAuth2AuthenticationException.class);
        assertThatThrownBy(() -> service.resolveGoogleUser("sub", "alice@example.invalid", true))
                .isInstanceOf(OAuth2AuthenticationException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void accountWithNoRolesCannotAuthenticate() {
        when(repository.findByGoogleSub("sub")).thenReturn(Optional.of(user("sub")));
        assertThatThrownBy(() -> service.resolveGoogleUser("sub", null, false))
                .isInstanceOfSatisfying(OAuth2AuthenticationException.class, exception ->
                        assertThat(exception.getError().getErrorCode()).isEqualTo("User without roles"));
    }

    @Test
    void emailAlreadyLinkedToDifferentGoogleIdentityIsRejected() {
        var existing = user("other-sub", "GERENTE");
        when(repository.findByEmailIgnoreCase("alice@example.invalid")).thenReturn(Optional.of(existing));
        assertThatThrownBy(() -> service.resolveGoogleUser("new-sub", "alice@example.invalid", true))
                .isInstanceOfSatisfying(OAuth2AuthenticationException.class, exception ->
                        assertThat(exception.getError().getErrorCode()).isEqualTo("Google account already linked"));
        verify(repository, never()).save(any());
    }

    @Test
    void disabledLinkedAccountCannotAuthenticate() {
        var existing = user("sub", "GERENTE");
        existing.setEnabled(false);
        when(repository.findByGoogleSub("sub")).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.resolveGoogleUser("sub", null, false))
                .isInstanceOf(OAuth2AuthenticationException.class);
    }

    @Test
    void disabledAccountCannotBeLinkedByVerifiedEmail() {
        var existing = user(null, "GERENTE");
        existing.setEnabled(false);
        when(repository.findByEmailIgnoreCase("alice@example.invalid")).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.resolveGoogleUser("new-sub", "alice@example.invalid", true))
                .isInstanceOf(OAuth2AuthenticationException.class);
        assertThat(existing.getGoogleSub()).isNull();
        verify(repository, never()).save(any());
    }
}
