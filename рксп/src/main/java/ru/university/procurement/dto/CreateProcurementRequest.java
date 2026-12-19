package ru.university.procurement.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateProcurementRequest(
        @NotBlank(message = "itemDescription не может быть пустым") String itemDescription,

        @Min(value = 1, message = "quantity должен быть больше 0") int quantity,

        @NotNull(message = "neededBy обязателен") @FutureOrPresent(message = "neededBy не может быть в прошлом") LocalDate neededBy) {
}
