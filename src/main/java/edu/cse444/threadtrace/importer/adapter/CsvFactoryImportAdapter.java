package edu.cse444.threadtrace.importer.adapter;

import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

@Component
public class CsvFactoryImportAdapter implements FactoryFileImportAdapter {

    @Override
    public boolean supports(String filename) {
        return filename != null && filename.toLowerCase().endsWith(".csv");
    }

    @Override
    public List<FactoryImportRow> parse(InputStream input) throws IOException {
        List<FactoryImportRow> rows = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            String header = reader.readLine(); // skip header
            if (header == null) return rows;

            String line;
            int rowNum = 1;
            while ((line = reader.readLine()) != null) {
                rowNum++;
                if (line.isBlank()) continue;
                String[] cols = line.split(",", -1);
                rows.add(new FactoryImportRow(
                        rowNum,
                        col(cols, 0), col(cols, 1), col(cols, 2), col(cols, 3), col(cols, 4),
                        col(cols, 5), col(cols, 6), col(cols, 7), col(cols, 8), col(cols, 9)
                ));
            }
        }
        return rows;
    }

    private static String col(String[] cols, int index) {
        return index < cols.length ? cols[index].trim() : "";
    }
}
