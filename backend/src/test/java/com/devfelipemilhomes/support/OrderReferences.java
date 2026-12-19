package com.devfelipemilhomes.support;

import org.springframework.jdbc.core.JdbcTemplate;

public record OrderReferences(long client, long professional, long vehicle) {
    public static OrderReferences create(JdbcTemplate db) {
        long client = db.queryForObject("""
                INSERT INTO client(name, cpf, phone) VALUES ('Cliente teste', '00000000191', '11990000000')
                RETURNING id
                """, Long.class);
        long professional = db.queryForObject("""
                INSERT INTO professional(name, cpf, phone) VALUES ('Profissional teste', '00000000191', '11990000000')
                RETURNING id
                """, Long.class);
        long vehicle = db.queryForObject("""
                INSERT INTO vehicle(plate, brand, model, proprietor) VALUES ('ABC1234','Marca','Modelo','Teste')
                RETURNING id
                """, Long.class);
        db.update("""
                INSERT INTO service_order(client_id, professional_id, vehicle_id, status, reported_problem, odometer)
                VALUES (?, ?, ?, 'OPEN', 'Teste', 0)
                """, client, professional, vehicle);
        return new OrderReferences(client, professional, vehicle);
    }
}
