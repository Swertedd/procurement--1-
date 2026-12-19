package ru.university.procurement.scheduler;

import java.util.List;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import ru.university.procurement.dto.OverdueDeliveryDto;
import ru.university.procurement.service.NotificationService;
import ru.university.procurement.service.PurchaseOrderService;

/**
 * Автоматическое уведомление ответственного о просрочке поставки:
 * срок (expectedDeliveryDate) прошёл, а actualDeliveryDate не проставлена.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OverdueDeliveryScheduler {

    private final PurchaseOrderService purchaseOrderService;
    private final NotificationService notificationService;

    // @Scheduled(cron = "0 0 9 * * 1-5")
    @Scheduled(fixedRateString = "${app.procurement.overdue-check-rate-ms:60000}")
    public void checkOverdueDeliveries() {
        List<OverdueDeliveryDto> overdue = purchaseOrderService.markOverdue();
        for (OverdueDeliveryDto item : overdue) {
            log.warn("[Поток : {}] Просрочена поставка по заказу {} ({}): ожидали {}, ответственный {}",
                    Thread.currentThread().getName(),
                    item.orderId(),
                    item.itemDescription(),
                    item.expectedDeliveryDate(),
                    item.responsible());
            notificationService.send("delivery-overdue", item);
        }
    }
}
