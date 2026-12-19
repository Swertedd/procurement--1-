package ru.university.procurement.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import ru.university.procurement.model.PurchaseOrderStatus;

public record PurchaseOrderResponse(
        Long id,
        Long requestId,
        String itemDescription,
        int quantity,
        Long supplierId,
        String supplierName,
        BigDecimal quotedPricePerUnit,
        LocalDate orderedAt,
        LocalDate expectedDeliveryDate,
        LocalDate actualDeliveryDate,
        Integer receivedQuantity,
        Boolean quantityMatches,
        BigDecimal actualPricePerUnit,
        PurchaseOrderStatus status) {
}
