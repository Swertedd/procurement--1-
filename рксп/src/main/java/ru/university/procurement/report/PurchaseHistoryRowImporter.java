package ru.university.procurement.report;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Set;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import ru.university.procurement.exception.InvalidFileException;
import ru.university.procurement.exception.NotFoundException;
import ru.university.procurement.model.ProcurementRequest;
import ru.university.procurement.model.ProcurementStatus;
import ru.university.procurement.model.PurchaseOrder;
import ru.university.procurement.model.PurchaseOrderStatus;
import ru.university.procurement.model.Supplier;
import ru.university.procurement.model.SupplierQuote;
import ru.university.procurement.model.User;
import ru.university.procurement.repository.ProcurementRequestRepository;
import ru.university.procurement.repository.PurchaseOrderRepository;
import ru.university.procurement.repository.SupplierQuoteRepository;
import ru.university.procurement.repository.SupplierRepository;
import ru.university.procurement.repository.UserRepository;
import ru.university.procurement.service.ReliabilityCalculator;

@Component
@RequiredArgsConstructor
public class PurchaseHistoryRowImporter {
    private final SupplierRepository supplierRepository;
    private final ProcurementRequestRepository requestRepository;
    private final SupplierQuoteRepository quoteRepository;
    private final PurchaseOrderRepository orderRepository;
    private final UserRepository userRepository;
    private final ReliabilityCalculator reliabilityCalculator;

    /**
     * Одна строка истории = завершённая закупка: заявка (CLOSED), выбранное предложение
     * и полученный заказ (DELIVERED). Каждая строка в своей транзакции:
     * ошибка в одной строке не отменяет остальные. Возвращает id поставщика.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Long importRow(String username, String supplierName, String itemDescription, int quantity,
            BigDecimal quotedPrice, BigDecimal actualPrice,
            LocalDate orderedAt, LocalDate expectedDeliveryDate, LocalDate actualDeliveryDate) {
        if (supplierName.isBlank()) {
            throw new InvalidFileException("Пустое название поставщика");
        }
        if (itemDescription.isBlank()) {
            throw new InvalidFileException("Пустое описание позиции");
        }
        if (quantity <= 0) {
            throw new InvalidFileException("Количество должно быть больше 0");
        }
        if (quotedPrice.signum() <= 0 || actualPrice.signum() <= 0) {
            throw new InvalidFileException("Цена должна быть больше 0");
        }
        if (expectedDeliveryDate.isBefore(orderedAt)) {
            throw new InvalidFileException("Ожидаемая дата поставки раньше даты заказа");
        }
        if (actualDeliveryDate.isBefore(orderedAt)) {
            throw new InvalidFileException("Фактическая дата поставки раньше даты заказа");
        }
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new NotFoundException("Пользователь не найден"));

        Supplier supplier = supplierRepository.findByName(supplierName).orElseGet(
                () -> supplierRepository.save(Supplier.builder().name(supplierName).build()));

        ProcurementRequest request = requestRepository.save(ProcurementRequest.builder()
                .itemDescription(itemDescription)
                .quantity(quantity)
                .neededBy(expectedDeliveryDate)
                .requestedBy(user)
                .status(ProcurementStatus.CLOSED)
                .build());
        SupplierQuote quote = quoteRepository.save(SupplierQuote.builder()
                .request(request)
                .supplier(supplier)
                .pricePerUnit(quotedPrice)
                .leadTimeDays((int) ChronoUnit.DAYS.between(orderedAt, expectedDeliveryDate))
                .selected(true)
                .build());
        orderRepository.save(PurchaseOrder.builder()
                .acceptedQuote(quote)
                .orderedAt(orderedAt)
                .expectedDeliveryDate(expectedDeliveryDate)
                .actualDeliveryDate(actualDeliveryDate)
                .receivedQuantity(quantity)
                .actualPricePerUnit(actualPrice)
                .status(PurchaseOrderStatus.DELIVERED)
                .build());
        return supplier.getId();
    }

    /** После импорта рейтинг пересчитывается один раз по каждому затронутому поставщику */
    @Transactional
    public void recalculateRatings(Set<Long> supplierIds) {
        for (Long supplierId : supplierIds) {
            supplierRepository.findById(supplierId).ifPresent(reliabilityCalculator::recalculate);
        }
    }
}
