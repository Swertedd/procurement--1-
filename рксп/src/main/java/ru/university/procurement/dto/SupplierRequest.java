package ru.university.procurement.dto;

import jakarta.validation.constraints.NotBlank;

public record SupplierRequest(
        @NotBlank(message = "name не может быть пустым") String name,

        String contactInfo) {
}
