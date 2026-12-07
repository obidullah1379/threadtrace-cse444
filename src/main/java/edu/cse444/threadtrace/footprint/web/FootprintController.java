package edu.cse444.threadtrace.footprint.web;

import edu.cse444.threadtrace.footprint.service.FootprintService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/lots")
@Tag(name = "FR6 — Footprint Roll-up", description = "Compute Water, Energy, and CO2e per piece through lineage splits/merges")
public class FootprintController {

    private final FootprintService footprintService;

    public FootprintController(FootprintService footprintService) {
        this.footprintService = footprintService;
    }

    @GetMapping("/{lotId}/footprint")
    @PreAuthorize("hasAnyRole('ADMIN', 'FACTORY', 'BRAND', 'AUDITOR')")
    @Operation(summary = "Compute rolled-up Water, Energy, and CO2e per piece using Visitor + Allocation Strategy")
    public FootprintService.FootprintSummary getFootprint(
            @PathVariable UUID lotId,
            @RequestParam(required = false) String strategy) {
        return footprintService.calculateFootprint(lotId, strategy);
    }
}
