package com.devfelipemilhomes.serviceOrder;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface ServiceOrderRepository extends JpaRepository<ServiceOrder, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select serviceOrder from ServiceOrder serviceOrder where serviceOrder.id = :id")
    Optional<ServiceOrder> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            select serviceOrder from ServiceOrder serviceOrder
            where (:status is null or serviceOrder.status = :status)
              and (:vehicleId is null or serviceOrder.vehicle.id = :vehicleId)
              and (:professionalId is null or serviceOrder.professional.id = :professionalId)
            """)
    Page<ServiceOrder> search(@Param("status") ServiceOrderStatus status,
                              @Param("vehicleId") Long vehicleId,
                              @Param("professionalId") Long professionalId,
                              Pageable pageable);
}
