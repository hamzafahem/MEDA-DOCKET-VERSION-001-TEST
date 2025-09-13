package com.example.docket_medaf.Dto.PlannedTIME;

import java.util.List;

/**
 * Timeline complète planifiée pour un docket
 */
public record PlannedTimelineDto(
        Long docketId,
        String docketNumber,
        List<TimelineItemDto> items) {
}