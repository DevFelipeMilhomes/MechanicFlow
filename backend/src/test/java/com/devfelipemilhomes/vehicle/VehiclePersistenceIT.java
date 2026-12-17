package com.devfelipemilhomes.vehicle;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import com.devfelipemilhomes.support.OrderReferences;
import com.devfelipemilhomes.support.PostgresITSupport;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import static org.assertj.core.api.Assertions.*;

class VehiclePersistenceIT extends PostgresITSupport {
    @Test
    void databaseRejectsDuplicatePlate() {
        String insert = """
                INSERT INTO vehicle(brand,plate,model,proprietor) VALUES ('Oficina Alfa','ABC1234','Modelo','Teste')
                """;
        db.update(insert);

        assertThatThrownBy(() -> db.update(insert)).isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void orderReferencePreventsDeletion() {
        long id = OrderReferences.create(db).vehicle();

        assertThatThrownBy(() -> db.update("DELETE FROM vehicle WHERE id = ?", id))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(db.queryForObject("SELECT count(*) FROM vehicle WHERE id = ?", Integer.class, id)).isOne();
    }

    @Autowired
    private VehicleRepository vehicles;

    @Test
    @Transactional
    void loadsTheOrderThroughItsVehicle() {
        var references = OrderReferences.create(db);

        Vehicle vehicle = vehicles.findById(references.vehicle()).orElseThrow();

        assertThat(vehicle.getServiceOrders()).singleElement()
                .satisfies(order -> assertThat(order.getClient().getId()).isEqualTo(references.client()));
    }
}
