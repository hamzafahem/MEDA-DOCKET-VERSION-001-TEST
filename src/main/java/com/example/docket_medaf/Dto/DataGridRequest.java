package com.example.docket_medaf.Dto;

import java.util.List;

import lombok.Data;

@Data
public class DataGridRequest {
    private Integer page = 0;
    private Integer size = 20;

    /**
     * dynamic projection fields:
     * ["id","docketNumber","sender","statusHistory.status"]
     */
    private List<String> fields;

    /** multi-sort */
    private List<SortSpec> sort;

    /** simple full-text (LIKE) across fields */
    private SearchSpec search;

    /** nested boolean filters */
    private FilterNode filters;

    /** group by (fields) + aggregates */
    private List<String> groupBy;
    private List<AggregateSpec> aggregates;

    /** export: "csv" | null */
    private String export;

    @Data
    public static class SortSpec {
        private String field;
        private String dir; // "ASC" | "DESC"
    }

    @Data
    public static class SearchSpec {
        private String q;
        private List<String> fields;
    }

    @Data
    public static class AggregateSpec {
        private String fn; // COUNT | SUM | AVG | MIN | MAX
        private String field; // e.g. "weight"
        private String as; // alias output name (optional)
    }
}
