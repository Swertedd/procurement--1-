package ru.university.procurement.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import ru.university.procurement.model.ProcurementRequest;

public interface ProcurementRequestRepository extends
        JpaRepository<ProcurementRequest, Long>, JpaSpecificationExecutor<ProcurementRequest> {

    // блокировка строки: два закупщика не выберут разные предложения по одной заявке одновременно
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ProcurementRequest r where r.id = :id")
    Optional<ProcurementRequest> findByIdForUpdate(@Param("id") Long id);
}
