package ru.university.procurement.service;

import java.util.List;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import ru.university.procurement.dto.SupplierRequest;
import ru.university.procurement.dto.SupplierResponse;
import ru.university.procurement.exception.BadRequestException;
import ru.university.procurement.model.Supplier;
import ru.university.procurement.repository.SupplierRepository;

@Service
@RequiredArgsConstructor
public class SupplierService {

    private final SupplierRepository repository;

    /** sortBy: reliabilityScore (лучшие сверху) или name (по алфавиту) */
    @Cacheable(cacheNames = "suppliers", key = "#root.args[0]")
    @Transactional(readOnly = true)
    public List<SupplierResponse> findAll(String sortBy) {
        Sort sort = switch (sortBy) {
            case "reliabilityScore" -> Sort.by(Sort.Direction.DESC, "reliabilityScore").and(Sort.by("name"));
            case "name" -> Sort.by("name");
            default -> throw new BadRequestException("sortBy должен быть: reliabilityScore или name");
        };
        return repository.findAll(sort).stream().map(this::toResponse).toList();
    }

    @CacheEvict(cacheNames = "suppliers", allEntries = true)
    @Transactional
    public SupplierResponse create(SupplierRequest request) {
        Supplier supplier = Supplier.builder()
                .name(request.name())
                .contactInfo(request.contactInfo())
                .build();
        return toResponse(repository.save(supplier));
    }

    private SupplierResponse toResponse(Supplier supplier) {
        return new SupplierResponse(
                supplier.getId(),
                supplier.getName(),
                supplier.getContactInfo(),
                supplier.getReliabilityScore());
    }
}
