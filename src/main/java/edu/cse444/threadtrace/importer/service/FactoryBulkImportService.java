package edu.cse444.threadtrace.importer.service;

import edu.cse444.threadtrace.importer.adapter.FactoryFileImportAdapter;
import edu.cse444.threadtrace.importer.adapter.FactoryImportRow;
import edu.cse444.threadtrace.lineage.domain.Lot;
import edu.cse444.threadtrace.lineage.domain.LotUnit;
import edu.cse444.threadtrace.lineage.dto.LineageDtos.CreateLotRequest;
import edu.cse444.threadtrace.lineage.dto.LineageDtos.OutputLotSpec;
import edu.cse444.threadtrace.lineage.dto.LineageDtos.ParentAllocation;
import edu.cse444.threadtrace.lineage.dto.LineageDtos.TransformLotsRequest;
import edu.cse444.threadtrace.lineage.repository.LotRepository;
import edu.cse444.threadtrace.lineage.service.LineageService;
import edu.cse444.threadtrace.shared.error.DomainRuleViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * FR9: Bulk factory import service (CSV & Excel .xlsx via Adapter Pattern) with
 * row-by-row validation and detailed rejection reporting.
 */
@Service
public class FactoryBulkImportService {

    private static final Logger log = LoggerFactory.getLogger(FactoryBulkImportService.class);

    private final List<FactoryFileImportAdapter> adapters;
    private final LineageService lineageService;
    private final LotRepository lotRepository;

    public FactoryBulkImportService(List<FactoryFileImportAdapter> adapters,
                                    LineageService lineageService,
                                    LotRepository lotRepository) {
        this.adapters = adapters;
        this.lineageService = lineageService;
        this.lotRepository = lotRepository;
    }

    public record RejectedRow(int rowNumber, String lotCode, String reason) {}
    public record BulkImportReport(UUID importId, String filename, int totalRows, int importedRows,
                                   int rejectedRows, List<RejectedRow> rejections) {}

    public BulkImportReport importFile(MultipartFile file) {
        String filename = file.getOriginalFilename() != null ? file.getOriginalFilename() : "upload.csv";
        FactoryFileImportAdapter adapter = adapters.stream()
                .filter(a -> a.supports(filename))
                .findFirst()
                .orElseThrow(() -> new DomainRuleViolationException("Unsupported file format: " + filename + " (use .csv or .xlsx)"));

        List<FactoryImportRow> rows;
        try {
            rows = adapter.parse(file.getInputStream());
        } catch (IOException e) {
            throw new DomainRuleViolationException("Failed to parse file '%s': %s".formatted(filename, e.getMessage()));
        }

        int imported = 0;
        List<RejectedRow> rejections = new ArrayList<>();

        for (FactoryImportRow row : rows) {
            try {
                processSingleRow(row);
                imported++;
            } catch (Exception ex) {
                rejections.add(new RejectedRow(row.rowNumber(), row.lotCode(), ex.getMessage()));
            }
        }

        log.info("Bulk import completed file={} total={} imported={} rejected={}",
                filename, rows.size(), imported, rejections.size());

        return new BulkImportReport(UUID.randomUUID(), filename, rows.size(), imported, rejections.size(), rejections);
    }

    private void processSingleRow(FactoryImportRow row) {
        if (row.lotCode().isBlank()) throw new IllegalArgumentException("lotCode is required");
        if (row.brandId().isBlank()) throw new IllegalArgumentException("brandId is required");
        if (row.materialType().isBlank()) throw new IllegalArgumentException("materialType is required");
        if (row.quantity().isBlank()) throw new IllegalArgumentException("quantity is required");

        UUID brandId = UUID.fromString(row.brandId());
        BigDecimal qty = new BigDecimal(row.quantity());
        if (qty.compareTo(BigDecimal.ZERO) <= 0) throw new IllegalArgumentException("quantity must be positive");
        LotUnit unit = LotUnit.valueOf(row.unit().toUpperCase());
        BigDecimal orgPct = row.organicPct().isBlank() ? BigDecimal.ZERO : new BigDecimal(row.organicPct());
        BigDecimal recPct = row.recycledPct().isBlank() ? BigDecimal.ZERO : new BigDecimal(row.recycledPct());
        String step = row.processStep().isBlank() ? "RECEIVE" : row.processStep().toUpperCase();

        if ("RECEIVE".equals(step) && row.parentLotCode().isBlank()) {
            lineageService.createLot(new CreateLotRequest(
                    row.lotCode(), brandId, row.styleCode(), row.materialType(),
                    unit, qty, orgPct, recPct, null, null, null));
        } else {
            List<ParentAllocation> parents = new ArrayList<>();
            if (!row.parentLotCode().isBlank()) {
                Lot parent = lotRepository.findByLotCode(row.parentLotCode())
                        .orElseThrow(() -> new IllegalArgumentException("Parent lotCode not found: " + row.parentLotCode()));
                parents.add(new ParentAllocation(parent.getId(), parent.getQuantity()));
            }
            lineageService.transformLots(new TransformLotsRequest(
                    step, brandId, null, null, parents,
                    List.of(new OutputLotSpec(row.lotCode(), row.styleCode(), row.materialType(), unit, qty, orgPct, recPct)),
                    null));
        }
    }
}
