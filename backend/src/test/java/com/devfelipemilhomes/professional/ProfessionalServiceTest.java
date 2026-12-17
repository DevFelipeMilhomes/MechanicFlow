package com.devfelipemilhomes.professional;

import com.devfelipemilhomes.role.RoleRepository;
import com.devfelipemilhomes.exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProfessionalServiceTest {
    private final ProfessionalService service = new ProfessionalService(
            mock(ProfessionalRepository.class), mock(ProfessionalValidator.class), mock(ProfessionalMapper.class),
            mock(RoleRepository.class));

    @Test
    void missingRecordIsReportedForReadsAndMutations() {
        long missingId = 99L;

        assertThatThrownBy(() -> service.findById(missingId)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.update(missingId, null)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.delete(missingId)).isInstanceOf(ResourceNotFoundException.class);
    }
}
