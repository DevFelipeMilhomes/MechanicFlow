package com.devfelipemilhomes.vehicle;

import com.devfelipemilhomes.exception.DuplicateFieldException;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class VehicleValidatorTest {
    private final VehicleRepository repository = mock(VehicleRepository.class);
    private final VehicleValidator validator = new VehicleValidator(repository);

    private Vehicle candidate(Long id) {
        var item = new Vehicle();
        item.setId(id);
        item.setPlate("ABC1234");
        return item;
    }

    @Test
    void acceptsUnusedPlate() {
        var item = candidate(null);

        assertThatCode(() -> validator.validate(item)).doesNotThrowAnyException();
    }

    @Test
    void acceptsUnchangedPlateOnUpdate() {
        var item = candidate(8L);
        when(repository.existsByPlate(item.getPlate())).thenReturn(true);
        when(repository.findByPlate(item.getPlate())).thenReturn(candidate(8L));

        assertThatCode(() -> validator.validate(item)).doesNotThrowAnyException();
    }

    @Test
    void rejectsPlateBelongingToAnotherRecord() {
        var item = candidate(4L);
        when(repository.existsByPlate(item.getPlate())).thenReturn(true);
        when(repository.findByPlate(item.getPlate())).thenReturn(candidate(8L));

        assertThatThrownBy(() -> validator.validate(item)).isInstanceOf(DuplicateFieldException.class);
    }
}
