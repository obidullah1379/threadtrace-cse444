package edu.cse444.threadtrace.party.web;

import edu.cse444.threadtrace.party.domain.PartyType;
import edu.cse444.threadtrace.party.dto.PartyDtos.CreateFactoryRequest;
import edu.cse444.threadtrace.party.dto.PartyDtos.CreatePartyRequest;
import edu.cse444.threadtrace.party.dto.PartyDtos.CreateProductionLineRequest;
import edu.cse444.threadtrace.party.dto.PartyDtos.FactoryResponse;
import edu.cse444.threadtrace.party.dto.PartyDtos.PartyResponse;
import edu.cse444.threadtrace.party.dto.PartyDtos.ProductionLineResponse;
import edu.cse444.threadtrace.party.service.PartyService;
import edu.cse444.threadtrace.shared.security.CurrentUserService;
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
@RequestMapping("/api/v1")
@Tag(name = "FR1 — Parties & Facilities", description = "Register and query suppliers, factories, and production lines")
public class PartyController {

    private final PartyService partyService;
    private final CurrentUserService currentUserService;

    public PartyController(PartyService partyService, CurrentUserService currentUserService) {
        this.partyService = partyService;
        this.currentUserService = currentUserService;
    }

    @PostMapping("/parties")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'FACTORY')")
    @Operation(summary = "Register a supplier, mill, dye house, factory org, brand, or auditor")
    public PartyResponse createParty(@Valid @RequestBody CreatePartyRequest request) {
        return partyService.createParty(request, currentUserService.resolveAudienceRole());
    }

    @GetMapping("/parties")
    @PreAuthorize("hasAnyRole('ADMIN', 'FACTORY', 'BRAND', 'AUDITOR')")
    @Operation(summary = "List registered parties (paginated, optional filter by partyType)")
    public Page<PartyResponse> listParties(
            @RequestParam(required = false) PartyType type,
            @PageableDefault(size = 20) Pageable pageable) {
        return partyService.listParties(type, pageable, currentUserService.resolveAudienceRole());
    }

    @GetMapping("/parties/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'FACTORY', 'BRAND', 'AUDITOR')")
    @Operation(summary = "Get a party by ID with audience-appropriate field visibility")
    public PartyResponse getParty(@PathVariable UUID id) {
        return partyService.getParty(id, currentUserService.resolveAudienceRole());
    }

    @PostMapping("/factories")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'FACTORY')")
    @Operation(summary = "Register a factory facility under an owning party")
    public FactoryResponse createFactory(@Valid @RequestBody CreateFactoryRequest request) {
        return partyService.createFactory(request, currentUserService.resolveAudienceRole());
    }

    @GetMapping("/factories")
    @PreAuthorize("hasAnyRole('ADMIN', 'FACTORY', 'BRAND', 'AUDITOR')")
    @Operation(summary = "List registered factories (paginated, optional filter by partyId)")
    public Page<FactoryResponse> listFactories(
            @RequestParam(required = false) UUID partyId,
            @PageableDefault(size = 20) Pageable pageable) {
        return partyService.listFactories(partyId, pageable, currentUserService.resolveAudienceRole());
    }

    @PostMapping("/factories/{factoryId}/lines")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'FACTORY')")
    @Operation(summary = "Register a production line inside a factory")
    public ProductionLineResponse createProductionLine(
            @PathVariable UUID factoryId,
            @Valid @RequestBody CreateProductionLineRequest request) {
        return partyService.createProductionLine(factoryId, request);
    }

    @GetMapping("/factories/{factoryId}/lines")
    @PreAuthorize("hasAnyRole('ADMIN', 'FACTORY', 'BRAND', 'AUDITOR')")
    @Operation(summary = "List production lines for a factory (paginated)")
    public Page<ProductionLineResponse> listProductionLines(
            @PathVariable UUID factoryId,
            @PageableDefault(size = 20) Pageable pageable) {
        return partyService.listProductionLines(factoryId, pageable);
    }
}
