package com.devfelipemilhomes.serviceOrder.serviceOrderServiceItem;

import com.devfelipemilhomes.serviceItem.ServiceItem;
import com.devfelipemilhomes.serviceOrder.ServiceOrder;
import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name = "service_order_service_item")
public class ServiceOrderServiceItem {

    @EmbeddedId
    private ServiceOrderServiceItemId id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_order_id")
    @MapsId("serviceOrderId")
    private ServiceOrder serviceOrder;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_item_id")
    @MapsId("serviceItemId")
    private ServiceItem serviceItem;

    @Column(name = "unit_price")
    private BigDecimal unitPrice;

    @Enumerated(EnumType.STRING)
    @Column(name = "authorization_status", nullable = false)
    private AuthorizationStatus authorizationStatus = AuthorizationStatus.PROPOSED;

    @Column(name = "decided_at")
    private java.time.OffsetDateTime decidedAt;

    @Column(name = "decision_recorded_by")
    private Long decisionRecordedBy;

    @Column(name = "client_decision_reference")
    private String clientDecisionReference;

    @Column(name = "executed_at")
    private java.time.OffsetDateTime executedAt;

    public AuthorizationStatus getAuthorizationStatus() { return authorizationStatus; }
    public void setAuthorizationStatus(AuthorizationStatus value) { authorizationStatus = value; }
    public java.time.OffsetDateTime getDecidedAt() { return decidedAt; }
    public void setDecidedAt(java.time.OffsetDateTime value) { decidedAt = value; }
    public Long getDecisionRecordedBy() { return decisionRecordedBy; }
    public void setDecisionRecordedBy(Long value) { decisionRecordedBy = value; }
    public String getClientDecisionReference() { return clientDecisionReference; }
    public void setClientDecisionReference(String value) { clientDecisionReference = value; }
    public java.time.OffsetDateTime getExecutedAt() { return executedAt; }
    public void setExecutedAt(java.time.OffsetDateTime value) { executedAt = value; }

    public ServiceOrderServiceItemId getId() {
        return id;
    }

    public void setId(ServiceOrderServiceItemId id) {
        this.id = id;
    }

    public ServiceOrder getServiceOrder() {
        return serviceOrder;
    }

    public void setServiceOrder(ServiceOrder serviceOrder) {
        this.serviceOrder = serviceOrder;
    }

    public ServiceItem getServiceItem() {
        return serviceItem;
    }

    public void setServiceItem(ServiceItem serviceItem) {
        this.serviceItem = serviceItem;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice) {
        this.unitPrice = unitPrice;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;

        ServiceOrderServiceItem serviceOrderServiceItem = (ServiceOrderServiceItem) o;

        return id != null && id.equals(serviceOrderServiceItem.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
