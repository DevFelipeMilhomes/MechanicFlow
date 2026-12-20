package com.devfelipemilhomes.role;

import com.devfelipemilhomes.exception.ResourceNotFoundException;
import com.devfelipemilhomes.role.dto.RoleRequestDTO;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class RoleServiceTest {
    private final RoleRepository repository = mock(RoleRepository.class);
    private final RoleService service = new RoleService(repository, new RoleValidator(repository), mock(RoleMapper.class));

    @Test
    void bootstrapCreatesManagerAndMechanicAndDetectsManager() {
        when(repository.existsByName("GERENTE")).thenReturn(true);
        assertThat(service.existsRoleGerente()).isTrue();
        service.createInitialRoles();
        var saved = org.mockito.ArgumentCaptor.forClass(Role.class);
        verify(repository, times(2)).save(saved.capture());
        assertThat(saved.getAllValues()).extracting(Role::getName).containsExactly("GERENTE", "MECANICO");
    }

    @Test
    void missingRoleIsReportedForReadUpdateAndDelete() {
        assertThatThrownBy(() -> service.findById(999L)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.update(999L, new RoleRequestDTO("AUDITOR", null)))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.delete(999L)).isInstanceOf(ResourceNotFoundException.class);
        verify(repository, never()).save(any());
        verify(repository, never()).delete(any());
    }
}
