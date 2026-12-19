package ru.university.procurement.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import ru.university.procurement.model.SupplierQuote;

public interface SupplierQuoteRepository extends JpaRepository<SupplierQuote, Long> {
    List<SupplierQuote> findByRequestIdOrderByPricePerUnitAsc(Long requestId);

    Optional<SupplierQuote> findByIdAndRequestId(Long id, Long requestId);

    boolean existsByRequestIdAndSupplierId(Long requestId, Long supplierId);
}
