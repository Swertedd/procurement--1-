package ru.university.procurement.controller;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import ru.university.procurement.dto.SupplierRequest;
import ru.university.procurement.dto.SupplierResponse;
import ru.university.procurement.service.SupplierService;

@RequiredArgsConstructor
@RestController
@RequestMapping("/api/suppliers")
@Tag(name = "Supplier Controller")
public class SupplierController {
    private final SupplierService service;

    // рейтинг поставщиков: sortBy=reliabilityScore (по умолчанию) или sortBy=name
    @GetMapping()
    @PreAuthorize("hasAuthority('SUPPLIER:READ')")
    public List<SupplierResponse> getAll(@RequestParam(defaultValue = "reliabilityScore") String sortBy) {
        return service.findAll(sortBy);
    }

    @PostMapping()
    @PreAuthorize("hasAuthority('SUPPLIER:WRITE')")
    public SupplierResponse create(@RequestBody @Valid SupplierRequest request) {
        return service.create(request);
    }
}
