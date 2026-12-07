package edu.cse444.threadtrace.compliance.web;

import edu.cse444.threadtrace.compliance.domain.ComplianceAlert;
import edu.cse444.threadtrace.compliance.domain.EvidenceDocument;
import edu.cse444.threadtrace.compliance.service.EvidenceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/evidence")
@Tag(name = "FR5 — Evidence & Expiry Alerts", description = "Attach certificates/test reports and run expiry alert scans")
public class EvidenceController {

    private final EvidenceService evidenceService;

    public EvidenceController(EvidenceService evidenceService) {
        this.evidenceService = evidenceService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'FACTORY', 'AUDITOR')")
    @Operation(summary = "Upload and attach a certificate or lab test report to a supplier or lot")
    public EvidenceDocument attachEvidence(
            @RequestParam(required = false) UUID partyId,
            @RequestParam(required = false) UUID lotId,
            @RequestParam String certificateType,
            @RequestParam String certificateNumber,
            @RequestParam String issuer,
            @RequestParam String scope,
            @RequestParam String claimType,
            @RequestParam LocalDate validFrom,
            @RequestParam LocalDate validUntil,
            @RequestParam(required = false) MultipartFile file) {
        return evidenceService.attachEvidence(
                partyId, lotId, certificateType, certificateNumber, issuer, scope, claimType, validFrom, validUntil, file);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'FACTORY', 'BRAND', 'AUDITOR')")
    @Operation(summary = "List evidence documents (paginated, filterable by lotId or partyId)")
    public Page<EvidenceDocument> listEvidence(
            @RequestParam(required = false) UUID lotId,
            @RequestParam(required = false) UUID partyId,
            @PageableDefault(size = 20) Pageable pageable) {
        return evidenceService.listEvidence(lotId, partyId, pageable);
    }

    @GetMapping("/{id}/download")
    @PreAuthorize("hasAnyRole('ADMIN', 'FACTORY', 'BRAND', 'AUDITOR')")
    @Operation(summary = "Download stored evidence artifact via configured storage adapter")
    public ResponseEntity<byte[]> download(@PathVariable UUID id) {
        byte[] content = evidenceService.downloadEvidenceFile(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"evidence-" + id + ".pdf\"")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(content);
    }

    @PostMapping("/scan-expiry")
    @PreAuthorize("hasAnyRole('ADMIN', 'FACTORY', 'AUDITOR')")
    @Operation(summary = "Trigger certificate expiry scan (fires 30-day alerts & drops expired passport claims)")
    public EvidenceService.ExpiryScanSummary scanExpiry() {
        return evidenceService.scanExpiry();
    }

    @GetMapping("/alerts")
    @PreAuthorize("hasAnyRole('ADMIN', 'FACTORY', 'BRAND', 'AUDITOR')")
    @Operation(summary = "List compliance expiry alerts (paginated)")
    public Page<ComplianceAlert> listAlerts(@PageableDefault(size = 20) Pageable pageable) {
        return evidenceService.listAlerts(pageable);
    }
}
