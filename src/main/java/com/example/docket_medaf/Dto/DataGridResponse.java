package com.example.docket_medaf.Dto;

import java.util.List;
import java.util.Map;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class DataGridResponse {
    private List<Map<String, Object>> data;
    private long total;
    private int page;
    private int size;
}
