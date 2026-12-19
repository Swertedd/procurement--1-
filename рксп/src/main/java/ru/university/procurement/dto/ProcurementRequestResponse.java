package ru.university.procurement.dto;

import java.time.LocalDate;

import ru.university.procurement.model.ProcurementStatus;

public record ProcurementRequestResponse(
        Long id,
        String itemDescription,
        int quantity,
        LocalDate neededBy,
        String requestedBy,
        ProcurementStatus status) {
}
