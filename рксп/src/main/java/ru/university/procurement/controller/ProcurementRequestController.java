package ru.university.procurement.controller;

import java.util.List;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import ru.university.procurement.dto.CreateProcurementRequest;
import ru.university.procurement.dto.ProcurementRequestResponse;
import ru.university.procurement.dto.PurchaseOrderResponse;
import ru.university.procurement.dto.QuoteRequest;
import ru.university.procurement.dto.QuoteResponse;
import ru.university.procurement.model.ProcurementStatus;
import ru.university.procurement.service.ProcurementRequestService;

@RequiredArgsConstructor
@RestController
@RequestMapping("/api/procurement-requests")
@Tag(name = "Procurement Request Controller")
public class ProcurementRequestController {
    private final ProcurementRequestService service;

    @PostMapping()
    @PreAuthorize("hasAuthority('REQUEST:WRITE')")
    public ProcurementRequestResponse create(@RequestBody @Valid CreateProcurementRequest request) {
        return service.create(request);
    }

    @GetMapping()
    @PreAuthorize("hasAuthority('REQUEST:READ')")
    public Page<ProcurementRequestResponse> getAll(
            @RequestParam(required = false) ProcurementStatus status,
            @ParameterObject @PageableDefault(page = 0, size = 10, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return service.search(status, pageable);
    }

    // предложения по заявке (от дешёвого к дорогому) - для сравнения
    @GetMapping("/{id}/quotes")
    @PreAuthorize("hasAuthority('REQUEST:READ')")
    public List<QuoteResponse> getQuotes(@PathVariable Long id) {
        return service.findQuotes(id);
    }

    @PostMapping("/{id}/quotes")
    @PreAuthorize("hasAuthority('ORDER:WRITE')")
    public QuoteResponse addQuote(@PathVariable Long id, @RequestBody @Valid QuoteRequest request) {
        return service.addQuote(id, request);
    }

    @PutMapping("/{id}/select-quote/{quoteId}")
    @PreAuthorize("hasAuthority('ORDER:WRITE')")
    public PurchaseOrderResponse selectQuote(@PathVariable Long id, @PathVariable Long quoteId) {
        return service.selectQuote(id, quoteId);
    }
}
