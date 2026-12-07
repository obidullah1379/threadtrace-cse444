package edu.cse444.threadtrace.importer;

import edu.cse444.threadtrace.importer.adapter.CsvFactoryImportAdapter;
import edu.cse444.threadtrace.importer.adapter.ExcelFactoryImportAdapter;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class FactoryImportAdapterTest {

    @Test
    void csvAdapterParsesValidAndInvalidRows() throws Exception {
        String csv = """
                lotCode,parentLotCode,brandId,styleCode,materialType,processStep,quantity,unit,organicPct,recycledPct
                LOT-CSV-1,,11111111-1111-1111-1111-111111111111,ST-100,ORGANIC_COTTON,RECEIVE,500,KG,100,0
                LOT-CSV-2,LOT-CSV-1,11111111-1111-1111-1111-111111111111,ST-100,CUT_BUNDLE,CUT,450,KG,100,0
                """;
        var adapter = new CsvFactoryImportAdapter();
        assertThat(adapter.supports("cutting-report.csv")).isTrue();
        var rows = adapter.parse(new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)));
        assertThat(rows).hasSize(2);
        assertThat(rows.get(0).lotCode()).isEqualTo("LOT-CSV-1");
        assertThat(rows.get(1).parentLotCode()).isEqualTo("LOT-CSV-1");
    }

    @Test
    void excelAdapterParsesXlsxWorkbook() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            var sheet = wb.createSheet("Packing");
            var header = sheet.createRow(0);
            header.createCell(0).setCellValue("lotCode");
            var row1 = sheet.createRow(1);
            row1.createCell(0).setCellValue("LOT-XLSX-1");
            row1.createCell(2).setCellValue("11111111-1111-1111-1111-111111111111");
            row1.createCell(4).setCellValue("RECYCLED_POLY");
            row1.createCell(5).setCellValue("RECEIVE");
            row1.createCell(6).setCellValue("300");
            row1.createCell(7).setCellValue("KG");
            wb.write(out);
        }
        var adapter = new ExcelFactoryImportAdapter();
        assertThat(adapter.supports("packing.xlsx")).isTrue();
        var rows = adapter.parse(new ByteArrayInputStream(out.toByteArray()));
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).lotCode()).isEqualTo("LOT-XLSX-1");
        assertThat(rows.get(0).quantity()).isEqualTo("300");
    }
}
