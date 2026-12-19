package com.devfelipemilhomes.vehicle;

import com.devfelipemilhomes.exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class VehicleServiceTest {
    private final VehicleService service = new VehicleService(
            mock(VehicleRepository.class), mock(VehicleValidator.class), mock(VehicleMapper.class));

    @Test
    void missingRecordIsReportedForReadsAndMutations() {
        long missingId = 99L;

        assertThatThrownBy(() -> service.findById(missingId)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.update(missingId, null)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.delete(missingId)).isInstanceOf(ResourceNotFoundException.class);
    }
}
