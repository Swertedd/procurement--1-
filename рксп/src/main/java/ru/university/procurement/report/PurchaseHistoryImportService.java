package ru.university.procurement.report;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import ru.university.procurement.dto.CsvImportResult;
import ru.university.procurement.dto.CsvImportRowError;
import ru.university.procurement.exception.InvalidFileException;

@Service
@RequiredArgsConstructor
public class PurchaseHistoryImportService {
    private final PurchaseHistoryRowImporter importer;

    /**
     * Формат строки (даты в виде 2026-03-15):
     * supplierName,itemDescription,quantity,quotedPricePerUnit,actualPricePerUnit,orderedAt,expectedDeliveryDate,actualDeliveryDate
     */
    @CacheEvict(cacheNames = "suppliers", allEntries = true)
    public CsvImportResult importCsv(InputStream inputStream) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        List<CsvImportRowError> errors = new ArrayList<>();
        Set<Long> supplierIds = new HashSet<>();
        int total = 0;
        int imported = 0;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
            String line;
            int lineNumber = 0;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                if (lineNumber == 1 && line.toLowerCase().startsWith("supplier")) {
                    continue;
                }
                if (line.isBlank()) {
                    continue;
                }
                total++;
                try {
                    String[] parts = line.split(",");
                    if (parts.length != 8) {
                        throw new InvalidFileException("Ожидалось 8 колонок");
                    }
                    Long supplierId = importer.importRow(username,
                            parts[0].trim(), parts[1].trim(),
                            Integer.parseInt(parts[2].trim()),
                            new BigDecimal(parts[3].trim()),
                            new BigDecimal(parts[4].trim()),
                            LocalDate.parse(parts[5].trim()),
                            LocalDate.parse(parts[6].trim()),
                            LocalDate.parse(parts[7].trim()));
                    supplierIds.add(supplierId);
                    imported++;
                } catch (Exception rowException) {
                    errors.add(new CsvImportRowError(lineNumber, line, rowException.getMessage()));
                }
            }
        } catch (IOException e) {
            throw new InvalidFileException("Не удалось прочитать CSV-файл: " + e.getMessage());
        }
        importer.recalculateRatings(supplierIds);
        return new CsvImportResult(total, imported, total - imported, errors);
    }
}
