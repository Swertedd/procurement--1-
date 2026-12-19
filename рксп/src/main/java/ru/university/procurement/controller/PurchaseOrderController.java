package ru.university.procurement.controller;

import java.io.IOException;
import java.io.UncheckedIOException;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import ru.university.procurement.dto.CsvImportResult;
import ru.university.procurement.dto.PurchaseOrderResponse;
import ru.university.procurement.dto.ReceiveRequest;
import ru.university.procurement.report.PurchaseHistoryImportService;
import ru.university.procurement.service.PurchaseOrderService;

@RequiredArgsConstructor
@RestController
@RequestMapping("/api/purchase-orders")
@Tag(name = "Purchase Order Controller")
public class PurchaseOrderController {
    private final PurchaseOrderService service;
    private final PurchaseHistoryImportService importService;

    // фактическая поставка: дата, количество, итоговая цена; пересчитывает рейтинг поставщика
    @PutMapping("/{id}/receive")
    @PreAuthorize("hasAuthority('ORDER:WRITE')")
    public PurchaseOrderResponse receive(@PathVariable Long id, @RequestBody @Valid ReceiveRequest request) {
        return service.receive(id, request);
    }

    // импорт истории закупок за прошлые периоды из CSV (для первичного расчёта рейтинга)
    @PostMapping(value = "/import", consumes = "multipart/form-data")
    @PreAuthorize("hasAuthority('ORDER:WRITE')")
    public CsvImportResult importCsv(@RequestPart("file") MultipartFile file) {
        try {
            return importService.importCsv(file.getInputStream());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
