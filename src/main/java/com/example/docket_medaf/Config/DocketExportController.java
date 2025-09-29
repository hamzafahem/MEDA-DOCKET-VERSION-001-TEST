package com.example.docket_medaf.Config;

import java.time.LocalDate;
import com.example.docket_medaf.Service.DocketExportService;
import com.example.docket_medaf.Service.DocketExportService.DateBy;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.util.Arrays;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dockets")
@RequiredArgsConstructor
public class DocketExportController {
        private final DocketExportService exportService;

        @GetMapping("/export")
        public ResponseEntity<ByteArrayResource> export(
                        @RequestParam(value = "format", defaultValue = "xlsx") String format,
                        @RequestParam(value = "statuses", required = false) String statusesCsv,
                        @RequestParam(value = "from", required = false) String from,
                        @RequestParam(value = "to", required = false) String to,
                        @RequestParam(value = "dateBy", defaultValue = "created") String dateByStr) throws Exception {

                List<String> statuses = null;
                if (statusesCsv != null && !statusesCsv.isBlank()) {
                        statuses = Arrays.stream(statusesCsv.split(","))
                                        .map(String::trim).filter(s -> !s.isEmpty()).toList();
                }

                LocalDate fromDate = (from == null || from.isBlank()) ? null : LocalDate.parse(from);
                LocalDate toDate = (to == null || to.isBlank()) ? null : LocalDate.parse(to);

                DateBy dateBy = DateBy.valueOf(dateByStr);

                byte[] data = exportService.export(format, statuses, fromDate, toDate, dateBy);

                String filename = "dockets_export_" + dateBy + "_" + (from == null ? "all" : from) + "_to_"
                                + (to == null ? "now" : to)
                                + ("csv".equalsIgnoreCase(format) ? ".csv" : ".xlsx");

                MediaType mt = "csv".equalsIgnoreCase(format)
                                ? MediaType.parseMediaType("text/csv")
                                : MediaType.parseMediaType(
                                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

                return ResponseEntity.ok()
                                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                                .contentType(mt)
                                .contentLength(data.length)
                                .body(new ByteArrayResource(data));
        }
}
