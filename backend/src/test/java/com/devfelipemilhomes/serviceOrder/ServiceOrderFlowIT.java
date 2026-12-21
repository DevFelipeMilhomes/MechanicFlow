package com.devfelipemilhomes.serviceOrder;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ServiceOrderFlowIT extends ServiceOrderITSupport {
    private String partBody(int quantity) {
        return "{\"partId\":" + part + ",\"quantityReserved\":" + quantity + "}";
    }

    private String associationBody(long associationId, String field, Integer quantity) {
        return "{\"ServiceOrderPartId\":" + associationId + ",\"" + field + "\":" + quantity + "}";
    }

    private long addPart(long orderId, int quantity) throws Exception {
        mvc.perform(post("/api/service-orders/{id}/parts", orderId)
                        .header("Authorization", mechanic()).contentType("application/json")
                        .content(partBody(quantity)))
                .andExpect(status().isAccepted());
        return db.queryForObject("SELECT id FROM service_order_part WHERE service_order_id=?", Long.class, orderId);
    }

    @Test
    void createAndReadOrderWithExpectedReferencesAndValidation() throws Exception {
        String body = "{\"vehicleId\":" + vehicle + ",\"clientId\":" + client
                + ",\"reportedProblem\":\"Ruido no motor\",\"odometer\":12000}";
        String location = mvc.perform(post("/api/service-orders").header("Authorization", mechanic())
                        .contentType("application/json").content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getHeader("Location");
        assertThat(location).isNotBlank();
        mvc.perform(get(location).header("Authorization", bearerFor("RECEPCIONISTA", null, "mechanicflow.api")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.professionalSummaryDTO.id").value((int) responsible));

        mvc.perform(post("/api/service-orders").header("Authorization", mechanic())
                        .contentType("application/json")
                        .content(body.replace("Ruido no motor", " ")))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/service-orders").header("Authorization", mechanic())
                        .contentType("application/json")
                        .content(body.replace("12000", "-1")))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/service-orders").header("Authorization", mechanic())
                        .contentType("application/json")
                        .content(body.replace("\"clientId\":" + client, "\"clientId\":999999")))
                .andExpect(status().isNotFound());
        assertThat(db.queryForObject("SELECT count(*) FROM service_order", Integer.class)).isOne();
    }

    @Test
    void searchOrdersFiltersAndBoundsPagination() throws Exception {
        long first = order(responsible);
        order(otherProfessional);
        mvc.perform(get("/api/service-orders").header("Authorization", mechanic())
                        .param("professionalId", Long.toString(responsible)).param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value((int) first));
        mvc.perform(get("/api/service-orders").header("Authorization", mechanic()).param("size", "101"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void activeStatusesPersistAndCancellationRequiresReason() throws Exception {
        long id = order(responsible);
        String path = "/api/service-orders/" + id;
        mvc.perform(put(path).header("Authorization", mechanic()).contentType("application/json")
                        .content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isNoContent());
        assertThat(db.queryForObject("SELECT status FROM service_order WHERE id=?", String.class, id))
                .isEqualTo("IN_PROGRESS");
        mvc.perform(put(path).header("Authorization", mechanic()).contentType("application/json")
                        .content("{\"status\":\"OPEN\"}"))
                .andExpect(status().isConflict());
        mvc.perform(put(path).header("Authorization", mechanic()).contentType("application/json")
                        .content("{\"status\":\"CANCELLED\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put(path).header("Authorization", mechanic()).contentType("application/json")
                        .content("{\"status\":\"COMPLETED\",\"cancellationReason\":\"indevido\"}"))
                .andExpect(status().isBadRequest());
        assertThat(db.queryForObject("SELECT status FROM service_order WHERE id=?", String.class, id))
                .isEqualTo("IN_PROGRESS");
        mvc.perform(put(path).header("Authorization", mechanic()).contentType("application/json")
                        .content("{\"status\":\"CANCELLED\",\"cancellationReason\":\"Cliente desistiu\"}"))
                .andExpect(status().isNoContent());
        assertThat(db.queryForMap("SELECT status,cancelled_at,cancellation_reason FROM service_order WHERE id=?", id))
                .containsEntry("status", "CANCELLED")
                .containsEntry("cancellation_reason", "Cliente desistiu")
                .containsKey("cancelled_at");
        mvc.perform(put(path).header("Authorization", mechanic()).contentType("application/json")
                        .content("{\"status\":\"OPEN\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void completionRequiresNoUnusedReservation() throws Exception {
        long id = order(responsible);
        long associationId = addPart(id, 2);
        String path = "/api/service-orders/" + id;
        mvc.perform(put(path).header("Authorization", mechanic()).contentType("application/json")
                        .content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(put(path).header("Authorization", mechanic()).contentType("application/json")
                        .content("{\"status\":\"COMPLETED\"}"))
                .andExpect(status().isConflict());
        assertThat(db.queryForObject("SELECT completed_at IS NULL FROM service_order WHERE id=?", Boolean.class, id))
                .isTrue();
        mvc.perform(patch(path + "/parts/consume").header("Authorization", mechanic())
                        .contentType("application/json")
                        .content(associationBody(associationId, "quantityConsume", 2)))
                .andExpect(status().isAccepted());
        mvc.perform(put(path).header("Authorization", mechanic()).contentType("application/json")
                        .content("{\"status\":\"COMPLETED\"}"))
                .andExpect(status().isNoContent());
        assertThat(db.queryForObject("SELECT completed_at IS NOT NULL FROM service_order WHERE id=?", Boolean.class, id))
                .isTrue();
    }

    @Test
    void cancellationReleasesUnusedReservationsAndPreservesReason() throws Exception {
        long id = order(responsible);
        long associationId = addPart(id, 2);
        String path = "/api/service-orders/" + id;
        String cancellation = "{\"status\":\"CANCELLED\",\"cancellationReason\":\"Cliente desistiu\"}";
        mvc.perform(put(path).header("Authorization", mechanic()).contentType("application/json")
                        .content(cancellation)).andExpect(status().isNoContent());
        assertThat(db.queryForMap("SELECT status,cancellation_reason FROM service_order WHERE id=?", id))
                .containsEntry("status", "CANCELLED")
                .containsEntry("cancellation_reason", "Cliente desistiu");
        assertThat(db.queryForObject("SELECT quantity_reserved FROM stock WHERE id=?", Integer.class, stock))
                .isZero();
        assertThat(db.queryForObject("SELECT count(*) FROM service_order_part WHERE id=?", Integer.class, associationId))
                .isZero();
        assertThat(db.queryForList("SELECT movement_type FROM stock_moviment ORDER BY id", String.class))
                .containsExactly("RESERVATION", "RELEASE");
    }

    @Test
    void reserveConsumeAndReleaseKeepAssociationStockAndHistoryConsistent() throws Exception {
        long id = order(responsible);
        long associationId = addPart(id, 3);
        String path = "/api/service-orders/" + id + "/parts";
        mvc.perform(patch(path + "/reserveMore").header("Authorization", mechanic())
                        .contentType("application/json")
                        .content(associationBody(associationId, "quantityReserved", 2)))
                .andExpect(status().isAccepted());
        mvc.perform(patch(path + "/consume").header("Authorization", mechanic())
                        .contentType("application/json")
                        .content(associationBody(associationId, "quantityConsume", 2)))
                .andExpect(status().isAccepted());
        mvc.perform(patch(path + "/release").header("Authorization", mechanic())
                        .contentType("application/json")
                        .content(associationBody(associationId, "quantityRelease", 1)))
                .andExpect(status().isAccepted());
        assertThat(db.queryForObject("SELECT quantity_reserved FROM service_order_part WHERE id=?", Integer.class, associationId))
                .isEqualTo(4);
        assertThat(db.queryForObject("SELECT quantity_used FROM service_order_part WHERE id=?", Integer.class, associationId))
                .isEqualTo(2);
        assertThat(db.queryForMap("SELECT quantity_on_hand,quantity_reserved FROM stock WHERE id=?", stock))
                .containsEntry("quantity_on_hand", 8).containsEntry("quantity_reserved", 2);
        assertThat(db.queryForList("SELECT movement_type FROM stock_moviment ORDER BY id", String.class))
                .containsExactly("RESERVATION", "RESERVATION", "CONSUMPTION", "RELEASE");
    }

    @Test
    void partPriceIsSnapshottedWhenCatalogPriceChanges() throws Exception {
        long id = order(responsible);
        long associationId = addPart(id, 1);
        db.update("UPDATE part SET unit_price=30.00 WHERE id=?", part);
        assertThat(db.queryForObject("SELECT unit_price FROM service_order_part WHERE id=?",
                java.math.BigDecimal.class, associationId)).isEqualByComparingTo("12.50");
        mvc.perform(get("/api/service-orders/{id}", id).header("Authorization", mechanic()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serviceOrderParts[0].unitPrice").value(12.50));
    }

    @Test
    void orderKeepsIdentitySnapshotAfterCatalogAndCustomerChanges() throws Exception {
        String body = "{\"vehicleId\":" + vehicle + ",\"clientId\":" + client
                + ",\"reportedProblem\":\"Ruido no motor\",\"odometer\":12000}";
        String location = mvc.perform(post("/api/service-orders").header("Authorization", mechanic())
                        .contentType("application/json").content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getHeader("Location");
        long id = Long.parseLong(location.substring(location.lastIndexOf('/') + 1));
        String originalClient = db.queryForObject("SELECT name FROM client WHERE id=?", String.class, client);
        String originalPlate = db.queryForObject("SELECT plate FROM vehicle WHERE id=?", String.class, vehicle);
        String originalOwner = db.queryForObject("SELECT proprietor FROM vehicle WHERE id=?", String.class, vehicle);
        db.update("UPDATE client SET name='Outro nome' WHERE id=?", client);
        db.update("UPDATE vehicle SET plate='ZZZ9999', proprietor='Novo proprietário' WHERE id=?", vehicle);
        mvc.perform(get("/api/service-orders/{id}", id).header("Authorization", mechanic()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clientSummaryDTO.name").value(originalClient))
                .andExpect(jsonPath("$.vehicleSummaryDTO.plate").value(originalPlate))
                .andExpect(jsonPath("$.proprietorAtCreation").value(originalOwner))
                .andExpect(jsonPath("$.legacySnapshotUnavailable").value(false));
    }

    @Test
    void fullReleaseRemovesAssociationButPreservesMovementSnapshots() throws Exception {
        long id = order(responsible);
        long associationId = addPart(id, 3);
        mvc.perform(patch("/api/service-orders/{id}/parts/release", id)
                        .header("Authorization", mechanic()).contentType("application/json")
                        .content("{\"ServiceOrderPartId\":" + associationId + "}"))
                .andExpect(status().isAccepted());
        assertThat(db.queryForObject("SELECT count(*) FROM service_order_part WHERE id=?", Integer.class, associationId))
                .isZero();
        assertThat(db.queryForObject("SELECT quantity_reserved FROM stock WHERE id=?", Integer.class, stock))
                .isZero();
        assertThat(db.queryForList("SELECT movement_type FROM stock_moviment ORDER BY id", String.class))
                .containsExactly("RESERVATION", "RELEASE");
        assertThat(db.queryForObject("SELECT count(*) FROM stock_moviment WHERE service_order_part_id IS NULL", Integer.class))
                .isEqualTo(2);
    }

    @Test
    void explicitFullReleaseAlsoRemovesAssociation() throws Exception {
        long id = order(responsible);
        long associationId = addPart(id, 2);
        mvc.perform(patch("/api/service-orders/{id}/parts/release", id)
                        .header("Authorization", mechanic()).contentType("application/json")
                        .content(associationBody(associationId, "quantityRelease", 2)))
                .andExpect(status().isAccepted());
        assertThat(db.queryForObject("SELECT count(*) FROM service_order_part WHERE id=?", Integer.class, associationId))
                .isZero();
        assertThat(db.queryForObject("SELECT quantity_reserved FROM stock WHERE id=?", Integer.class, stock))
                .isZero();
    }

    @Test
    void releaseAfterPartialConsumptionKeepsConsumedAssociation() throws Exception {
        long id = order(responsible);
        long associationId = addPart(id, 3);
        mvc.perform(patch("/api/service-orders/{id}/parts/consume", id)
                        .header("Authorization", mechanic()).contentType("application/json")
                        .content(associationBody(associationId, "quantityConsume", 1)))
                .andExpect(status().isAccepted());
        mvc.perform(patch("/api/service-orders/{id}/parts/release", id)
                        .header("Authorization", mechanic()).contentType("application/json")
                        .content("{\"ServiceOrderPartId\":" + associationId + "}"))
                .andExpect(status().isAccepted());
        assertThat(db.queryForMap("SELECT quantity_reserved,quantity_used FROM service_order_part WHERE id=?", associationId))
                .containsEntry("quantity_reserved", 1).containsEntry("quantity_used", 1);
        assertThat(db.queryForMap("SELECT quantity_on_hand,quantity_reserved FROM stock WHERE id=?", stock))
                .containsEntry("quantity_on_hand", 9).containsEntry("quantity_reserved", 0);
    }

    @Test
    void failedReservationAndExcessConsumptionLeaveNoPartialWrites() throws Exception {
        long id = order(responsible);
        mvc.perform(post("/api/service-orders/{id}/parts", id).header("Authorization", mechanic())
                        .contentType("application/json").content(partBody(11)))
                .andExpect(status().isConflict());
        assertThat(db.queryForObject("SELECT count(*) FROM service_order_part", Integer.class)).isZero();
        assertThat(db.queryForObject("SELECT count(*) FROM stock_moviment", Integer.class)).isZero();
        long associationId = addPart(id, 2);
        mvc.perform(patch("/api/service-orders/{id}/parts/consume", id)
                        .header("Authorization", mechanic()).contentType("application/json")
                        .content(associationBody(associationId, "quantityConsume", 3)))
                .andExpect(status().isConflict());
        assertThat(db.queryForObject("SELECT quantity_used FROM service_order_part WHERE id=?", Integer.class, associationId))
                .isZero();
        assertThat(db.queryForObject("SELECT quantity_reserved FROM stock WHERE id=?", Integer.class, stock))
                .isEqualTo(2);
        assertThat(db.queryForObject("SELECT count(*) FROM stock_moviment", Integer.class)).isOne();
    }

    @Test
    void wrongOrderExcessReleaseAndMissingStockAreRejected() throws Exception {
        long firstOrder = order(responsible);
        long otherOrder = order(responsible);
        long associationId = addPart(firstOrder, 2);
        mvc.perform(patch("/api/service-orders/{id}/parts/reserveMore", otherOrder)
                        .header("Authorization", mechanic()).contentType("application/json")
                        .content(associationBody(associationId, "quantityReserved", 1)))
                .andExpect(status().isNotFound());
        mvc.perform(patch("/api/service-orders/{id}/parts/release", firstOrder)
                        .header("Authorization", mechanic()).contentType("application/json")
                        .content(associationBody(associationId, "quantityRelease", 3)))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/service-orders/{id}/parts", firstOrder)
                        .header("Authorization", mechanic()).contentType("application/json")
                        .content(partBody(1)))
                .andExpect(status().isConflict());
        assertThat(db.queryForObject("SELECT quantity_reserved FROM stock WHERE id=?", Integer.class, stock))
                .isEqualTo(2);
        assertThat(db.queryForObject("SELECT count(*) FROM stock_moviment", Integer.class)).isOne();

        long thirdOrder = order(responsible);
        db.update("DELETE FROM stock_moviment");
        db.update("DELETE FROM stock WHERE id=?", stock);
        mvc.perform(post("/api/service-orders/{id}/parts", thirdOrder)
                        .header("Authorization", mechanic()).contentType("application/json")
                        .content(partBody(1)))
                .andExpect(status().isNotFound());
        assertThat(db.queryForObject("SELECT count(*) FROM service_order_part WHERE service_order_id=?",
                Integer.class, thirdOrder)).isZero();
    }

    @Test
    void apiEnforcesScopeRoleAndOwnerOnComponentChanges() throws Exception {
        long id = order(responsible);
        String path = "/api/service-orders/" + id + "/parts";
        mvc.perform(post(path).contentType("application/json").content(partBody(1)))
                .andExpect(status().isUnauthorized());
        mvc.perform(post(path).header("Authorization", bearerFor("MECANICO", responsible, "openid"))
                        .contentType("application/json").content(partBody(1)))
                .andExpect(status().isForbidden());
        mvc.perform(post(path).header("Authorization", bearerFor("GERENTE", responsible, "mechanicflow.api"))
                        .contentType("application/json").content(partBody(1)))
                .andExpect(status().isForbidden());
        mvc.perform(post(path).header("Authorization", bearerFor("MECANICO", otherProfessional, "mechanicflow.api"))
                        .contentType("application/json").content(partBody(1)))
                .andExpect(status().isForbidden());
        assertThat(db.queryForObject("SELECT count(*) FROM service_order_part", Integer.class)).isZero();
    }

    @Test
    void invalidComponentRequestsAreRejectedBeforeWriting() throws Exception {
        long id = order(responsible);
        String path = "/api/service-orders/" + id;
        mvc.perform(post(path + "/parts").header("Authorization", mechanic())
                        .contentType("application/json").content(partBody(0)))
                .andExpect(status().isBadRequest());
        mvc.perform(post(path + "/parts").header("Authorization", mechanic())
                        .contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post(path + "/service-items").header("Authorization", mechanic())
                        .contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put(path).header("Authorization", mechanic())
                        .contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest());
        assertThat(db.queryForObject("SELECT count(*) FROM service_order_part", Integer.class)).isZero();
        assertThat(db.queryForObject("SELECT count(*) FROM service_order_service_item", Integer.class)).isZero();
        assertThat(db.queryForObject("SELECT count(*) FROM stock_moviment", Integer.class)).isZero();
    }

    @Test
    void serviceItemPriceIsSnapshottedAndCanBeRemoved() throws Exception {
        long id = order(responsible);
        String path = "/api/service-orders/" + id + "/service-items";
        String body = "{\"serviceItemId\":" + serviceItem + "}";
        mvc.perform(post(path).header("Authorization", mechanic()).contentType("application/json")
                        .content(body)).andExpect(status().isAccepted());
        mvc.perform(post(path).header("Authorization", mechanic()).contentType("application/json")
                        .content(body)).andExpect(status().isConflict());
        db.update("UPDATE service_item SET base_price=35.00 WHERE id=?", serviceItem);
        assertThat(db.queryForObject("SELECT unit_price FROM service_order_service_item WHERE service_order_id=?",
                java.math.BigDecimal.class, id)).isEqualByComparingTo("20.00");
        mvc.perform(patch(path).header("Authorization", mechanic()).contentType("application/json")
                        .content(body)).andExpect(status().isAccepted());
        assertThat(db.queryForObject("SELECT count(*) FROM service_order_service_item WHERE service_order_id=?",
                Integer.class, id)).isZero();
    }

    @Test
    void additionalServiceRequiresItsOwnAuthorizationBeforeExecution() throws Exception {
        long id = order(responsible);
        String base = "/api/service-orders/" + id;
        String item = "{\"serviceItemId\":" + serviceItem + "}";
        mvc.perform(post(base + "/service-items").header("Authorization", mechanic())
                .contentType("application/json").content(item)).andExpect(status().isAccepted());
        mvc.perform(put(base).header("Authorization", mechanic()).contentType("application/json")
                .content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isConflict());
        mvc.perform(post(base + "/service-items/{itemId}/execution", serviceItem)
                .header("Authorization", mechanic())).andExpect(status().isConflict());
        mvc.perform(post(base + "/service-items/{itemId}/decision", serviceItem)
                .header("Authorization", mechanic()).contentType("application/json")
                .content("{\"decision\":\"AUTHORIZED\",\"clientDecisionReference\":\"Autorização presencial registrada\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(put(base).header("Authorization", mechanic()).contentType("application/json")
                .content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(put(base).header("Authorization", mechanic()).contentType("application/json")
                .content("{\"status\":\"COMPLETED\"}"))
                .andExpect(status().isConflict());
        mvc.perform(post(base + "/service-items/{itemId}/execution", serviceItem)
                .header("Authorization", mechanic())).andExpect(status().isNoContent());
        mvc.perform(put(base).header("Authorization", mechanic()).contentType("application/json")
                .content("{\"status\":\"COMPLETED\"}"))
                .andExpect(status().isNoContent());
        assertThat(db.queryForObject("SELECT executed_at IS NOT NULL FROM service_order_service_item WHERE service_order_id=?", Boolean.class, id))
                .isTrue();
    }

    @Test
    void terminalOrdersRejectAllComponentMutations() throws Exception {
        for (String status : new String[]{"COMPLETED", "CANCELLED"}) {
            long id = order(responsible);
            long associationId = association(id, 1, 1);
            db.update("""
                    UPDATE service_order SET status=?, completed_at=CASE WHEN ?='COMPLETED' THEN now() ELSE NULL END,
                    cancelled_at=CASE WHEN ?='CANCELLED' THEN now() ELSE NULL END,
                    cancellation_reason=CASE WHEN ?='CANCELLED' THEN 'Cliente desistiu' ELSE NULL END
                    WHERE id=?
                    """, status, status, status, status, id);
            String base = "/api/service-orders/" + id;
            mvc.perform(post(base + "/parts").header("Authorization", mechanic())
                            .contentType("application/json").content(partBody(1)))
                    .andExpect(status().isConflict());
            for (String operation : new String[]{"reserveMore", "consume", "release"}) {
                String field = operation.equals("reserveMore") ? "quantityReserved"
                        : operation.equals("consume") ? "quantityConsume" : "quantityRelease";
                mvc.perform(patch(base + "/parts/" + operation).header("Authorization", mechanic())
                                .contentType("application/json")
                                .content(associationBody(associationId, field, 1)))
                        .andExpect(status().isConflict());
            }
            String serviceBody = "{\"serviceItemId\":" + serviceItem + "}";
            mvc.perform(post(base + "/service-items").header("Authorization", mechanic())
                            .contentType("application/json").content(serviceBody))
                    .andExpect(status().isConflict());
            mvc.perform(patch(base + "/service-items").header("Authorization", mechanic())
                            .contentType("application/json").content(serviceBody))
                    .andExpect(status().isConflict());
        }
        assertThat(db.queryForObject("SELECT count(*) FROM stock_moviment", Integer.class)).isZero();
        assertThat(db.queryForObject("SELECT count(*) FROM service_order_service_item", Integer.class)).isZero();
    }

    @Test
    void ordersCannotBeDeletedThroughApi() throws Exception {
        long id = order(responsible);
        mvc.perform(delete("/api/service-orders/{id}", id).header("Authorization", mechanic()))
                .andExpect(status().isMethodNotAllowed());
        mvc.perform(delete("/api/service-orders/{id}", id)
                        .header("Authorization", bearerFor("GERENTE", null, "mechanicflow.api")))
                .andExpect(status().isMethodNotAllowed());
        assertThat(db.queryForObject("SELECT count(*) FROM service_order WHERE id=?", Integer.class, id)).isOne();
    }
}
