package ru.university.procurement.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;

/**
 * Приёмка поставки. actualDeliveryDate не указана - берётся сегодняшняя дата;
 * actualPricePerUnit не указана - считаем, что цена совпала с заявленной.
 */
public record ReceiveRequest(
        @PastOrPresent(message = "actualDeliveryDate не может быть в будущем") LocalDate actualDeliveryDate,

        @NotNull(message = "receivedQuantity обязателен") @Min(value = 0, message = "receivedQuantity не может быть отрицательным") Integer receivedQuantity,

        @DecimalMin(value = "0.01", message = "actualPricePerUnit должен быть больше 0") BigDecimal actualPricePerUnit) {
}
