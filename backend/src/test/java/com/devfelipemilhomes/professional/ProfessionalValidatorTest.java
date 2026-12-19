package com.devfelipemilhomes.professional;

import java.util.List;
import com.devfelipemilhomes.role.Role;
import com.devfelipemilhomes.exception.DuplicateFieldException;
import com.devfelipemilhomes.exception.ResourceNotFoundException;
import com.devfelipemilhomes.role.RoleRepository;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProfessionalValidatorTest {
    private final ProfessionalRepository repository = mock(ProfessionalRepository.class);
    private final RoleRepository roles = mock(RoleRepository.class);
    private final ProfessionalValidator validator = new ProfessionalValidator(repository, roles);

    private Professional candidate(Long id) {
        var item = new Professional();
        item.setId(id);
        item.setCpf("00000000191");
        return item;
    }

    @Test
    void acceptsUnusedCpf() {
        var item = candidate(null);

        assertThatCode(() -> validator.validate(item, Set.of())).doesNotThrowAnyException();
    }

    @Test
    void acceptsUnchangedCpfOnUpdate() {
        var item = candidate(8L);
        when(repository.existsByCpf(item.getCpf())).thenReturn(true);
        when(repository.findByCpf(item.getCpf())).thenReturn(candidate(8L));

        assertThatCode(() -> validator.validate(item, Set.of())).doesNotThrowAnyException();
    }

    @Test
    void rejectsCpfBelongingToAnotherRecord() {
        var item = candidate(4L);
        when(repository.existsByCpf(item.getCpf())).thenReturn(true);
        when(repository.findByCpf(item.getCpf())).thenReturn(candidate(8L));

        assertThatThrownBy(() -> validator.validate(item, Set.of())).isInstanceOf(DuplicateFieldException.class);
    }

    @Test
    void rejectsPartiallyResolvedRoleSet() {
        var requested = Set.of(1L, 2L);
        when(roles.findAllById(requested)).thenReturn(List.of(new Role()));

        assertThatThrownBy(() -> validator.validate(candidate(null), requested))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
