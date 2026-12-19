package ru.university.procurement.service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import ru.university.procurement.dto.OverdueDeliveryDto;
import ru.university.procurement.dto.PurchaseOrderResponse;
import ru.university.procurement.dto.ReceiveRequest;
import ru.university.procurement.exception.BadRequestException;
import ru.university.procurement.exception.ConflictException;
import ru.university.procurement.exception.NotFoundException;
import ru.university.procurement.model.ProcurementRequest;
import ru.university.procurement.model.ProcurementStatus;
import ru.university.procurement.model.PurchaseOrder;
import ru.university.procurement.model.PurchaseOrderStatus;
import ru.university.procurement.model.SupplierQuote;
import ru.university.procurement.repository.PurchaseOrderRepository;

@Service
@RequiredArgsConstructor
public class PurchaseOrderService {
    private final PurchaseOrderRepository repository;
    private final ReliabilityCalculator reliabilityCalculator;

    /** Создание заказа поставщику по выбранному предложению (вызывается при select-quote) */
    @Transactional
    public PurchaseOrderResponse createFromQuote(SupplierQuote quote) {
        LocalDate today = LocalDate.now();
        PurchaseOrder order = PurchaseOrder.builder()
                .acceptedQuote(quote)
                .orderedAt(today)
                .expectedDeliveryDate(today.plusDays(quote.getLeadTimeDays()))
                .build();
        return toResponse(repository.save(order));
    }

    /**
     * Фактическая поставка: фиксируем дату, количество и итоговую цену,
     * закрываем заявку и пересчитываем рейтинг поставщика.
     */
    @CacheEvict(cacheNames = "suppliers", allEntries = true)
    @Transactional
    public PurchaseOrderResponse receive(Long id, ReceiveRequest request) {
        PurchaseOrder order = repository.findByIdForUpdate(id)
                .orElseThrow(() -> new NotFoundException("Заказ не найден: " + id));
        if (order.getStatus() != PurchaseOrderStatus.PENDING
                && order.getStatus() != PurchaseOrderStatus.DELAYED) {
            throw new ConflictException("Поставку нельзя принять: заказ в статусе " + order.getStatus());
        }
        LocalDate deliveredAt = request.actualDeliveryDate() != null
                ? request.actualDeliveryDate()
                : LocalDate.now();
        if (deliveredAt.isBefore(order.getOrderedAt())) {
            throw new BadRequestException("Дата поставки не может быть раньше даты заказа (" + order.getOrderedAt() + ")");
        }

        SupplierQuote quote = order.getAcceptedQuote();
        order.setActualDeliveryDate(deliveredAt);
        order.setReceivedQuantity(request.receivedQuantity());
        order.setActualPricePerUnit(request.actualPricePerUnit() != null
                ? request.actualPricePerUnit()
                : quote.getPricePerUnit());
        order.setStatus(PurchaseOrderStatus.DELIVERED);
        repository.save(order);

        quote.getRequest().setStatus(ProcurementStatus.CLOSED);
        reliabilityCalculator.recalculate(quote.getSupplier());
        return toResponse(order);
    }

    /**
     * Просроченные поставки: срок прошёл, а фактическая дата не проставлена.
     * Такие заказы переводятся в DELAYED; по каждому возвращается событие для уведомления.
     */
    @Transactional
    public List<OverdueDeliveryDto> markOverdue() {
        LocalDate today = LocalDate.now();
        List<PurchaseOrder> overdue = repository.findOverdue(PurchaseOrderStatus.PENDING, today);
        for (PurchaseOrder order : overdue) {
            order.setStatus(PurchaseOrderStatus.DELAYED);
        }
        repository.saveAll(overdue);
        return overdue.stream().map(order -> {
            SupplierQuote quote = order.getAcceptedQuote();
            ProcurementRequest request = quote.getRequest();
            return new OverdueDeliveryDto(
                    order.getId(),
                    request.getId(),
                    request.getItemDescription(),
                    quote.getSupplier().getName(),
                    request.getRequestedBy().getUsername(),
                    order.getExpectedDeliveryDate(),
                    ChronoUnit.DAYS.between(order.getExpectedDeliveryDate(), today));
        }).toList();
    }

    private PurchaseOrderResponse toResponse(PurchaseOrder order) {
        SupplierQuote quote = order.getAcceptedQuote();
        ProcurementRequest request = quote.getRequest();
        Boolean quantityMatches = order.getReceivedQuantity() == null
                ? null
                : order.getReceivedQuantity() == request.getQuantity();
        return new PurchaseOrderResponse(
                order.getId(),
                request.getId(),
                request.getItemDescription(),
                request.getQuantity(),
                quote.getSupplier().getId(),
                quote.getSupplier().getName(),
                quote.getPricePerUnit(),
                order.getOrderedAt(),
                order.getExpectedDeliveryDate(),
                order.getActualDeliveryDate(),
                order.getReceivedQuantity(),
                quantityMatches,
                order.getActualPricePerUnit(),
                order.getStatus());
    }
}
