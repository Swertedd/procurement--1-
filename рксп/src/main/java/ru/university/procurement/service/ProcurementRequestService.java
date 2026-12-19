package ru.university.procurement.service;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import ru.university.procurement.dto.CreateProcurementRequest;
import ru.university.procurement.dto.ProcurementRequestResponse;
import ru.university.procurement.dto.PurchaseOrderResponse;
import ru.university.procurement.dto.QuoteRequest;
import ru.university.procurement.dto.QuoteResponse;
import ru.university.procurement.exception.ConflictException;
import ru.university.procurement.exception.NotFoundException;
import ru.university.procurement.model.ProcurementRequest;
import ru.university.procurement.model.ProcurementStatus;
import ru.university.procurement.model.Supplier;
import ru.university.procurement.model.SupplierQuote;
import ru.university.procurement.model.User;
import ru.university.procurement.repository.ProcurementRequestRepository;
import ru.university.procurement.repository.SupplierQuoteRepository;
import ru.university.procurement.repository.SupplierRepository;
import ru.university.procurement.repository.UserRepository;
import ru.university.procurement.repository.spec.ProcurementRequestSpecifications;

@Service
@RequiredArgsConstructor
public class ProcurementRequestService {
    private final ProcurementRequestRepository repository;
    private final SupplierQuoteRepository quoteRepository;
    private final SupplierRepository supplierRepository;
    private final UserRepository userRepository;
    private final PurchaseOrderService purchaseOrderService;

    @Transactional
    public ProcurementRequestResponse create(CreateProcurementRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        User user = userRepository.findByUsername(authentication.getName())
                .orElseThrow(() -> new NotFoundException("Пользователь не найден"));

        ProcurementRequest procurementRequest = ProcurementRequest.builder()
                .itemDescription(request.itemDescription())
                .quantity(request.quantity())
                .neededBy(request.neededBy())
                .requestedBy(user)
                .build();
        return toResponse(repository.save(procurementRequest));
    }

    @Transactional(readOnly = true)
    public Page<ProcurementRequestResponse> search(ProcurementStatus status, Pageable pageable) {
        return repository.findAll(ProcurementRequestSpecifications.withFilter(status), pageable)
                .map(this::toResponse);
    }

    /** Предложения по заявке - от дешёвого к дорогому, чтобы удобно сравнивать */
    @Transactional(readOnly = true)
    public List<QuoteResponse> findQuotes(Long requestId) {
        if (!repository.existsById(requestId)) {
            throw new NotFoundException("Заявка не найдена: " + requestId);
        }
        return quoteRepository.findByRequestIdOrderByPricePerUnitAsc(requestId).stream()
                .map(this::toQuoteResponse).toList();
    }

    @Transactional
    public QuoteResponse addQuote(Long requestId, QuoteRequest request) {
        ProcurementRequest procurementRequest = repository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new NotFoundException("Заявка не найдена: " + requestId));
        if (procurementRequest.getStatus() != ProcurementStatus.OPEN
                && procurementRequest.getStatus() != ProcurementStatus.QUOTES_COLLECTED) {
            throw new ConflictException("Нельзя добавить предложение: заявка в статусе "
                    + procurementRequest.getStatus());
        }
        Supplier supplier = supplierRepository.findById(request.supplierId())
                .orElseThrow(() -> new NotFoundException("Поставщик не найден: " + request.supplierId()));
        if (quoteRepository.existsByRequestIdAndSupplierId(requestId, supplier.getId())) {
            throw new ConflictException("Предложение от поставщика \"" + supplier.getName()
                    + "\" по этой заявке уже внесено");
        }

        SupplierQuote quote = SupplierQuote.builder()
                .request(procurementRequest)
                .supplier(supplier)
                .pricePerUnit(request.pricePerUnit())
                .leadTimeDays(request.leadTimeDays())
                .build();
        procurementRequest.setStatus(ProcurementStatus.QUOTES_COLLECTED);
        return toQuoteResponse(quoteRepository.save(quote));
    }

    /** Выбор предложения: помечаем его выбранным, создаём заказ поставщику, заявка -> ORDERED */
    @Transactional
    public PurchaseOrderResponse selectQuote(Long requestId, Long quoteId) {
        ProcurementRequest procurementRequest = repository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new NotFoundException("Заявка не найдена: " + requestId));
        if (procurementRequest.getStatus() != ProcurementStatus.QUOTES_COLLECTED) {
            throw new ConflictException("Нельзя выбрать предложение: заявка в статусе "
                    + procurementRequest.getStatus());
        }
        SupplierQuote quote = quoteRepository.findByIdAndRequestId(quoteId, requestId)
                .orElseThrow(() -> new NotFoundException(
                        "Предложение " + quoteId + " не найдено в заявке " + requestId));

        quote.setSelected(true);
        procurementRequest.setStatus(ProcurementStatus.ORDERED);
        quoteRepository.save(quote);
        return purchaseOrderService.createFromQuote(quote);
    }

    private ProcurementRequestResponse toResponse(ProcurementRequest request) {
        return new ProcurementRequestResponse(
                request.getId(),
                request.getItemDescription(),
                request.getQuantity(),
                request.getNeededBy(),
                request.getRequestedBy().getUsername(),
                request.getStatus());
    }

    private QuoteResponse toQuoteResponse(SupplierQuote quote) {
        return new QuoteResponse(
                quote.getId(),
                quote.getRequest().getId(),
                quote.getSupplier().getId(),
                quote.getSupplier().getName(),
                quote.getPricePerUnit(),
                quote.getLeadTimeDays(),
                quote.isSelected());
    }
}
