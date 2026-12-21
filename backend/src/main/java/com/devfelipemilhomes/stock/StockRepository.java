package com.devfelipemilhomes.stock;

import com.devfelipemilhomes.part.Part;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.Optional;

public interface StockRepository extends JpaRepository<Stock, Long> {
    boolean existsByPart(Part part);
    Stock findByPart(Part part);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select stock from Stock stock where stock.part = :part")
    Optional<Stock> findByPartForUpdate(@Param("part") Part part);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select stock from Stock stock where stock.id = :id")
    Optional<Stock> findByIdForUpdate(@Param("id") Long id);
}
