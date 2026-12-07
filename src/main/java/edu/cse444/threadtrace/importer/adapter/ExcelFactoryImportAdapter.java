package edu.cse444.threadtrace.importer.adapter;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

@Component
public class ExcelFactoryImportAdapter implements FactoryFileImportAdapter {

    @Override
    public boolean supports(String filename) {
        return filename != null && filename.toLowerCase().endsWith(".xlsx");
    }

    @Override
    public List<FactoryImportRow> parse(InputStream input) throws IOException {
        List<FactoryImportRow> rows = new ArrayList<>();
        DataFormatter formatter = new DataFormatter();
        try (Workbook wb = new XSSFWorkbook(input)) {
            Sheet sheet = wb.getSheetAt(0);
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;
                String lotCode = cell(row, 0, formatter);
                if (lotCode.isBlank() && cell(row, 5, formatter).isBlank()) continue;
                rows.add(new FactoryImportRow(
                        i + 1,
                        lotCode,
                        cell(row, 1, formatter),
                        cell(row, 2, formatter),
                        cell(row, 3, formatter),
                        cell(row, 4, formatter),
                        cell(row, 5, formatter),
                        cell(row, 6, formatter),
                        cell(row, 7, formatter),
                        cell(row, 8, formatter),
                        cell(row, 9, formatter)
                ));
            }
        }
        return rows;
    }

    private static String cell(Row row, int idx, DataFormatter formatter) {
        Cell c = row.getCell(idx);
        return c == null ? "" : formatter.formatCellValue(c).trim();
    }
}
