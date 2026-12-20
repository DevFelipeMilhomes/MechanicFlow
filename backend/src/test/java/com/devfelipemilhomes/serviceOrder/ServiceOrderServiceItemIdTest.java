package com.devfelipemilhomes.serviceOrder;

import com.devfelipemilhomes.serviceOrder.serviceOrderServiceItem.ServiceOrderServiceItemId;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ServiceOrderServiceItemIdTest {
    @Test
    void identityUsesBothForeignKeys() {
        var id = new ServiceOrderServiceItemId(2L, 3L);
        assertThat(id).isEqualTo(new ServiceOrderServiceItemId(2L, 3L))
                .hasSameHashCodeAs(new ServiceOrderServiceItemId(2L, 3L))
                .isNotEqualTo(new ServiceOrderServiceItemId(2L, 4L));
    }
}
