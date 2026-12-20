package com.devfelipemilhomes.serviceOrder;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import static org.assertj.core.api.Assertions.*;

class ServiceOrderPersistenceIT extends ServiceOrderITSupport {
    @Test
    void databaseRejectsInvalidQuantitiesAndDuplicateAssociations() {
        long id = order(responsible);
        assertThatThrownBy(() -> association(id, 1, 2))
                .isInstanceOf(DataIntegrityViolationException.class);
        long associationId = association(id, 2, 0);
        assertThat(associationId).isPositive();
        assertThatThrownBy(() -> association(id, 1, 0))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> db.update("UPDATE stock SET quantity_reserved=11 WHERE id=?", stock))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseKeepsOrderAndServiceReferencesOnDelete() {
        long id = order(responsible);
        db.update("""
                INSERT INTO service_order_service_item(service_order_id,service_item_id,unit_price)
                VALUES (?,?,20.00)
                """, id, serviceItem);
        assertThatThrownBy(() -> db.update("DELETE FROM service_order WHERE id=?", id))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(db.queryForObject("SELECT count(*) FROM service_order WHERE id=?", Integer.class, id)).isOne();
    }
}
