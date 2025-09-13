package com.example.docket_medaf.Dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

@Data
public class DocketUpdateRequest {
    @NotBlank
    private String docketNumber;
    @NotBlank
    private String sender;
    @NotBlank
    private String receiver;
    private String fromLocation;
    private String toLocation;
    @PositiveOrZero
    private Double weight;
    @PositiveOrZero
    private Integer packageCount;
    @NotBlank
    private String status;

    private String flight; // <-- جديد
    private String carrier; // <-- جديد
}
