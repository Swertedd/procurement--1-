package ru.university.procurement.report;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFCell;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import ru.university.procurement.exception.BadRequestException;
import ru.university.procurement.model.PurchaseOrder;
import ru.university.procurement.model.PurchaseOrderStatus;
import ru.university.procurement.model.Supplier;
import ru.university.procurement.repository.PurchaseOrderRepository;
import ru.university.procurement.repository.SupplierRepository;
import ru.university.procurement.service.NotificationService;
import ru.university.procurement.service.ReliabilityCalculator;

/**
 * Excel-отчёт по поставщикам. Лист "Поставщики" - сводка (поставок, доля в срок,
 * средний срок, отклонение цены, рейтинг). Лист "Тепловая карта" - надёжность и
 * средняя цена каждого поставщика: чем темнее ячейка, тем выше значение.
 */
@Service
@RequiredArgsConstructor
public class SupplierReportService {
    private static final int LEVELS = 10;

    private final SupplierRepository supplierRepository;
    private final PurchaseOrderRepository orderRepository;
    private final NotificationService notificationService;

    // null в числовых полях - у поставщика ещё не было поставок
    private record SupplierStat(String name, int deliveries, Double onTimePercent, Double avgLeadDays,
            Double avgPriceDeviationPercent, Double avgPrice, double reliabilityScore) {
    }

