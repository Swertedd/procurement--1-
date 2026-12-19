package ru.university.procurement.controller;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import ru.university.procurement.exception.BadRequestException;
import ru.university.procurement.report.SupplierReportService;
import ru.university.procurement.service.NotificationService;

@RequiredArgsConstructor
@RestController
@RequestMapping("/api/reports")
@Tag(name = "Report Controller")
public class ReportController {
    private static final String XLSX_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private final SupplierReportService reportService;
    private final NotificationService notificationService;

    // сводный отчёт по поставщикам (средний срок, отклонение цены, рейтинг) + тепловая карта
    @GetMapping("/suppliers/export")
    @PreAuthorize("hasAuthority('REPORT:READ')")
    public ResponseEntity<byte[]> exportSuppliers(@RequestParam(defaultValue = "xlsx") String format) {
        if (!"xlsx".equalsIgnoreCase(format)) {
            throw new BadRequestException("Поддерживается только format=xlsx");
        }
        byte[] file = reportService.buildSuppliersXlsx();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"suppliers.xlsx\"")
                .contentType(MediaType.parseMediaType(XLSX_TYPE))
                .body(file);
    }

    // SSE-лента: события "report-ready" (отчёт сформирован) и "delivery-overdue" (просрочена поставка)
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream() {
        return notificationService.subscribe();
    }
}
