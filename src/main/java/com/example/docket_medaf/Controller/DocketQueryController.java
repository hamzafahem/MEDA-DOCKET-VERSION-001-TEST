package com.example.docket_medaf.Controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.example.docket_medaf.Dto.DataGridRequest;
import com.example.docket_medaf.Dto.DataGridResponse;
import com.example.docket_medaf.Repository.DocketRepository;
import com.example.docket_medaf.Util.CsvExporter;

@RestController
@RequestMapping("/docket/api/dockets")
@RequiredArgsConstructor
public class DocketQueryController {
    private final DocketRepository repository;

    @PostMapping("/query")
    public Object query(@RequestBody DataGridRequest req) {
        DataGridResponse resp = repository.queryDockets(req);

        if ("csv".equalsIgnoreCase(req.getExport())) {
            byte[] csv = CsvExporter.toCsv(resp.getData());
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"dockets.csv\"")
                    .contentType(MediaType.TEXT_PLAIN)
                    .body(csv);
        }

        return resp;
    }
}
