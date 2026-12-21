package com.devfelipemilhomes.privacy;

import com.devfelipemilhomes.client.ClientRepository;
import com.devfelipemilhomes.exception.ResourceNotFoundException;
import com.devfelipemilhomes.professional.ProfessionalRepository;
import com.devfelipemilhomes.vehicle.VehicleRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;

@Service
public class PrivacyRequestService {
    private final JdbcTemplate db;
    private final ClientRepository clients;
    private final VehicleRepository vehicles;
    private final ProfessionalRepository professionals;

    public PrivacyRequestService(JdbcTemplate db, ClientRepository clients,
                                 VehicleRepository vehicles, ProfessionalRepository professionals) {
        this.db = db;
        this.clients = clients;
        this.vehicles = vehicles;
        this.professionals = professionals;
    }

    @PreAuthorize("hasAnyRole('GERENTE', 'RECEPCIONISTA')")
    @Transactional
    public long create(PrivacyRequestDTO request) {
        boolean exists = switch (request.subjectType()) {
            case CLIENT -> clients.existsById(request.subjectId());
            case VEHICLE -> vehicles.existsById(request.subjectId());
            case PROFESSIONAL -> professionals.existsById(request.subjectId());
        };
        if (!exists) throw new ResourceNotFoundException("Subject not found");
        return db.queryForObject("""
                INSERT INTO privacy_request(subject_type, subject_id, request_type, details)
                VALUES (?,?,?,?) RETURNING id
                """, Long.class, request.subjectType().name(), request.subjectId(),
                request.requestType().name(), request.details().trim());
    }

    @PreAuthorize("hasRole('GERENTE')")
    @Transactional
    public void decide(long id, PrivacyDecisionDTO decision) {
        int changed = db.update("""
                UPDATE privacy_request SET status=?, decision_reason=?, decided_at=now(), decided_by=?
                WHERE id=? AND status='PENDING'
                """, decision.decision().name(), decision.reason().trim(), currentProfessionalId(), id);
        if (changed == 0) {
            if (db.queryForObject("SELECT count(*) FROM privacy_request WHERE id=?", Integer.class, id) == 0)
                throw new ResourceNotFoundException("Privacy request not found");
            throw new PrivacyConflictException("Privacy request has already been decided");
        }
    }

    @PreAuthorize("hasRole('GERENTE')")
    @Transactional
    public void executeErasure(long id) {
        PrivacyRequestResponse request = db.query("SELECT * FROM privacy_request WHERE id=? FOR UPDATE",
                (rs, row) -> map(rs), id).stream().findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Privacy request not found"));
        if (!"ERASURE".equals(request.requestType()) || !"APPROVED".equals(request.status())) {
            throw new PrivacyConflictException("An approved erasure request is required");
        }
        String table = switch (request.subjectType()) {
            case "CLIENT" -> "client";
            case "VEHICLE" -> "vehicle";
            default -> throw new PrivacyConflictException("Professional erasure requires separate account review");
        };
        String foreignKey = "CLIENT".equals(request.subjectType()) ? "client_id" : "vehicle_id";
        long relatedOrders = db.queryForObject(
                "SELECT count(*) FROM service_order WHERE " + foreignKey + "=?", Long.class, request.subjectId());
        if (relatedOrders > 0) {
            throw new PrivacyConflictException("Related service orders require historical review before erasure");
        }
        int deleted = db.update("DELETE FROM " + table + " WHERE id=?", request.subjectId());
        if (deleted == 0) throw new PrivacyConflictException("Subject no longer exists");
        db.update("UPDATE privacy_request SET status='COMPLETED' WHERE id=?", id);
    }

    @PreAuthorize("hasRole('GERENTE')")
    @Transactional(readOnly = true)
    public List<PrivacyRequestResponse> pending() {
        return db.query("SELECT * FROM privacy_request WHERE status='PENDING' ORDER BY requested_at, id",
                (rs, row) -> map(rs));
    }

    @PreAuthorize("hasRole('GERENTE')")
    @Transactional(readOnly = true)
    public PrivacyRequestResponse get(long id) {
        return db.query("SELECT * FROM privacy_request WHERE id=?", (rs, row) -> map(rs), id)
                .stream().findFirst().orElseThrow(() -> new ResourceNotFoundException("Privacy request not found"));
    }

    private PrivacyRequestResponse map(ResultSet rs) throws SQLException {
        return new PrivacyRequestResponse(rs.getLong("id"), rs.getString("subject_type"),
                rs.getLong("subject_id"), rs.getString("request_type"), rs.getString("status"),
                rs.getString("details"), rs.getString("decision_reason"),
                rs.getObject("requested_at", OffsetDateTime.class),
                rs.getObject("decided_at", OffsetDateTime.class),
                rs.getObject("decided_by", Long.class));
    }

    private long currentProfessionalId() {
        if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken jwt
                && jwt.getToken().getClaim("professional_id") instanceof Number number
                && number.longValue() > 0) return number.longValue();
        throw new AccessDeniedException("Professional identity is required");
    }
}
