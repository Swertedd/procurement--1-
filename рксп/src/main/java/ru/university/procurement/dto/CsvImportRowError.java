package ru.university.procurement.dto;

public record CsvImportRowError(int lineNumber, String rawLine, String message) {

}
