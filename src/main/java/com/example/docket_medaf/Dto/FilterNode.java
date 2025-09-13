package com.example.docket_medaf.Dto;

import java.util.ArrayList;
import java.util.List;

import lombok.Data;

@Data
public class FilterNode {
    /** "AND" | "OR" */
    private String logic = "AND";

    private List<Condition> conditions = new ArrayList<>();
    private List<FilterNode> groups = new ArrayList<>();

    @Data
    public static class Condition {
        private String field; // e.g. "statusHistory.status"
        private String op; // EQ, NE, LIKE, IN, GT, GTE, LT, LTE, BETWEEN, IS_NULL, NOT_NULL
        private Object value; // single or array (for IN/BETWEEN)
    }
}
