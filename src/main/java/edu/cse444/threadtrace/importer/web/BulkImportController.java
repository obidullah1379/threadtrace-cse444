package edu.cse444.threadtrace.importer.web;

import edu.cse444.threadtrace.importer.service.FactoryBulkImportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/imports")
@Tag(name = "FR9 — Bulk Factory Import", description = "Import daily factory CSV and Excel (.xlsx) reports with row-level validation")
public class BulkImportController {

    private final FactoryBulkImportService importService;

    public BulkImportController(FactoryBulkImportService importService) {
        this.importService = importService;
    }

    @PostMapping(value = "/factory-report", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN', 'FACTORY')")
    @Operation(summary = "Upload CSV or Excel (.xlsx) cutting/packing report; returns imported count & rejected rows with reasons")
    public FactoryBulkImportService.BulkImportReport uploadReport(@RequestParam("file") MultipartFile file) {
        return importService.importFile(file);
    }
}
