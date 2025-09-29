package com.example.docket_medaf.Util;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Collection;
import java.util.EnumSet;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;

/**
 * Calculs des jours ouvrables pour la zone Africa/Casablanca
 * Exclut le dimanche par défaut + toutes les dates fériées (configurables)
 */
public class BusinessDayCalculator {
    private static final ZoneId CASABLANCA_ZONE = ZoneId.of("Africa/Casablanca");

    // Weekend = Dimanche فقط (بدّلها إلى {SAM, DIM} إذا بغيتي)
    private static final Set<DayOfWeek> WEEKEND = EnumSet.of(DayOfWeek.SUNDAY);

    // لائحة العطل الرسمية/الداخلية (thread-safe)
    private static final Set<LocalDate> HOLIDAYS = new CopyOnWriteArraySet<>();

    private BusinessDayCalculator() {
    }

    /* ===================== Config des jours fériés ===================== */

    /** يضبط كل العطل دفعة واحدة (مثلاً من DB أو ملف) */
    public static void setHolidayDates(Collection<LocalDate> dates) {
        HOLIDAYS.clear();
        if (dates != null)
            HOLIDAYS.addAll(dates);
    }

    /** يضيف عطلة واحدة */
    public static void addHoliday(LocalDate date) {
        if (date != null)
            HOLIDAYS.add(date);
    }

    /** يحذف جميع العطل */
    public static void clearHolidays() {
        HOLIDAYS.clear();
    }

    /** واش التاريخ عطلة؟ */
    public static boolean isHoliday(LocalDate date) {
        return HOLIDAYS.contains(date);
    }

    /* ===================== Conversions ===================== */

    /** Convertit LocalDateTime vers ZonedDateTime en zone Casablanca */
    public static ZonedDateTime toCasablancaZone(LocalDateTime localDateTime) {
        return localDateTime.atZone(CASABLANCA_ZONE);
    }

    /** Convertit ZonedDateTime vers LocalDateTime (stock DB) */
    public static LocalDateTime toLocalDateTime(ZonedDateTime zonedDateTime) {
        return zonedDateTime.withZoneSameInstant(CASABLANCA_ZONE).toLocalDateTime();
    }

    /* ===================== Business rules ===================== */

    /** يوم عمل = ليس ويكند وليس عطلة */
    public static boolean isBusinessDay(LocalDate date) {
        return !WEEKEND.contains(date.getDayOfWeek()) && !isHoliday(date);
    }

    public static boolean isBusinessDay(ZonedDateTime dateTime) {
        return isBusinessDay(dateTime.toLocalDate());
    }

    /** Vérifie si une date tombe sur un weekend (حسب WEEKEND) */
    public static boolean isWeekend(LocalDate date) {
        return WEEKEND.contains(date.getDayOfWeek());
    }

    public static boolean isWeekend(ZonedDateTime dateTime) {
        return isWeekend(dateTime.toLocalDate());
    }

    /** Décale إلى أول يوم عمل تالٍ (يتفادى الويكند + العطل) */
    public static ZonedDateTime skipToNextBusinessDay(ZonedDateTime dateTime) {
        ZonedDateTime current = dateTime;
        while (!isBusinessDay(current)) {
            current = current.plusDays(1);
        }
        return current;
    }

    /** يضيف N أيام عمل (يتفادى الويكند + العطل) */
    public static ZonedDateTime addBusinessDays(ZonedDateTime start, int businessDays) {
        if (businessDays <= 0)
            return start;

        ZonedDateTime current = start;
        int added = 0;
        while (added < businessDays) {
            current = current.plusDays(1);
            if (isBusinessDay(current)) {
                added++;
            }
        }
        return current;
    }

    /** يضيف ساعات، ومن بعد كيضمن النتيجة فـيوم عمل */
    public static ZonedDateTime addHours(ZonedDateTime start, int hours) {
        ZonedDateTime result = start.plusHours(hours);
        return skipToNextBusinessDay(result);
    }

    /** Helpers يوم الأسبوع */
    public static boolean isFriday(ZonedDateTime dateTime) {
        return dateTime.getDayOfWeek() == DayOfWeek.FRIDAY;
    }

    public static boolean isSaturday(ZonedDateTime dateTime) {
        return dateTime.getDayOfWeek() == DayOfWeek.SATURDAY;
    }

    public static boolean isSunday(ZonedDateTime dateTime) {
        return dateTime.getDayOfWeek() == DayOfWeek.SUNDAY;
    }

    /**
     * لو الأحد، حوّل للاثنين (تبقى اختيارية؛ skipToNextBusinessDay كافية غالباً)
     */
    public static ZonedDateTime avoidSunday(ZonedDateTime dateTime) {
        return isSunday(dateTime) ? dateTime.plusDays(1) : dateTime;
    }

    /** يحسب عدد أيام العمل بين تاريخين (شامل للبدا/end يومياً) */
    public static int countBusinessDaysBetween(ZonedDateTime start, ZonedDateTime end) {
        if (start.isAfter(end))
            return 0;

        int count = 0;
        ZonedDateTime current = start;
        // نزيد يوم بيوم وكنعدّ غير أيام العمل
        while (!current.isAfter(end)) {
            if (isBusinessDay(current))
                count++;
            current = current.plusDays(1);
        }
        return count;
    }
}
