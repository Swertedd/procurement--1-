package ru.university.procurement.dto;


public record LoginResponse(
        boolean isLogged,
        String roles
) {
}
