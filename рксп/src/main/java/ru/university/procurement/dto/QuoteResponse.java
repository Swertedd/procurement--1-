package ru.university.procurement.dto;

import java.math.BigDecimal;

public record QuoteResponse(
        Long id,
        Long requestId,
        Long supplierId,
        String supplierName,
        BigDecimal pricePerUnit,
        int leadTimeDays,
        boolean selected) {
}
