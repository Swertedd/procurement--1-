package ru.university.procurement.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record QuoteRequest(
        @NotNull(message = "supplierId обязателен") Long supplierId,

        @NotNull(message = "pricePerUnit обязателен") @DecimalMin(value = "0.01", message = "pricePerUnit должен быть больше 0") BigDecimal pricePerUnit,

        @Min(value = 0, message = "leadTimeDays не может быть отрицательным") int leadTimeDays) {
}
