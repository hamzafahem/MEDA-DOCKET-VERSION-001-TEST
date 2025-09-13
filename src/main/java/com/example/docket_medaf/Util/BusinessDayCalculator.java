package com.example.docket_medaf.Util;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.EnumSet;
import java.util.Set;

/**
 * Calculs des jours ouvrables pour la zone Africa/Casablanca
 * Exclut le dimanche par défaut (modifiable selon vos besoins)
 */
public class BusinessDayCalculator {
    private static final ZoneId CASABLANCA_ZONE = ZoneId.of("Africa/Casablanca");
    // Weekend = Dimanche seulement (comme spécifié dans vos règles)
    private static final Set<DayOfWeek> WEEKEND = EnumSet.of(DayOfWeek.SUNDAY);

    private BusinessDayCalculator() {
    }

    /**
     * Convertit LocalDateTime vers ZonedDateTime en zone Casablanca
     */
    public static ZonedDateTime toCasablancaZone(LocalDateTime localDateTime) {
        return localDateTime.atZone(CASABLANCA_ZONE);
    }

    /**
     * Vérifie si une date tombe sur un weekend
     */
    public static boolean isWeekend(LocalDate date) {
        return WEEKEND.contains(date.getDayOfWeek());
    }

    /**
     * Vérifie si une date ZonedDateTime tombe sur un weekend
     */
    public static boolean isWeekend(ZonedDateTime dateTime) {
        return isWeekend(dateTime.toLocalDate());
    }

    /**
     * Décale la date au prochain jour ouvrable si elle tombe sur un weekend
     */
    public static ZonedDateTime skipToNextBusinessDay(ZonedDateTime dateTime) {
        ZonedDateTime current = dateTime;
        while (isWeekend(current.toLocalDate())) {
            current = current.plusDays(1);
        }
        return current;
    }

    /**
     * Ajoute un nombre de jours ouvrables (exclut les weekends)
     */
    public static ZonedDateTime addBusinessDays(ZonedDateTime start, int businessDays) {
        if (businessDays <= 0) {
            return start;
        }

        ZonedDateTime current = start;
        int daysAdded = 0;

        while (daysAdded < businessDays) {
            current = current.plusDays(1);
            if (!isWeekend(current.toLocalDate())) {
                daysAdded++;
            }
        }
        return current;
    }

    /**
     * Ajoute des heures et s'assure que le résultat tombe sur un jour ouvrable
     */
    public static ZonedDateTime addHours(ZonedDateTime start, int hours) {
        ZonedDateTime result = start.plusHours(hours);
        return skipToNextBusinessDay(result);
    }

    /**
     * Vérifie si une date est un vendredi
     */
    public static boolean isFriday(ZonedDateTime dateTime) {
        return dateTime.getDayOfWeek() == DayOfWeek.FRIDAY;
    }

    /**
     * Vérifie si une date est un samedi
     */
    public static boolean isSaturday(ZonedDateTime dateTime) {
        return dateTime.getDayOfWeek() == DayOfWeek.SATURDAY;
    }

    /**
     * Vérifie si une date est un dimanche
     */
    public static boolean isSunday(ZonedDateTime dateTime) {
        return dateTime.getDayOfWeek() == DayOfWeek.SUNDAY;
    }

    /**
     * Décale au lundi si la date tombe un dimanche
     */
    public static ZonedDateTime avoidSunday(ZonedDateTime dateTime) {
        if (isSunday(dateTime)) {
            return dateTime.plusDays(1); // Lundi
        }
        return dateTime;
    }

    /**
     * Convertit ZonedDateTime vers LocalDateTime pour stockage en base
     */
    public static LocalDateTime toLocalDateTime(ZonedDateTime zonedDateTime) {
        return zonedDateTime.withZoneSameInstant(CASABLANCA_ZONE).toLocalDateTime();
    }

    /**
     * Calcule le nombre de jours ouvrables entre deux dates
     */
    public static int countBusinessDaysBetween(ZonedDateTime start, ZonedDateTime end) {
        if (start.isAfter(end)) {
            return 0;
        }

        int count = 0;
        ZonedDateTime current = start;

        while (current.isBefore(end.plusDays(1))) {
            if (!isWeekend(current)) {
                count++;
            }
            current = current.plusDays(1);
        }

        return count;
    }
}