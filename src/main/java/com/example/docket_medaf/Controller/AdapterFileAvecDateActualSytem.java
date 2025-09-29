package com.example.docket_medaf.Controller;

import org.apache.poi.ss.util.CellUtil;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.multipart.MultipartFile;

import com.example.docket_medaf.Util.BusinessDayCalculator;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.io.*;
import java.security.MessageDigest;

import java.util.*;

import org.apache.poi.ss.usermodel.*;

/**
 * POST /api/timeline/upload
 * Form-data:
 * - file: (xlsx) 👉 نفس الشكل يبقى بلا تغيير، غير كنزيد أعمدة التخطيط فالآخر
 *
 * المنطق:
 * - إلا لقى عمود "Date" كنعتبرو Shipped.
 * - إلا بغيتي نلقط رقم/مرجع الدوكيت، كيعاون فالعشوائية الثابتة (seed) باش
 * النتيجة تبقى نفسها كل مرة.
 * كندوّر على أعمدة محتملة: docket, docket_number, reference, awb, lta_ref...
 */

@RequestMapping("/api/timeline")
@RestController
public class AdapterFileAvecDateActualSytem {
    private final JdbcTemplate jdbc;

    public AdapterFileAvecDateActualSytem(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/db/tables")
    public List<String> tables() {
        return jdbc.queryForList("SHOW TABLES", String.class);
    }

    @GetMapping("/db/schema/dockets")
    public List<?> docketDesc() {
        return jdbc.queryForList("DESCRIBE dockets");
    }

    // أسماء الأعمدة اللي غانزيدو (نزيدوهم فالآخر)
    private static final String[] STATUS_COLS = new String[] {
            "Shipped (Casa)",
            "Arrived to final destination (Casa)",
            "Transfer To WH (Casa)",
            "Cleared (Casa)",
            "Delivered (Casa)"
    };

    // باش نلقط عمود الدوكيت إلى كان (اختياري)
    private static final List<String> DOCKET_CANDIDATES = Arrays.asList(
            "docket", "docket_number", "docket number", "docketnum",
            "num_docket", "reference", "ref", "awb", "lta_ref", "lta");

    // هاد الشي غير للـformat ديال الكتابة فالإكسيل (شكل بصري فقط)
    private static final DateTimeFormatter EXCEL_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final ZoneId CASA = ZoneId.of("Africa/Casablanca");

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<byte[]> uploadAndPlan(@RequestParam("file") MultipartFile file) throws Exception {
        if (file.isEmpty()) {
            return ResponseEntity.badRequest().body(("Empty file").getBytes());
        }
        // افتح الـworkbook
        try (InputStream is = file.getInputStream(); Workbook wb = new XSSFWorkbook(is)) {

            Sheet sheet = wb.getNumberOfSheets() > 0 ? wb.getSheetAt(0) : wb.createSheet("Sheet1");
            if (sheet.getPhysicalNumberOfRows() == 0) {
                return ResponseEntity.badRequest().body(("No rows found").getBytes());
            }

            // نقرأ الهيدر (الصف 0)
            Row header = sheet.getRow(0);
            if (header == null) {
                header = sheet.createRow(0);
            }

            // لقَط الأعمدة: "Date" = shipped date. وعمود الدوكيت (اختياري)
            int dateCol = findColumnIndex(header, "Date");
            if (dateCol < 0) {
                // ما لقيناش "Date" حرفياً → نحاول نلقط cols فيها date/lta
                dateCol = findFirstLike(header,
                        Arrays.asList("date lta", "lta date", "date", "shipment_date", "ship_date", "lta"));
                if (dateCol < 0) {
                    return ResponseEntity.badRequest().body(("No 'Date' column found").getBytes());
                }
            }
            int docketCol = findFirstLike(header, DOCKET_CANDIDATES);

            // زِد أعمدة النتائج فالآخر بلا ما تغيّر ترتيب القديم
            Map<String, Integer> outCols = ensureOutputColumns(header, STATUS_COLS);

            // مرّ على الصفوف ونطبّق المنطق
            int lastRow = sheet.getLastRowNum();
            for (int r = 1; r <= lastRow; r++) {
                Row row = sheet.getRow(r);
                if (row == null)
                    continue;

                // docket value لِـseed (ثابت)
                String docketKey = docketCol >= 0 ? getString(row.getCell(docketCol)) : ("row-" + r);

                // شَحْن تاريخ Shipped من "Date"
                ZonedDateTime shippedBase = readDateAsCasa(row.getCell(dateCol));
                if (shippedBase == null)
                    continue;

                // =========== نفس المنطق ===========
                Random rnd = deterministicRandom(docketKey);

                // SHIPPED: إلا كان الأحد نقبلو كما هو، وإلا كنـskipToNextBusinessDay
                ZonedDateTime shippedAt = (shippedBase.getDayOfWeek() == DayOfWeek.SUNDAY)
                        ? shippedBase
                        : BusinessDayCalculator.skipToNextBusinessDay(shippedBase);
                shippedAt = addRandomWorkingHour(shippedAt, rnd);

                // ARRIVED: +5..9 business days من Shipped، وتجنّب الأحد + random working hour
                int transitDays = rndBetween(rnd, 5, 9);
                ZonedDateTime arrivedAt = BusinessDayCalculator.addBusinessDays(shippedAt, transitDays);
                arrivedAt = BusinessDayCalculator.skipToNextBusinessDay(arrivedAt);
                if (arrivedAt.getDayOfWeek() == DayOfWeek.SUNDAY) {
                    arrivedAt = arrivedAt.plusDays(1);
                }
                arrivedAt = addRandomWorkingHour(arrivedAt, rnd);

                // TRANSFER: Arrived + 1 business day (avoid Sunday) + working hour
                ZonedDateTime transferAt = BusinessDayCalculator.addBusinessDays(arrivedAt, 1);
                if (transferAt.getDayOfWeek() == DayOfWeek.SUNDAY) {
                    transferAt = transferAt.plusDays(1);
                }
                transferAt = addRandomWorkingHour(transferAt, rnd);

                // CLEARED: Arrived + (2 if Friday else 1) business days + working hour
                int clearanceDays = (arrivedAt.getDayOfWeek() == DayOfWeek.FRIDAY) ? 2 : 1;
                ZonedDateTime clearedAt = BusinessDayCalculator.addBusinessDays(arrivedAt, clearanceDays);
                clearedAt = addRandomWorkingHour(clearedAt, rnd);

                // DELIVERED: Cleared + 3..12 ساعات (anytime)
                ZonedDateTime deliveredAt = addRandomDeliveryHoursAnytime(clearedAt, rnd);

                // كتابة القيم (Casa + UTC) فالأعمدة المضافة
                writeDateCasa(row, outCols.get("Shipped (Casa)"), shippedAt);
                writeDateCasa(row, outCols.get("Arrived to final destination (Casa)"), arrivedAt);
                writeDateCasa(row, outCols.get("Transfer To WH (Casa)"), transferAt);
                writeDateCasa(row, outCols.get("Cleared (Casa)"), clearedAt);
                writeDateCasa(row, outCols.get("Delivered (Casa)"), deliveredAt);

            }

            // رجّع الملف كـdownload
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            wb.write(bos);
            byte[] bytes = bos.toByteArray();

            String outName = suggestOutName(file.getOriginalFilename());
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.parseMediaType(
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
            headers.setContentDisposition(ContentDisposition.attachment().filename(outName).build());
            headers.setContentLength(bytes.length);

            return new ResponseEntity<>(bytes, headers, HttpStatus.OK);
        }
    }

    /* ======================= Helpers ======================= */

    private static int findColumnIndex(Row header, String exactName) {
        if (header == null)
            return -1;
        int last = header.getLastCellNum();
        for (int i = 0; i < last; i++) {
            Cell c = header.getCell(i);
            if (c != null && c.getCellType() == CellType.STRING) {
                if (exactName.equalsIgnoreCase(c.getStringCellValue().trim())) {
                    return i;
                }
            }
        }
        return -1;
    }

    private static int findFirstLike(Row header, List<String> candidates) {
        if (header == null)
            return -1;
        int last = header.getLastCellNum();
        for (String key : candidates) {
            for (int i = 0; i < last; i++) {
                Cell c = header.getCell(i);
                if (c != null && c.getCellType() == CellType.STRING) {
                    String v = c.getStringCellValue().trim().toLowerCase();
                    if (v.equals(key) || v.contains(key)) {
                        return i;
                    }
                }
            }
        }
        return -1;
    }

    /** يزيد أعمدة الإخراج فالآخر (وما يعاودش يخلقها إلا كانت موجودة) */
    private static Map<String, Integer> ensureOutputColumns(Row header, String[] names) {
        Map<String, Integer> map = new LinkedHashMap<>();
        short last = header.getLastCellNum();
        if (last < 0)
            last = 0;

        // خريطة موجودة
        Map<String, Integer> existing = new HashMap<>();
        for (int i = 0; i < last; i++) {
            Cell c = header.getCell(i);
            if (c != null && c.getCellType() == CellType.STRING) {
                existing.put(c.getStringCellValue().trim(), i);
            }
        }
        int col = last;
        for (String name : names) {
            Integer idx = existing.get(name);
            if (idx == null) {
                Cell h = header.createCell(col, CellType.STRING);
                h.setCellValue(name);
                map.put(name, col);
                col++;
            } else {
                map.put(name, idx);
            }
        }
        return map;
    }

    private static String getString(Cell c) {
        if (c == null)
            return "";
        if (c.getCellType() == CellType.STRING)
            return c.getStringCellValue().trim();
        if (c.getCellType() == CellType.NUMERIC)
            return String.valueOf((long) c.getNumericCellValue());
        if (c.getCellType() == CellType.BOOLEAN)
            return String.valueOf(c.getBooleanCellValue());
        return "";
    }

    private static ZonedDateTime readDateAsCasa(Cell c) {
        if (c == null)
            return null;
        if (c.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(c)) {
            Instant inst = c.getDateCellValue().toInstant();
            return inst.atZone(CASA);
        }
        if (c.getCellType() == CellType.STRING) {
            String s = c.getStringCellValue().trim();
            if (s.isEmpty())
                return null;
            // نحاول نفكّ التواريخ المعروفة
            try {
                // 2025-09-26 10:30 أو 26/09/2025
                LocalDateTime ldt;
                if (s.matches("\\d{4}-\\d{2}-\\d{2}.*")) {
                    ldt = LocalDateTime.parse(s.replace(" ", "T").substring(0, Math.min(s.length(), 16)));
                } else {
                    // dayfirst
                    DateTimeFormatter df = DateTimeFormatter
                            .ofPattern("[d/M/uuuu[ HH:mm]][d-M-uuuu[ HH:mm]][uuuu-M-d[ HH:mm]]");
                    ldt = LocalDateTime.parse(s, df);
                }
                return ldt.atZone(CASA);
            } catch (Exception ignore) {
                return null;
            }
        }
        return null;
    }

    private static void writeDateCasa(Row row, int casaCol, ZonedDateTime zdtCasa) {
        Cell casaCell = CellUtil.getCell(row, casaCol);
        // Excel ماكيعرفش timezone، فكنكتب نص منسّق واضح بـCasa
        casaCell.setCellValue(EXCEL_FMT.format(zdtCasa));
    }

    /* ====== نفس الدوال المساعدة للمنطق ====== */

    private static ZonedDateTime addRandomWorkingHour(ZonedDateTime base, Random rnd) {
        int hour = 8 + rnd.nextInt(10); // 8..17
        int minute = rnd.nextInt(60);
        return base.withHour(hour).withMinute(minute).withSecond(0).withNano(0);
    }

    private static ZonedDateTime addRandomDeliveryHoursAnytime(ZonedDateTime clearedAt, Random rnd) {
        int hours = 3 + rnd.nextInt(10); // 3..12
        int minutes = rnd.nextInt(60);
        ZonedDateTime dt = clearedAt.plusHours(hours);
        return dt.withMinute(minutes).withSecond(0).withNano(0);
    }

    private static int rndBetween(Random rnd, int minInclusive, int maxInclusive) {
        return minInclusive + rnd.nextInt(maxInclusive - minInclusive + 1);
    }

    /** عشوائية ثابتة per-row: نفس docket → نفس النتائج دائماً */
    private static Random deterministicRandom(String key) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] h = md.digest(key.getBytes("UTF-8"));
            long seed = 0;
            for (int i = 0; i < 8; i++) {
                seed = (seed << 8) | (h[i] & 0xff);
            }
            return new Random(seed);
        } catch (Exception e) {
            return new Random(42); // fallback
        }
    }

    private static String suggestOutName(String in) {
        String base = (in == null || !in.toLowerCase().endsWith(".xlsx")) ? "timeline"
                : in.substring(0, in.length() - 5);
        return base + "_planned.xlsx";
    }
}
