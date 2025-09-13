package com.example.docket_medaf.Dto.PlannedTIME;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;

/**
 * DTO pour valider un status avec sa date
 */
public record StatusValidationDto(
        String statusName,
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss") LocalDateTime validatedAt) {
}
