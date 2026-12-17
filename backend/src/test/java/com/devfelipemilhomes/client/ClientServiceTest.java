package com.devfelipemilhomes.client;

import com.devfelipemilhomes.exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class ClientServiceTest {
    private final ClientService service = new ClientService(
            mock(ClientRepository.class), mock(ClientValidator.class), mock(ClientMapper.class));

    @Test
    void missingRecordIsReportedForReadsAndMutations() {
        long missingId = 99L;

        assertThatThrownBy(() -> service.findById(missingId)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.update(missingId, null)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.delete(missingId)).isInstanceOf(ResourceNotFoundException.class);
    }
}
