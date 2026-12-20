package com.devfelipemilhomes.serviceOrder;

import com.devfelipemilhomes.support.PostgresITSupport;
import com.nimbusds.jwt.JWTClaimsSet;
import org.junit.jupiter.api.BeforeEach;

import java.time.Instant;
import java.util.Date;
import java.util.List;

abstract class ServiceOrderITSupport extends PostgresITSupport {
    protected long responsible;
    protected long otherProfessional;
    protected long client;
    protected long vehicle;
    protected long part;
    protected long stock;
    protected long serviceItem;

    @BeforeEach
    void setUpReferences() {
        responsible = db.queryForObject("""
                INSERT INTO professional(name,cpf,phone,email)
                VALUES ('Responsavel','00000000191','11900000000','responsavel@example.invalid') RETURNING id
                """, Long.class);
        otherProfessional = db.queryForObject("""
                INSERT INTO professional(name,cpf,phone,email)
                VALUES ('Outro','00000000272','11900000001','outro@example.invalid') RETURNING id
                """, Long.class);
        client = db.queryForObject("""
                INSERT INTO client(name,cpf,phone,email)
                VALUES ('Cliente','00000000353','11900000002','cliente@example.invalid') RETURNING id
                """, Long.class);
        vehicle = db.queryForObject("""
                INSERT INTO vehicle(plate,brand,model,proprietor)
                VALUES ('ABC1D23','Marca','Modelo','Cliente') RETURNING id
                """, Long.class);
        part = db.queryForObject("""
                INSERT INTO part(name,unit_price) VALUES ('Filtro',12.50) RETURNING id
                """, Long.class);
        stock = db.queryForObject("""
                INSERT INTO stock(part_id,quantity_on_hand,quantity_reserved)
                VALUES (?,10,0) RETURNING id
                """, Long.class, part);
        serviceItem = db.queryForObject("""
                INSERT INTO service_item(name,base_price) VALUES ('Troca de filtro',20.00) RETURNING id
                """, Long.class);
    }

    protected long order(long professionalId) {
        return db.queryForObject("""
                INSERT INTO service_order(vehicle_id,client_id,professional_id,status,reported_problem,odometer)
                VALUES (?,?,?,'OPEN','Ruido no motor',12000) RETURNING id
                """, Long.class, vehicle, client, professionalId);
    }

    protected String bearerFor(String role, Long professionalId, String scope) throws Exception {
        Instant now = Instant.now();
        var claims = new JWTClaimsSet.Builder().subject("5").issuer("https://issuer.invalid")
                .issueTime(Date.from(now)).expirationTime(Date.from(now.plusSeconds(300)))
                .claim("scope", scope).claim("roles", List.of(role));
        if (professionalId != null) claims.claim("professional_id", professionalId);
        return bearer(claims.build());
    }

    protected String mechanic() throws Exception {
        return bearerFor("MECANICO", responsible, "mechanicflow.api");
    }

    protected long association(long orderId, int reserved, int used) {
        return db.queryForObject("""
                INSERT INTO service_order_part(service_order_id,part_id,quantity_reserved,quantity_used,unit_price)
                VALUES (?,?,?,?,12.50) RETURNING id
                """, Long.class, orderId, part, reserved, used);
    }
}
