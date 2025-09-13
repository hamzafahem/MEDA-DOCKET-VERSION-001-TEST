package com.example.docket_medaf.Controller;

import java.util.List;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.docket_medaf.Dto.DataGridRequest;
import com.example.docket_medaf.Dto.FilterNode;

@RestController
@RequestMapping("/docket/api/dockets")
@CrossOrigin(origins = "*")
public class TestController {
    @GetMapping("/test/sample-requests") // <-- بدلتيها بهاد الشكل
    public Object getSampleRequests() {
        return new TestRequests();
    }

    public static class TestRequests {

        public DataGridRequest getBasicQuery() {
            DataGridRequest req = new DataGridRequest();
            req.setPage(0);
            req.setSize(10);
            req.setFields(List.of("id", "docketNumber", "sender", "receiver", "status"));
            return req;
        }

        public DataGridRequest getSearchQuery() {
            DataGridRequest req = new DataGridRequest();
            req.setPage(0);
            req.setSize(20);
            req.setFields(List.of("id", "docketNumber", "sender", "fromLocation", "toLocation"));

            // Add search
            DataGridRequest.SearchSpec search = new DataGridRequest.SearchSpec();
            search.setQ("casablanca");
            search.setFields(List.of("fromLocation", "toLocation", "sender", "receiver"));
            req.setSearch(search);

            return req;
        }

        public DataGridRequest getFilterQuery() {
            DataGridRequest req = new DataGridRequest();
            req.setPage(0);
            req.setSize(15);
            req.setFields(List.of("id", "docketNumber", "weight", "packageCount", "status"));

            // Create complex filters
            FilterNode rootFilter = new FilterNode();
            rootFilter.setLogic("AND");

            // Add conditions
            FilterNode.Condition weightCondition = new FilterNode.Condition();
            weightCondition.setField("weight");
            weightCondition.setOp("GT");
            weightCondition.setValue(5.0);

            FilterNode.Condition statusCondition = new FilterNode.Condition();
            statusCondition.setField("status");
            statusCondition.setOp("IN");
            statusCondition.setValue(List.of("SHIPPED", "IN_TRANSIT", "DELIVERED"));

            rootFilter.setConditions(List.of(weightCondition, statusCondition));

            // Add nested group
            FilterNode nestedGroup = new FilterNode();
            nestedGroup.setLogic("OR");

            FilterNode.Condition senderCondition = new FilterNode.Condition();
            senderCondition.setField("sender");
            senderCondition.setOp("LIKE");
            senderCondition.setValue("morocco");

            FilterNode.Condition packageCondition = new FilterNode.Condition();
            packageCondition.setField("packageCount");
            packageCondition.setOp("BETWEEN");
            packageCondition.setValue(List.of(1, 5));

            nestedGroup.setConditions(List.of(senderCondition, packageCondition));
            rootFilter.setGroups(List.of(nestedGroup));

            req.setFilters(rootFilter);

            // Add sorting
            DataGridRequest.SortSpec sort1 = new DataGridRequest.SortSpec();
            sort1.setField("weight");
            sort1.setDir("DESC");

            DataGridRequest.SortSpec sort2 = new DataGridRequest.SortSpec();
            sort2.setField("createdAt");
            sort2.setDir("ASC");

            req.setSort(List.of(sort1, sort2));

            return req;
        }

        public DataGridRequest getNestedFieldsQuery() {
            DataGridRequest req = new DataGridRequest();
            req.setPage(0);
            req.setSize(25);
            req.setFields(List.of(
                    "id", "docketNumber", "sender",
                    "statusHistory.statusName", "statusHistory.date",
                    "documents.type", "documents.fileName",
                    "historiques.action"));

            // Filter on nested fields
            FilterNode filters = new FilterNode();
            filters.setLogic("OR");

            FilterNode.Condition statusHistoryCondition = new FilterNode.Condition();
            statusHistoryCondition.setField("statusHistory.statusName");
            statusHistoryCondition.setOp("EQ");
            statusHistoryCondition.setValue("IN_TRANSIT");

            FilterNode.Condition documentCondition = new FilterNode.Condition();
            documentCondition.setField("documents.type");
            documentCondition.setOp("EQ");
            documentCondition.setValue("INVOICE");

            filters.setConditions(List.of(statusHistoryCondition, documentCondition));
            req.setFilters(filters);

            return req;
        }

