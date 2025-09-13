package com.example.docket_medaf.Dto.PlannedTIME;

import java.time.ZonedDateTime;

/**
 * Représente un élément de timeline (status avec sa date planifiée)
 */
public record TimelineItemDto(
        String statusName, // "Shipped", "Arrived to final destination", etc.
        ZonedDateTime plannedAt, // Date/heure planifiée
        boolean suggested, // true = suggestion, false = confirmé
        String source // "RULES", "USER", "SYSTEM"
) {
}