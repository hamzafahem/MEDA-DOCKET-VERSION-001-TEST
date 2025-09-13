package com.example.docket_medaf.timeline;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

import com.example.docket_medaf.Dto.PlannedTIME.PlannedTimelineDto;
import com.example.docket_medaf.Dto.PlannedTIME.TimelineItemDto;
import com.example.docket_medaf.Entity.Docket;
import com.example.docket_medaf.Util.BusinessDayCalculator;

/**
 * Générateur de timeline automatique basé sur les règles métier:
 * - Shipped = Date LTA saisie par l'utilisateur
 * - Arrived = Shipped + 7j (ou +8j si expédié vendredi/samedi)
 * - Transfer To WH = Arrived + 1 jour ouvrable (éviter dimanche)
 * - Cleared = Arrived + 1j (ou +2j si arrivé un vendredi)
 * - Delivered = Cleared + heure random entre 3h et 12h
 */
public class TimelinePlanner {
    private static final String[] STATUS_SEQUENCE = {
            "Shipped",
            "Arrived to final destination",
            "Transfer To WH",
            "Cleared",
            "Delivered"
    };

    private TimelinePlanner() {
    }

    /**
     * Génère une timeline planifiée basée sur la date LTA
     */
    public static PlannedTimelineDto generateFromLtaDate(Docket docket, LocalDateTime ltaDate) {
        if (docket == null) {
            throw new IllegalArgumentException("Docket ne peut pas être null");
        }
        if (ltaDate == null) {
            throw new IllegalArgumentException("Date LTA ne peut pas être null");
        }

        List<TimelineItemDto> items = new ArrayList<>();

        // 1. SHIPPED = Date LTA (éviter weekend)
        ZonedDateTime shippedAt = BusinessDayCalculator.skipToNextBusinessDay(
                BusinessDayCalculator.toCasablancaZone(ltaDate));
        items.add(new TimelineItemDto(STATUS_SEQUENCE[0], shippedAt, true, "USER_INPUT"));

        // 2. ARRIVED = +7j ou +8j selon jour d'expédition
        int transitDays = calculateTransitDays(shippedAt);
        ZonedDateTime arrivedAt = BusinessDayCalculator.addBusinessDays(shippedAt, transitDays);
        arrivedAt = BusinessDayCalculator.skipToNextBusinessDay(arrivedAt);
        items.add(new TimelineItemDto(STATUS_SEQUENCE[1], arrivedAt, true, "AUTO_TRANSIT"));

        // 3. TRANSFER TO WH = Arrived + 1 jour ouvrable (éviter dimanche)
        ZonedDateTime transferAt = BusinessDayCalculator.addBusinessDays(arrivedAt, 1);
        // Si tombe un dimanche, décaler au lundi
        if (transferAt.getDayOfWeek() == DayOfWeek.SUNDAY) {
            transferAt = transferAt.plusDays(1);
        }
        transferAt = BusinessDayCalculator.skipToNextBusinessDay(transferAt);
        items.add(new TimelineItemDto(STATUS_SEQUENCE[2], transferAt, true, "AUTO_TRANSFER"));

        // 4. CLEARED = Arrived + délai selon jour d'arrivée
        int clearanceDays = calculateClearanceDays(arrivedAt);
        ZonedDateTime clearedAt = BusinessDayCalculator.addBusinessDays(arrivedAt, clearanceDays);
        clearedAt = BusinessDayCalculator.skipToNextBusinessDay(clearedAt);
        items.add(new TimelineItemDto(STATUS_SEQUENCE[3], clearedAt, true, "AUTO_CLEARANCE"));

        // 5. DELIVERED = Cleared + random 3-12h
        ZonedDateTime deliveredAt = addRandomDeliveryHours(clearedAt);
        items.add(new TimelineItemDto(STATUS_SEQUENCE[4], deliveredAt, true, "AUTO_DELIVERY"));

        return new PlannedTimelineDto(docket.getId(), docket.getDocketNumber(), items);
    }

    /**
     * Calcule le délai de transit selon le jour d'expédition
     * Vendredi/Samedi = 8 jours, sinon 7 jours
     */
    private static int calculateTransitDays(ZonedDateTime shippedAt) {
        DayOfWeek dayOfWeek = shippedAt.getDayOfWeek();
        return (dayOfWeek == DayOfWeek.FRIDAY || dayOfWeek == DayOfWeek.SATURDAY) ? 8 : 7;
    }

    /**
     * Calcule le délai de dédouanement selon le jour d'arrivée
     * Vendredi = 2 jours, sinon 1 jour
     */
    private static int calculateClearanceDays(ZonedDateTime arrivedAt) {
        return (arrivedAt.getDayOfWeek() == DayOfWeek.FRIDAY) ? 2 : 1;
    }

    /**
     * Ajoute une durée aléatoire entre 3 et 12 heures pour la livraison
     * Évite les weekends et assure que c'est pendant les heures ouvrables
     */
    private static ZonedDateTime addRandomDeliveryHours(ZonedDateTime clearedAt) {
        // Générer un nombre aléatoire d'heures entre 3 et 12
        int randomHours = ThreadLocalRandom.current().nextInt(3, 13); // 3 inclus, 13 exclus

        ZonedDateTime deliveryTime = clearedAt.plusHours(randomHours);

        // S'assurer que c'est un jour ouvrable
        deliveryTime = BusinessDayCalculator.skipToNextBusinessDay(deliveryTime);

        // Ajuster l'heure si nécessaire (entre 8h et 18h)
        int hour = deliveryTime.getHour();
        if (hour < 8) {
            deliveryTime = deliveryTime.withHour(8);
        } else if (hour > 18) {
            // Reporter au lendemain à 8h
            deliveryTime = BusinessDayCalculator.skipToNextBusinessDay(deliveryTime.plusDays(1))
                    .withHour(8).withMinute(0).withSecond(0);
        }

        return deliveryTime;
    }

    /**
     * Génère des minutes aléatoires pour rendre les horaires plus réalistes
     */
    private static ZonedDateTime addRandomMinutes(ZonedDateTime base) {
        int randomMinutes = ThreadLocalRandom.current().nextInt(0, 60);
        return base.withMinute(randomMinutes).withSecond(0);
    }
}