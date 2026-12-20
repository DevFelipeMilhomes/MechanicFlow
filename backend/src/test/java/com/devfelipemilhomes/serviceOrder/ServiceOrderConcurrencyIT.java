package com.devfelipemilhomes.serviceOrder;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

class ServiceOrderConcurrencyIT extends ServiceOrderITSupport {
    @Test
    void simultaneousOrdersCannotReserveTheSameLastPartTwice() throws Exception {
        db.update("UPDATE stock SET quantity_on_hand=1 WHERE id=?", stock);
        long firstOrder = order(responsible);
        long secondOrder = order(otherProfessional);
        String body = "{\"partId\":" + part + ",\"quantityReserved\":1}";
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);

        Callable<Integer> first = () -> reserve(firstOrder, responsible, body, ready, start);
        Callable<Integer> second = () -> reserve(secondOrder, otherProfessional, body, ready, start);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var firstResult = executor.submit(first);
            var secondResult = executor.submit(second);
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            List<Integer> statuses = List.of(firstResult.get(20, TimeUnit.SECONDS),
                    secondResult.get(20, TimeUnit.SECONDS));
            assertThat(statuses).containsExactlyInAnyOrder(202, 409);
        } finally {
            start.countDown();
        }

        assertThat(db.queryForObject("SELECT quantity_reserved FROM stock WHERE id=?", Integer.class, stock))
                .isOne();
        assertThat(db.queryForObject("SELECT COALESCE(SUM(quantity_reserved-quantity_used),0) FROM service_order_part",
                Integer.class)).isOne();
        assertThat(db.queryForObject("SELECT count(*) FROM stock_moviment WHERE movement_type='RESERVATION'",
                Integer.class)).isOne();
    }

    @Test
    void completionAndPartAdditionCannotBothSucceed() throws Exception {
        long orderId = order(responsible);
        String authorization = mechanic();
        String body = "{\"partId\":" + part + ",\"quantityReserved\":1}";
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var addResult = executor.submit(() -> {
                ready.countDown();
                if (!start.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("Start timeout");
                return mvc.perform(post("/api/service-orders/{id}/parts", orderId)
                                .header("Authorization", authorization)
                                .contentType("application/json").content(body))
                        .andReturn().getResponse().getStatus();
            });
            var completeResult = executor.submit(() -> {
                ready.countDown();
                if (!start.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("Start timeout");
                return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                                .put("/api/service-orders/{id}", orderId)
                                .header("Authorization", authorization)
                                .contentType("application/json").content("{\"status\":\"COMPLETED\"}"))
                        .andReturn().getResponse().getStatus();
            });
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            List<Integer> statuses = List.of(addResult.get(20, TimeUnit.SECONDS),
                    completeResult.get(20, TimeUnit.SECONDS));
            assertThat(statuses).contains(409).containsAnyOf(202, 204);
        } finally {
            start.countDown();
        }

        String state = db.queryForObject("SELECT status FROM service_order WHERE id=?", String.class, orderId);
        int associations = db.queryForObject("SELECT count(*) FROM service_order_part WHERE service_order_id=?",
                Integer.class, orderId);
        int reserved = db.queryForObject("SELECT quantity_reserved FROM stock WHERE id=?", Integer.class, stock);
        if ("COMPLETED".equals(state)) {
            assertThat(associations).isZero();
            assertThat(reserved).isZero();
        } else {
            assertThat(state).isEqualTo("OPEN");
            assertThat(associations).isOne();
            assertThat(reserved).isOne();
        }
    }

    private int reserve(long orderId, long professionalId, String body,
                        CountDownLatch ready, CountDownLatch start) throws Exception {
        ready.countDown();
        if (!start.await(5, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Concurrent requests did not start together");
        }
        return mvc.perform(post("/api/service-orders/{id}/parts", orderId)
                        .header("Authorization", bearerFor("MECANICO", professionalId, "mechanicflow.api"))
                        .contentType("application/json").content(body))
                .andReturn().getResponse().getStatus();
    }
}
