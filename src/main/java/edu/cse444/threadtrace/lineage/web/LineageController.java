package edu.cse444.threadtrace.lineage.web;

import edu.cse444.threadtrace.lineage.dto.LineageDtos.CreateLotRequest;
import edu.cse444.threadtrace.lineage.dto.LineageDtos.LotEventResponse;
import edu.cse444.threadtrace.lineage.dto.LineageDtos.LotResponse;
import edu.cse444.threadtrace.lineage.dto.LineageDtos.RecordEventRequest;
import edu.cse444.threadtrace.lineage.dto.LineageDtos.TraceResponse;
import edu.cse444.threadtrace.lineage.dto.LineageDtos.TransformLotsRequest;
import edu.cse444.threadtrace.lineage.dto.LineageDtos.TransformLotsResponse;
import edu.cse444.threadtrace.lineage.service.HashChainService;
import edu.cse444.threadtrace.lineage.service.LineageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/lots")
@Tag(name = "FR2/FR3/FR4/FR10 — Lots, Events, Traceability & Integrity", description = "Immutable hash-chained lot events, splits/merges, mass balance, and backward/forward trace")
public class LineageController {

    private final LineageService lineageService;

    public LineageController(LineageService lineageService) {
        this.lineageService = lineageService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'FACTORY')")
    @Operation(summary = "Register a source/raw-material lot and record its initial RECEIVE event")
    public LotResponse createLot(@Valid @RequestBody CreateLotRequest request) {
        return lineageService.createLot(request);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'FACTORY', 'BRAND', 'AUDITOR')")
    @Operation(summary = "List lots (paginated; automatically scoped to caller's brandId for BRAND role)")
    public Page<LotResponse> listLots(@PageableDefault(size = 20) Pageable pageable) {
        return lineageService.listLots(pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'FACTORY', 'BRAND', 'AUDITOR')")
    @Operation(summary = "Get lot details (enforces per-brand isolation)")
    public LotResponse getLot(@PathVariable UUID id) {
        return lineageService.getLot(id);
    }

    @PostMapping("/{id}/events")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'FACTORY')")
    @Operation(summary = "Append an immutable hash-chained event to a lot (with State & Mass Balance checks)")
    public LotEventResponse recordEvent(@PathVariable UUID id, @Valid @RequestBody RecordEventRequest request) {
        return lineageService.recordEvent(id, request);
    }

    @GetMapping("/{id}/events")
    @PreAuthorize("hasAnyRole('ADMIN', 'FACTORY', 'BRAND', 'AUDITOR')")
    @Operation(summary = "List ordered immutable events for a lot (paginated)")
    public Page<LotEventResponse> listEvents(@PathVariable UUID id, @PageableDefault(size = 50) Pageable pageable) {
        return lineageService.listEvents(id, pageable);
    }

    @PostMapping("/transform")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'FACTORY')")
    @Operation(summary = "Split (1->N) or Merge (N->1) lots with mass-balance & certified claim-cap enforcement")
    public TransformLotsResponse transformLots(@Valid @RequestBody TransformLotsRequest request) {
        return lineageService.transformLots(request);
    }

    @GetMapping("/{id}/trace/backward")
    @PreAuthorize("hasAnyRole('ADMIN', 'FACTORY', 'BRAND', 'AUDITOR')")
    @Operation(summary = "FR3/QA1: Backward trace from carton/style lot to all upstream source lots")
    public TraceResponse traceBackward(@PathVariable UUID id, @RequestParam(defaultValue = "10") int maxDepth) {
        return lineageService.trace(id, true, maxDepth);
    }

    @GetMapping("/{id}/trace/forward")
    @PreAuthorize("hasAnyRole('ADMIN', 'FACTORY', 'BRAND', 'AUDITOR')")
    @Operation(summary = "FR3/QA1: Forward trace from fabric lot to all downstream cartons and shipments")
    public TraceResponse traceForward(@PathVariable UUID id, @RequestParam(defaultValue = "10") int maxDepth) {
        return lineageService.trace(id, false, maxDepth);
    }

    @GetMapping("/{id}/verify")
    @PreAuthorize("hasAnyRole('ADMIN', 'FACTORY', 'BRAND', 'AUDITOR')")
    @Operation(summary = "FR10: Verify SHA-256 hash-chain integrity of a lot and its upstream lineage")
    public HashChainService.IntegrityReport verifyIntegrity(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "true") boolean includeLineage) {
        return lineageService.verifyIntegrity(id, includeLineage);
    }
}
