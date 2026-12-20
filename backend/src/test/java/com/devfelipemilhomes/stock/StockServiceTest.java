package com.devfelipemilhomes.stock;

import com.devfelipemilhomes.part.Part;
import com.devfelipemilhomes.part.PartRepository;
import com.devfelipemilhomes.stock.exception.ReservationExceedingQuantityHand;
import com.devfelipemilhomes.stock.stockMoviment.*;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class StockServiceTest {
    private final StockRepository repository = mock(StockRepository.class);
    private final PartRepository partRepository = mock(PartRepository.class);
    private final StockMovimentRepository movements = mock(StockMovimentRepository.class);
    private final StockMovimentMapper movementMapper = new StockMovimentMapper();
    private final StockValidator validator = new StockValidator(repository);
    private final StockService service = new StockService(repository, validator, mock(StockMapper.class),
            partRepository, movements, movementMapper);

    private Stock stock(int onHand, int reserved) {
        var part = new Part();
        part.setId(4L);
        part.setName("filtro");
        part.setUnitPrice(new BigDecimal("12.50"));
        var stock = new Stock();
        stock.setId(8L);
        stock.setPart(part);
        stock.setQuantityOnHand(onHand);
        stock.setQuantityReserved(reserved);
        when(partRepository.findById(4L)).thenReturn(Optional.of(part));
        when(repository.findByPartForUpdate(part)).thenReturn(Optional.of(stock));
        return stock;
    }

    @Test
    void reserveUsesOnlyUnreservedQuantityAndRecordsMovement() {
        var stock = stock(10, 3);
        service.reserve(7, 4L, null);
        assertThat(stock.getQuantityReserved()).isEqualTo(10);
        var captor = org.mockito.ArgumentCaptor.forClass(StockMoviment.class);
        verify(movements).save(captor.capture());
        assertThat(captor.getValue().getMovimentType()).isEqualTo(MovimentType.RESERVATION);
        assertThat(captor.getValue().getQuantity()).isEqualTo(7);
        assertThat(captor.getValue().getPartName()).isEqualTo("filtro");
    }

    @Test
    void overReservationLeavesBalanceAndHistoryUntouched() {
        var stock = stock(10, 3);
        assertThatThrownBy(() -> service.reserve(8, 4L, null))
                .isInstanceOf(ReservationExceedingQuantityHand.class);
        assertThat(stock.getQuantityReserved()).isEqualTo(3);
        verify(repository, never()).save(any());
        verifyNoInteractions(movements);
    }

    @Test
    void consumeReducesBothBalancesAndRecordsConsumption() {
        var stock = stock(10, 6);
        service.consume(2, 4L, null);
        assertThat(stock.getQuantityOnHand()).isEqualTo(8);
        assertThat(stock.getQuantityReserved()).isEqualTo(4);
        var captor = org.mockito.ArgumentCaptor.forClass(StockMoviment.class);
        verify(movements).save(captor.capture());
        assertThat(captor.getValue().getMovimentType()).isEqualTo(MovimentType.CONSUMPTION);
        assertThat(captor.getValue().getQuantity()).isEqualTo(2);
    }

    @Test
    void releaseOnlyReducesReservedBalanceAndRecordsRelease() {
        var stock = stock(10, 6);
        service.release(2, 4L, null);
        assertThat(stock.getQuantityOnHand()).isEqualTo(10);
        assertThat(stock.getQuantityReserved()).isEqualTo(4);
        var captor = org.mockito.ArgumentCaptor.forClass(StockMoviment.class);
        verify(movements).save(captor.capture());
        assertThat(captor.getValue().getMovimentType()).isEqualTo(MovimentType.RELEASE);
        assertThat(captor.getValue().getQuantity()).isEqualTo(2);
    }
}
