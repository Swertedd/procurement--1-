package ru.university.procurement.dto;

import java.time.LocalDate;

/** Событие SSE "delivery-overdue": срок поставки прошёл, а поставка не отмечена */
public record OverdueDeliveryDto(
        Long orderId,
        Long requestId,
        String itemDescription,
        String supplierName,
        String responsible,
        LocalDate expectedDeliveryDate,
        long daysOverdue) {
}
