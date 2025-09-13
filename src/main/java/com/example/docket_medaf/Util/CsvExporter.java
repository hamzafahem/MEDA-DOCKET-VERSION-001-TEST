package com.example.docket_medaf.Util;

import java.io.ByteArrayOutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;

public class CsvExporter {

    public static byte[] toCsv(List<Map<String, Object>> rows) {
        if (rows == null || rows.isEmpty())
            return new byte[0];
        List<String> headers = new ArrayList<>(rows.get(0).keySet());

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
                OutputStreamWriter osw = new OutputStreamWriter(baos, StandardCharsets.UTF_8);
                CSVPrinter printer = new CSVPrinter(osw,
                        CSVFormat.DEFAULT.withHeader(headers.toArray(String[]::new)))) {

            for (Map<String, Object> row : rows) {
                List<String> line = new ArrayList<>(headers.size());
                for (String h : headers) {
                    Object v = row.get(h);
                    line.add(v == null ? "" : String.valueOf(v));
                }
                printer.printRecord(line);
            }
            printer.flush();
            return baos.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("CSV export failed", e);
        }
    }
}
