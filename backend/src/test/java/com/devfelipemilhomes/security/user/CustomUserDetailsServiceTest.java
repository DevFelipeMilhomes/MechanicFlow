package com.devfelipemilhomes.security.user;

import com.devfelipemilhomes.appUser.AppUser;
import com.devfelipemilhomes.appUser.UserRepository;
import com.devfelipemilhomes.professional.Professional;
import com.devfelipemilhomes.role.Role;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class CustomUserDetailsServiceTest {
    private final UserRepository repository = mock(UserRepository.class);
    private final CustomUserDetailsService service = new CustomUserDetailsService(repository);

    @Test
    void loadsNormalizedUsernameRolesAndDisabledState() {
        var role = new Role();
        role.setName(" mecanico ");
        var professional = new Professional();
        professional.setId(7L);
        professional.getRoles().add(role);
        var user = new AppUser();
        user.setId(5L);
        user.setUsername("alice");
        user.setPassword("encoded-test-password");
        user.setProfessional(professional);
        user.setEnabled(false);
        when(repository.findByUsername("alice")).thenReturn(Optional.of(user));

        var details = (CustomUserDetails) service.loadUserByUsername(" ALICE ");

        assertThat(details.getAppUserId()).isEqualTo(5L);
        assertThat(details.getProfessionalId()).isEqualTo(7L);
        assertThat(details.getAuthorities()).extracting("authority").containsExactly("ROLE_MECANICO");
        assertThat(details.isEnabled()).isFalse();
        verify(repository).findByUsername("alice");
    }

    @Test
    void unknownUsernameIsRejected() {
        when(repository.findByUsername("missing")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.loadUserByUsername(" MISSING "))
                .isInstanceOf(UsernameNotFoundException.class);
    }
}
