package ru.university.procurement.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import ru.university.procurement.model.PurchaseOrder;
import ru.university.procurement.model.PurchaseOrderStatus;
import ru.university.procurement.model.Supplier;
import ru.university.procurement.repository.PurchaseOrderRepository;
import ru.university.procurement.repository.SupplierRepository;

/**
 * Пересчёт рейтинга поставщика (0..5) по фактам поставок.
 * Рейтинг = 5 * (0.6 * доля поставок в срок + 0.4 * соответствие цены заявленной),
 * где соответствие цены по заказу = 1 - |факт - заявлено| / заявлено (не меньше 0),
 * а по поставщику берётся среднее по всем полученным заказам.
 */
@Component
@RequiredArgsConstructor
public class ReliabilityCalculator {
    public static final double MAX_SCORE = 5.0;
    private static final double ON_TIME_WEIGHT = 0.6;
    private static final double PRICE_WEIGHT = 0.4;

    private final PurchaseOrderRepository orderRepository;
    private final SupplierRepository supplierRepository;

    /** Относительное отклонение фактической цены от заявленной по заказу (0.05 = 5%) */
    public static double priceDeviation(PurchaseOrder order) {
        BigDecimal quoted = order.getAcceptedQuote().getPricePerUnit();
        BigDecimal actual = order.getActualPricePerUnit() != null ? order.getActualPricePerUnit() : quoted;
        return actual.subtract(quoted).abs().divide(quoted, 6, RoundingMode.HALF_UP).doubleValue();
    }

    /** Поставка в срок: фактическая дата не позже ожидаемой */
    public static boolean isOnTime(PurchaseOrder order) {
        return order.getActualDeliveryDate() != null
                && !order.getActualDeliveryDate().isAfter(order.getExpectedDeliveryDate());
    }

    public void recalculate(Supplier supplier) {
        List<PurchaseOrder> delivered = orderRepository.findBySupplierAndStatus(
                supplier.getId(), PurchaseOrderStatus.DELIVERED);
        if (delivered.isEmpty()) {
            return;
        }
        int onTime = 0;
        double priceSum = 0;
        for (PurchaseOrder order : delivered) {
            if (isOnTime(order)) {
                onTime++;
            }
            priceSum += Math.max(0, 1 - priceDeviation(order));
        }
        double onTimeRate = onTime / (double) delivered.size();
        double priceScore = priceSum / delivered.size();
        double score = MAX_SCORE * (ON_TIME_WEIGHT * onTimeRate + PRICE_WEIGHT * priceScore);

        supplier.setReliabilityScore(Math.round(score * 100) / 100.0);
        supplierRepository.save(supplier);
    }
}
