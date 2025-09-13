package com.example.docket_medaf.Dto;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DocketDto {
    private Long id;
    private String docketNumber;
    private String sender;
    private String receiver;
    private String fromLocation;
    private String toLocation;
    private Double weight;
    private Integer packageCount;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
