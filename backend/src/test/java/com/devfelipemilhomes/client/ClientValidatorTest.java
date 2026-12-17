package com.devfelipemilhomes.client;

import com.devfelipemilhomes.exception.DuplicateFieldException;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class ClientValidatorTest {
    private final ClientRepository repository = mock(ClientRepository.class);
    private final ClientValidator validator = new ClientValidator(repository);

    private Client candidate(Long id) {
        var item = new Client();
        item.setId(id);
        item.setCpf("00000000191");
        return item;
    }

    @Test
    void acceptsUnusedCpf() {
        var item = candidate(null);

        assertThatCode(() -> validator.validate(item)).doesNotThrowAnyException();
    }

    @Test
    void acceptsUnchangedCpfOnUpdate() {
        var item = candidate(8L);
        when(repository.existsByCpf(item.getCpf())).thenReturn(true);
        when(repository.findByCpf(item.getCpf())).thenReturn(candidate(8L));

        assertThatCode(() -> validator.validate(item)).doesNotThrowAnyException();
    }

    @Test
    void rejectsCpfBelongingToAnotherRecord() {
        var item = candidate(4L);
        when(repository.existsByCpf(item.getCpf())).thenReturn(true);
        when(repository.findByCpf(item.getCpf())).thenReturn(candidate(8L));

        assertThatThrownBy(() -> validator.validate(item)).isInstanceOf(DuplicateFieldException.class);
    }
}