        public DataGridRequest getGroupByQuery() {
            DataGridRequest req = new DataGridRequest();
            req.setPage(0);
            req.setSize(50);
            req.setGroupBy(List.of("status", "carrier"));

            // Add aggregations
            DataGridRequest.AggregateSpec countAgg = new DataGridRequest.AggregateSpec();
            countAgg.setFn("COUNT");
            countAgg.setField("*");
            countAgg.setAs("total_count");

            DataGridRequest.AggregateSpec sumWeightAgg = new DataGridRequest.AggregateSpec();
            sumWeightAgg.setFn("SUM");
            sumWeightAgg.setField("weight");
            sumWeightAgg.setAs("total_weight");

            DataGridRequest.AggregateSpec avgPackagesAgg = new DataGridRequest.AggregateSpec();
            avgPackagesAgg.setFn("AVG");
            avgPackagesAgg.setField("packageCount");
            avgPackagesAgg.setAs("avg_packages");

            DataGridRequest.AggregateSpec minWeightAgg = new DataGridRequest.AggregateSpec();
            minWeightAgg.setFn("MIN");
            minWeightAgg.setField("weight");
            minWeightAgg.setAs("min_weight");

            DataGridRequest.AggregateSpec maxWeightAgg = new DataGridRequest.AggregateSpec();
            maxWeightAgg.setFn("MAX");
            maxWeightAgg.setField("weight");
            maxWeightAgg.setAs("max_weight");

            req.setAggregates(List.of(countAgg, sumWeightAgg, avgPackagesAgg, minWeightAgg, maxWeightAgg));

            // Sort by aggregated field
            DataGridRequest.SortSpec sort = new DataGridRequest.SortSpec();
            sort.setField("total_weight");
            sort.setDir("DESC");
            req.setSort(List.of(sort));

            return req;
        }

        public DataGridRequest getCsvExportQuery() {
            DataGridRequest req = new DataGridRequest();
            req.setPage(0);
            req.setSize(1000); // Large size for export
            req.setFields(List.of(
                    "id", "docketNumber", "sender", "receiver",
                    "fromLocation", "toLocation", "weight", "packageCount", "status"));
            req.setExport("csv");

            // Add date filter for recent data
            FilterNode filters = new FilterNode();
            filters.setLogic("AND");

            FilterNode.Condition dateCondition = new FilterNode.Condition();
            dateCondition.setField("createdAt");
            dateCondition.setOp("GTE");
            dateCondition.setValue("2025-01-01T00:00:00");

            filters.setConditions(List.of(dateCondition));
            req.setFilters(filters);

            return req;
        }

        public DataGridRequest getNullCheckQuery() {
            DataGridRequest req = new DataGridRequest();
            req.setPage(0);
            req.setSize(20);
            req.setFields(List.of("id", "docketNumber", "flight", "carrier", "updatedAt"));

            // Filter for records with missing flight or carrier info
            FilterNode filters = new FilterNode();
            filters.setLogic("OR");

            FilterNode.Condition flightNullCondition = new FilterNode.Condition();
            flightNullCondition.setField("flight");
            flightNullCondition.setOp("IS_NULL");

            FilterNode.Condition carrierNullCondition = new FilterNode.Condition();
            carrierNullCondition.setField("carrier");
            carrierNullCondition.setOp("IS_NULL");

            FilterNode.Condition updatedAtNotNullCondition = new FilterNode.Condition();
            updatedAtNotNullCondition.setField("updatedAt");
            updatedAtNotNullCondition.setOp("NOT_NULL");

            filters.setConditions(List.of(flightNullCondition, carrierNullCondition));

            // Add a second group for records that have been updated
            FilterNode updatedGroup = new FilterNode();
            updatedGroup.setLogic("AND");
            updatedGroup.setConditions(List.of(updatedAtNotNullCondition));

            filters.setGroups(List.of(updatedGroup));
            req.setFilters(filters);

            return req;
        }
    }
}