    @Transactional(readOnly = true)
    public byte[] buildSuppliersXlsx() {
        List<SupplierStat> stats = collectStats();

        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            XSSFFont bold = workbook.createFont();
            bold.setBold(true);
            XSSFCellStyle headStyle = workbook.createCellStyle();
            headStyle.setFont(bold);
            XSSFCellStyle numberStyle = workbook.createCellStyle();
            numberStyle.setDataFormat(workbook.createDataFormat().getFormat("#,##0.00"));

            writeSummarySheet(workbook.createSheet("Поставщики"), stats, headStyle, numberStyle);
            writeHeatmapSheet(workbook, workbook.createSheet("Тепловая карта"), stats, headStyle);

            workbook.write(out);
            byte[] bytes = out.toByteArray();
            notificationService.send("report-ready", Map.of(
                    "report", "suppliers",
                    "format", "xlsx"));
            return bytes;
        } catch (IOException e) {
            throw new BadRequestException("Не удалось сформировать Excel-файл: " + e.getMessage());
        }
    }

    private List<SupplierStat> collectStats() {
        Map<Long, List<PurchaseOrder>> ordersBySupplier = new HashMap<>();
        for (PurchaseOrder order : orderRepository.findAllByStatus(PurchaseOrderStatus.DELIVERED)) {
            ordersBySupplier
                    .computeIfAbsent(order.getAcceptedQuote().getSupplier().getId(), k -> new ArrayList<>())
                    .add(order);
        }

        List<SupplierStat> result = new ArrayList<>();
        Sort sort = Sort.by(Sort.Direction.DESC, "reliabilityScore").and(Sort.by("name"));
        for (Supplier supplier : supplierRepository.findAll(sort)) {
            List<PurchaseOrder> orders = ordersBySupplier.getOrDefault(supplier.getId(), List.of());
            if (orders.isEmpty()) {
                result.add(new SupplierStat(supplier.getName(), 0, null, null, null, null,
                        supplier.getReliabilityScore()));
                continue;
            }
            int onTime = 0;
            double leadDays = 0;
            double deviation = 0;
            double price = 0;
            for (PurchaseOrder order : orders) {
                if (ReliabilityCalculator.isOnTime(order)) {
                    onTime++;
                }
                leadDays += ChronoUnit.DAYS.between(order.getOrderedAt(), order.getActualDeliveryDate());
                deviation += ReliabilityCalculator.priceDeviation(order);
                BigDecimal actual = order.getActualPricePerUnit() != null
                        ? order.getActualPricePerUnit()
                        : order.getAcceptedQuote().getPricePerUnit();
                price += actual.doubleValue();
            }
            int n = orders.size();
            result.add(new SupplierStat(supplier.getName(), n,
                    onTime * 100.0 / n, leadDays / n, deviation * 100.0 / n, price / n,
                    supplier.getReliabilityScore()));
        }
        return result;
    }

    private void writeSummarySheet(XSSFSheet sheet, List<SupplierStat> stats,
            XSSFCellStyle headStyle, XSSFCellStyle numberStyle) {
        String[] titles = { "Поставщик", "Поставок", "В срок, %", "Средний срок поставки, дн.",
                "Отклонение цены от заявленной, % (по модулю)", "Средняя цена за ед.", "Рейтинг (0-5)" };
        Row header = sheet.createRow(0);
        for (int c = 0; c < titles.length; c++) {
            header.createCell(c).setCellValue(titles[c]);
            header.getCell(c).setCellStyle(headStyle);
        }

        int rowIndex = 1;
        for (SupplierStat stat : stats) {
            Row row = sheet.createRow(rowIndex++);
            row.createCell(0).setCellValue(stat.name());
            row.createCell(1).setCellValue(stat.deliveries());
            setNumber(row, 2, stat.onTimePercent(), numberStyle);
            setNumber(row, 3, stat.avgLeadDays(), numberStyle);
            setNumber(row, 4, stat.avgPriceDeviationPercent(), numberStyle);
            setNumber(row, 5, stat.avgPrice(), numberStyle);
            setNumber(row, 6, stat.reliabilityScore(), numberStyle);
        }

        sheet.setColumnWidth(0, 30 * 256);
        for (int c = 1; c < titles.length; c++) {
            sheet.setColumnWidth(c, 24 * 256);
        }
        sheet.createFreezePane(1, 1);
    }

    private void writeHeatmapSheet(XSSFWorkbook workbook, XSSFSheet sheet, List<SupplierStat> stats,
            XSSFCellStyle headStyle) {
        Row header = sheet.createRow(0);
        String[] titles = { "Поставщик", "Надёжность (0-5)", "Средняя цена за ед." };
        for (int c = 0; c < titles.length; c++) {
            header.createCell(c).setCellValue(titles[c]);
            header.getCell(c).setCellStyle(headStyle);
        }

        double maxPrice = stats.stream().map(SupplierStat::avgPrice)
                .filter(p -> p != null).mapToDouble(Double::doubleValue).max().orElse(0);

        // надёжность: белый -> зелёный (больше = лучше); цена: белый -> красный (больше = дороже)
        Map<String, XSSFCellStyle> cache = new HashMap<>();
        int rowIndex = 1;
        for (SupplierStat stat : stats) {
            Row row = sheet.createRow(rowIndex++);
            row.createCell(0).setCellValue(stat.name());

            XSSFCell reliability = (XSSFCell) row.createCell(1);
            reliability.setCellValue(stat.reliabilityScore());
            reliability.setCellStyle(heatStyle(workbook, cache, "g",
                    level(stat.reliabilityScore(), ReliabilityCalculator.MAX_SCORE), 60, 160, 90));

            if (stat.avgPrice() != null) {
                XSSFCell price = (XSSFCell) row.createCell(2);
                price.setCellValue(stat.avgPrice());
                price.setCellStyle(heatStyle(workbook, cache, "r",
                        level(stat.avgPrice(), maxPrice), 210, 70, 60));
            }
        }
        Row legend = sheet.createRow(rowIndex + 1);
        legend.createCell(0).setCellValue(
                "Надёжность: чем зеленее, тем лучше. Цена: чем краснее, тем дороже. Пустая цена - поставок ещё не было.");

        sheet.setColumnWidth(0, 30 * 256);
        sheet.setColumnWidth(1, 20 * 256);
        sheet.setColumnWidth(2, 22 * 256);
        sheet.createFreezePane(1, 1);
    }

    private void setNumber(Row row, int column, Double value, XSSFCellStyle style) {
        if (value == null) {
            return;
        }
        XSSFCell cell = (XSSFCell) row.createCell(column);
        cell.setCellValue(value);
        cell.setCellStyle(style);
    }

    // 0 - нет значения (без заливки), 1..LEVELS - от светлого к тёмному
    private int level(double value, double max) {
        if (value <= 0 || max <= 0) {
            return 0;
        }
        return Math.max(1, (int) Math.ceil(value / max * LEVELS));
    }

    private XSSFCellStyle heatStyle(XSSFWorkbook workbook, Map<String, XSSFCellStyle> cache,
            String scale, int level, int r1, int g1, int b1) {
        return cache.computeIfAbsent(scale + level, key -> {
            XSSFCellStyle style = workbook.createCellStyle();
            style.setDataFormat(workbook.createDataFormat().getFormat("#,##0.00"));
            if (level > 0) {
                double t = level / (double) LEVELS;
                // от белого (255,255,255) к целевому цвету
                int r = (int) Math.round(255 - t * (255 - r1));
                int g = (int) Math.round(255 - t * (255 - g1));
                int b = (int) Math.round(255 - t * (255 - b1));
                style.setFillForegroundColor(new XSSFColor(new byte[] { (byte) r, (byte) g, (byte) b }, null));
                style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            }
            return style;
        });
    }
}
