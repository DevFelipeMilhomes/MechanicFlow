package com.devfelipemilhomes.stock;

import com.devfelipemilhomes.support.PostgresITSupport;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;

import static org.assertj.core.api.Assertions.*;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class StockApiIT extends PostgresITSupport {
    private long part() {
        return db.queryForObject("INSERT INTO part(name,unit_price) VALUES ('filtro',12.50) RETURNING id", Long.class);
    }

    private String body(long partId, int onHand, int reserved) {
        return "{" + "\"partId\":" + partId + ",\"quantityOnHand\":" + onHand
                + ",\"quantityReserved\":" + reserved + "}";
    }

    @Test
    void createAndUpdatePersistBalanceAndMovementHistory() throws Exception {
        long partId = part();
        var response = mvc.perform(post("/api/stocks").header("Authorization", bearer("GERENTE", "mechanicflow.api"))
                .contentType("application/json").content(body(partId, 10, 3)))
                .andExpect(status().isCreated()).andReturn().getResponse();
        String location = response.getHeader("Location");
        assertThat(location).matches("http://localhost/api/stocks/[0-9]+");
        mvc.perform(get(location).header("Authorization", bearer("RECEPCIONISTA", "mechanicflow.api")))
                .andExpect(jsonPath("$.quantityOnHand").value(10))
                .andExpect(jsonPath("$.quantityReserved").value(3));
        assertThat(db.queryForList("SELECT movement_type FROM stock_moviment ORDER BY id", String.class))
                .containsExactly("RESERVATION", "ENTRY");
        mvc.perform(put(location).header("Authorization", bearer("GERENTE", "mechanicflow.api"))
                .contentType("application/json").content(body(partId, 12, 4)))
                .andExpect(status().isNoContent());
        mvc.perform(get(location).header("Authorization", bearer("MECANICO", "mechanicflow.api")))
                .andExpect(jsonPath("$.quantityOnHand").value(12))
                .andExpect(jsonPath("$.quantityReserved").value(4));
        assertThat(db.queryForList("SELECT movement_type FROM stock_moviment ORDER BY id", String.class))
                .containsExactly("RESERVATION", "ENTRY", "RESERVATION", "ADJUSTMENT");
        mvc.perform(get("/api/stocks/stock-moviment").header("Authorization", bearer("MECANICO", "mechanicflow.api")))
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[*].movementType", hasItem("RESERVATION")));
        mvc.perform(get("/api/stocks").header("Authorization", bearer("RECEPCIONISTA", "mechanicflow.api")))
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void invalidReservationDuplicatePartAndMissingPartDoNotCreateStock() throws Exception {
        long partId = part();
        mvc.perform(post("/api/stocks").header("Authorization", bearer("GERENTE", "mechanicflow.api"))
                .contentType("application/json").content(body(partId, 2, 3)))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/stocks").header("Authorization", bearer("GERENTE", "mechanicflow.api"))
                .contentType("application/json").content(body(999999L, 2, 1)))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/stocks").header("Authorization", bearer("GERENTE", "mechanicflow.api"))
                .contentType("application/json").content(body(partId, -1, 0)))
                .andExpect(status().isBadRequest());
        assertThat(db.queryForObject("SELECT count(*) FROM stock", Integer.class)).isZero();
        assertThat(db.queryForObject("SELECT count(*) FROM stock_moviment", Integer.class)).isZero();
    }

    @Test
    void readAndMovementHistoryHaveDifferentRoleRequirements() throws Exception {
        long partId = part();
        db.update("INSERT INTO stock(part_id,quantity_on_hand,quantity_reserved) VALUES (?,5,0)", partId);
        mvc.perform(get("/api/stocks")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/stocks").header("Authorization", bearer("GERENTE", "openid")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/stocks").header("Authorization", bearer("RECEPCIONISTA", "mechanicflow.api")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/stocks/stock-moviment").header("Authorization", bearer("RECEPCIONISTA", "mechanicflow.api")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/stocks/stock-moviment").header("Authorization", bearer("MECANICO", "mechanicflow.api")))
                .andExpect(status().isOk());
        mvc.perform(delete("/api/stocks/1").header("Authorization", bearer("MECANICO", "mechanicflow.api")))
                .andExpect(status().isForbidden());
    }

    @Test
    void managerCanDeleteStockWithoutMovements() throws Exception {
        long partId = part();
        long stockId = db.queryForObject("INSERT INTO stock(part_id,quantity_on_hand,quantity_reserved) VALUES (?,5,0) RETURNING id", Long.class, partId);
        mvc.perform(delete("/api/stocks/" + stockId).header("Authorization", bearer("GERENTE", "mechanicflow.api")))
                .andExpect(status().isNoContent());
        assertThat(db.queryForObject("SELECT count(*) FROM stock WHERE id=?", Integer.class, stockId)).isZero();
    }

    @Test
    void databasePreventsImpossibleBalancesAndDuplicateStockForPart() {
        long partId = part();
        db.update("INSERT INTO stock(part_id,quantity_on_hand,quantity_reserved) VALUES (?,5,2)", partId);
        assertThatThrownBy(() -> db.update("INSERT INTO stock(part_id,quantity_on_hand,quantity_reserved) VALUES (?,5,0)", partId))
                .isInstanceOf(DuplicateKeyException.class);
        assertThatThrownBy(() -> db.update("UPDATE stock SET quantity_reserved=6 WHERE part_id=?", partId))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> db.update("UPDATE stock SET quantity_on_hand=-1 WHERE part_id=?", partId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
