package com.example.docket_medaf.Service;

import com.example.docket_medaf.Entity.Docket;
import com.example.docket_medaf.Entity.Status;
import com.example.docket_medaf.Repository.DocketRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.function.Predicate;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class DocketExportService {

    private final DocketRepository docketRepository;
    private static final ZoneId MA_TZ = ZoneId.of("Africa/Casablanca");

    public enum DateBy {
        created, shipped, arrivedFinal, transferToWH, cleared, delivered, latestStatus
    }

    public byte[] export(String format,
            List<String> statuses,
            LocalDate fromDate,
            LocalDate toDate,
            DateBy dateBy) throws Exception {

        // حمل الداتا من الريبو
        List<Docket> all = switch (dateBy) {
            case created -> docketRepository.findAllWithStatusesCreatedBetween(
                    startOfDay(fromDate), startOfNextDay(toDate));
            default -> docketRepository.findAllWithStatuses();
        };

        // خريطة: DateBy -> اسم الستاتس
        Map<DateBy, String> statusMap = Map.of(
                DateBy.shipped, "Shipped",
                DateBy.arrivedFinal, "Arrived to final destination",
                DateBy.transferToWH, "Transfer To WH",
                DateBy.cleared, "Cleared",
                DateBy.delivered, "Delivered");

        // فلترة بالتاريخ
        Predicate<Docket> dateFilter = d -> true;
        if (dateBy != DateBy.created) {
            dateFilter = d -> {
                LocalDateTime ref = switch (dateBy) {
                    case shipped -> firstStatusDate(d, statusMap.get(DateBy.shipped));
                    case arrivedFinal -> firstStatusDate(d, statusMap.get(DateBy.arrivedFinal));
                    case transferToWH -> firstStatusDate(d, statusMap.get(DateBy.transferToWH));
                    case cleared -> firstStatusDate(d, statusMap.get(DateBy.cleared));
                    case delivered -> firstStatusDate(d, statusMap.get(DateBy.delivered));
                    case latestStatus -> latestStatusDate(d);
                    default -> null;
                };
                if (ref == null)
                    return false;
                if (fromDate != null && ref.isBefore(startOfDay(fromDate)))
                    return false;
                if (toDate != null && !ref.isBefore(startOfNextDay(toDate)))
                    return false; // [from, to]
                return true;
            };
        }

        // فلترة حسب الcurrent status (اختياري)
        Predicate<Docket> statusFilter = d -> true;
        if (statuses != null && !statuses.isEmpty()) {
            Set<String> wanted = statuses.stream()
                    .map(String::trim).filter(s -> !s.isEmpty())
                    .collect(Collectors.toSet());
            statusFilter = d -> d.getStatus() != null && wanted.contains(d.getStatus());
        }

        List<Docket> rows = all.stream().filter(dateFilter).filter(statusFilter).toList();

        return "csv".equalsIgnoreCase(format)
                ? buildCsv(rows)
                : buildXlsx(rows);
    }

    // ===== Helpers =====

    private static LocalDateTime startOfDay(LocalDate d) {
        return d == null ? null : d.atStartOfDay(MA_TZ).toLocalDateTime();
    }

    private static LocalDateTime startOfNextDay(LocalDate d) {
        return d == null ? null : d.plusDays(1).atStartOfDay(MA_TZ).toLocalDateTime();
    }

    private static LocalDateTime firstStatusDate(Docket d, String statusName) {
        if (d.getStatusHistory() == null)
            return null;
        return d.getStatusHistory().stream()
                .filter(s -> statusName.equalsIgnoreCase(s.getStatusName()))
                .map(Status::getDate)
                .filter(Objects::nonNull)
                .sorted()
                .findFirst()
                .orElse(null);
    }

    private static LocalDateTime latestStatusDate(Docket d) {
        if (d.getStatusHistory() == null)
            return null;
        return d.getStatusHistory().stream()
                .map(Status::getDate)
                .filter(Objects::nonNull)
                .max(LocalDateTime::compareTo)
                .orElse(null);
    }

    private static String safe(Object o) {
        return o == null ? "" : o.toString();
    }

    private static String receivedBlock(Docket d) {
        // استعمل حقل received إلا كان، وإلا بلوك ثابت
        if (d.getReceiver() != null && !d.getReceiver().isBlank())
            return d.getReceiver();
        return String.join("\n",
                "MEDAFRICA LOGISTICS",
                "195 BD EMILE ZOLA ETG 7 N°21",
                "CASABLANCA MAROC");
    }

    private static String fmt(LocalDateTime dt) {
        return dt == null ? "" : dt.toString(); // تقدر تبدّلها format آخر مثلاً yyyy-MM-dd HH:mm
    }

    // ===== CSV =====
    private static byte[] buildCsv(List<Docket> rows) {
        String[] header = {
                "Docket N", "Created At", "Sender", "Flight", "Carrier",
                "N of Package", "Weight",
                "Current Status", "Latest Status Date",
                "Shipped", "Arrived to final destination", "Transfer To WH", "Cleared", "Delivered",
                "Received"
        };
        StringBuilder sb = new StringBuilder();
        sb.append(String.join(",", Arrays.stream(header).map(DocketExportService::csvq).toList())).append("\n");

        for (Docket d : rows) {
            String shipped = fmt(firstStatusDate(d, "Shipped"));
            String arrivedFin = fmt(firstStatusDate(d, "Arrived to final destination"));
            String transferWh = fmt(firstStatusDate(d, "Transfer To WH"));
            String cleared = fmt(firstStatusDate(d, "Cleared"));
            String delivered = fmt(firstStatusDate(d, "Delivered"));
            String latest = fmt(latestStatusDate(d));

            List<String> cols = List.of(
                    csvq(safe(d.getDocketNumber())),
                    csvq(fmt(d.getCreatedAt())),
                    csvq(safe(d.getSender())),
                    csvq(safe(d.getFlight())),
                    csvq(safe(d.getCarrier())),
                    csvq(safe(d.getPackageCount())),
                    csvq(safe(d.getWeight())),
                    csvq(safe(d.getStatus())),
                    csvq(latest),
                    csvq(shipped),
                    csvq(arrivedFin),
                    csvq(transferWh),
                    csvq(cleared),
                    csvq(delivered),
                    csvq(receivedBlock(d)));
            sb.append(String.join(",", cols)).append("\n");
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static String csvq(Object v) {
        String s = v == null ? "" : v.toString();
        s = s.replace("\"", "\"\"");
        return "\"" + s + "\"";
    }

    // ===== XLSX =====
    private static byte[] buildXlsx(List<Docket> rows) throws Exception {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sh = wb.createSheet("Dockets");
            int r = 0;
            String[] header = {
                    "Docket N", "Created At", "Sender", "Flight", "Carrier",
                    "N of Package", "Weight",
                    "Current Status", "Latest Status Date",
                    "Shipped", "Arrived to final destination", "Transfer To WH", "Cleared", "Delivered",
                    "Received"
            };
            Row hr = sh.createRow(r++);
            for (int i = 0; i < header.length; i++)
                hr.createCell(i).setCellValue(header[i]);

            for (Docket d : rows) {
                Row row = sh.createRow(r++);
                int c = 0;
                row.createCell(c++).setCellValue(safe(d.getDocketNumber()));
                row.createCell(c++).setCellValue(fmt(d.getCreatedAt()));
                row.createCell(c++).setCellValue(safe(d.getSender()));
                row.createCell(c++).setCellValue(safe(d.getFlight()));
                row.createCell(c++).setCellValue(safe(d.getCarrier()));
                row.createCell(c++).setCellValue(d.getPackageCount() == null ? 0 : d.getPackageCount());
                row.createCell(c++).setCellValue(d.getWeight() == null ? 0.0 : d.getWeight());
                row.createCell(c++).setCellValue(safe(d.getStatus()));
                row.createCell(c++).setCellValue(fmt(latestStatusDate(d)));
                row.createCell(c++).setCellValue(fmt(firstStatusDate(d, "Shipped")));
                row.createCell(c++).setCellValue(fmt(firstStatusDate(d, "Arrived to final destination")));
                row.createCell(c++).setCellValue(fmt(firstStatusDate(d, "Transfer To WH")));
                row.createCell(c++).setCellValue(fmt(firstStatusDate(d, "Cleared")));
                row.createCell(c++).setCellValue(fmt(firstStatusDate(d, "Delivered")));
                row.createCell(c++).setCellValue(receivedBlock(d));
            }

            for (int i = 0; i < header.length; i++)
                sh.autoSizeColumn(i);
            wb.write(out);
            return out.toByteArray();
        }
    }
}
