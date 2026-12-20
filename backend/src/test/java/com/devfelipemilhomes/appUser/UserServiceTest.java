package com.devfelipemilhomes.appUser;

import com.devfelipemilhomes.appUser.dto.UserRequestDTO;
import com.devfelipemilhomes.appUser.exception.UsernameAlreadyExistsException;
import com.devfelipemilhomes.exception.ResourceNotFoundException;
import com.devfelipemilhomes.professional.Professional;
import com.devfelipemilhomes.professional.ProfessionalRepository;
import com.devfelipemilhomes.role.Role;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class UserServiceTest {
    private final UserRepository repository = mock(UserRepository.class);
    private final ProfessionalRepository professionals = mock(ProfessionalRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final UserService service = new UserService(repository, encoder, professionals, new UserMapper());

    private Professional professional() {
        var professional = new Professional();
        professional.setId(4L);
        professional.setEmail("pro@example.invalid");
        var role = new Role();
        role.setName("gerente");
        professional.getRoles().add(role);
        return professional;
    }

    @Test
    void createNormalizesUsernameHashesPasswordAndLinksProfessional() {
        var professional = professional();
        when(professionals.findById(4L)).thenReturn(Optional.of(professional));
        when(encoder.encode("secret123")).thenReturn("encoded-secret");
        var dto = new UserRequestDTO("  ALICE  ", "secret123", 4L, "alice@example.invalid");

        var response = service.create(dto);

        var saved = org.mockito.ArgumentCaptor.forClass(AppUser.class);
        verify(repository).existsByUsername("alice");
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getUsername()).isEqualTo("alice");
        assertThat(saved.getValue().getPassword()).isEqualTo("encoded-secret");
        assertThat(saved.getValue().getProfessional()).isSameAs(professional);
        assertThat(response.roles()).containsExactly("GERENTE");
    }

    @Test
    void duplicateUsernameAndUnknownProfessionalNeverSave() {
        var dto = new UserRequestDTO(" ALICE ", "secret123", 4L, "alice@example.invalid");
        assertThatThrownBy(() -> service.create(dto)).isInstanceOf(ResourceNotFoundException.class);
        when(professionals.findById(4L)).thenReturn(Optional.of(professional()));
        when(repository.existsByUsername("alice")).thenReturn(true);
        assertThatThrownBy(() -> service.create(dto)).isInstanceOf(UsernameAlreadyExistsException.class);
        verify(repository, never()).save(any());
        verifyNoInteractions(encoder);
    }

    @Test
    void lookupsNormalizeNameAndReportMissingUser() {
        var user = new AppUser();
        user.setProfessional(professional());
        user.setUsername("alice");
        user.setEmail("alice@example.invalid");
        when(repository.findByUsername("alice")).thenReturn(Optional.of(user));
        assertThat(service.findByUsername("  ALICE ").username()).isEqualTo("alice");
        assertThatThrownBy(() -> service.findById(999L)).isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    void bootstrapUsesCreatedProfessionalAndEncodedPassword() {
        when(professionals.findById(42L)).thenReturn(Optional.of(professional()));
        when(encoder.encode("bootstrap-secret")).thenReturn("encoded-secret");
        service.createAdminBootstrap("admin", "bootstrap-secret", 42L);
        var saved = org.mockito.ArgumentCaptor.forClass(AppUser.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getUsername()).isEqualTo("admin");
        assertThat(saved.getValue().getPassword()).isEqualTo("encoded-secret");
        assertThat(saved.getValue().getEmail()).isEqualTo("pro@example.invalid");
        verify(professionals).findById(42L);
    }
}
