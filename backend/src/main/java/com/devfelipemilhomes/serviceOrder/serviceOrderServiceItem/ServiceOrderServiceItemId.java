package com.devfelipemilhomes.serviceOrder.serviceOrderServiceItem;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class ServiceOrderServiceItemId implements Serializable {

    @Column(name = "service_order_id")
    private Long serviceOrderId;

    @Column(name = "service_item_id")
    private Long serviceItemId;

    public ServiceOrderServiceItemId() {
    }

    public ServiceOrderServiceItemId(Long serviceOrderId, Long serviceItemId) {
        this.serviceOrderId = serviceOrderId;
        this.serviceItemId = serviceItemId;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof ServiceOrderServiceItemId that)) return false;
        return Objects.equals(serviceOrderId, that.serviceOrderId)
                && Objects.equals(serviceItemId, that.serviceItemId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(serviceOrderId, serviceItemId);
    }
}
