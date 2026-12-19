package ru.university.procurement.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import ru.university.procurement.model.PurchaseOrder;
import ru.university.procurement.model.PurchaseOrderStatus;

public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from PurchaseOrder o where o.id = :id")
    Optional<PurchaseOrder> findByIdForUpdate(@Param("id") Long id);

    // заказы, у которых срок поставки прошёл, а факт поставки не отмечен
    @Query("""
            select o from PurchaseOrder o
            join fetch o.acceptedQuote q
            join fetch q.request r
            join fetch r.requestedBy
            join fetch q.supplier
            where o.status = :status
              and o.expectedDeliveryDate < :today
              and o.actualDeliveryDate is null
            """)
    List<PurchaseOrder> findOverdue(@Param("status") PurchaseOrderStatus status,
            @Param("today") LocalDate today);

    // все полученные заказы одного поставщика - для пересчёта рейтинга
    @Query("""
            select o from PurchaseOrder o
            join fetch o.acceptedQuote q
            where q.supplier.id = :supplierId
              and o.status = :status
            """)
    List<PurchaseOrder> findBySupplierAndStatus(@Param("supplierId") Long supplierId,
            @Param("status") PurchaseOrderStatus status);

    // все полученные заказы со всеми связями - для Excel-отчёта
    @Query("""
            select o from PurchaseOrder o
            join fetch o.acceptedQuote q
            join fetch q.supplier
            where o.status = :status
            """)
    List<PurchaseOrder> findAllByStatus(@Param("status") PurchaseOrderStatus status);
}
