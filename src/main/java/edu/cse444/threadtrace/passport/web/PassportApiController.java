package edu.cse444.threadtrace.passport.web;

import edu.cse444.threadtrace.passport.builder.PassportDocument;
import edu.cse444.threadtrace.passport.proxy.PassportAccessPort;
import edu.cse444.threadtrace.passport.service.PassportService;
import edu.cse444.threadtrace.shared.security.AudienceRole;
import edu.cse444.threadtrace.shared.security.CurrentUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@RestController
@Tag(name = "FR7/FR8 — Digital Product Passports", description = "Versioned DPP generation, audience-scoped JSON views, and cached public JSON API")
public class PassportApiController {

    private final PassportService passportService;
    private final PassportAccessPort passportProxy;
    private final CurrentUserService currentUserService;

    public PassportApiController(PassportService passportService,
                                 PassportAccessPort passportProxy,
                                 CurrentUserService currentUserService) {
        this.passportService = passportService;
        this.passportProxy = passportProxy;
        this.currentUserService = currentUserService;
    }

    @PostMapping("/api/v1/passports")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'FACTORY')")
    @Operation(summary = "Generate or publish a new version of a Digital Product Passport for a style & shipment")
    public PassportDocument generatePassport(@Valid @RequestBody PassportService.GeneratePassportRequest request) {
        return passportService.generatePassport(request);
    }

    @GetMapping("/api/v1/passports")
    @PreAuthorize("hasAnyRole('ADMIN', 'FACTORY', 'BRAND', 'AUDITOR')")
    @Operation(summary = "List latest Digital Product Passports (paginated; automatically scoped for BRAND role)")
    public Page<PassportService.PassportSummaryDto> listPassports(@PageableDefault(size = 20) Pageable pageable) {
        UUID brandFilter = currentUserService.resolveAudienceRole() == AudienceRole.BRAND
                ? currentUserService.currentBrandId().orElse(null)
                : null;
        return passportService.listPassports(brandFilter, pageable);
    }

    @GetMapping("/api/v1/passports/{passportCode}/versions")
    @PreAuthorize("hasAnyRole('ADMIN', 'FACTORY', 'BRAND', 'AUDITOR')")
    @Operation(summary = "List all retrievable historical versions of a passport (FR7)")
    public List<PassportService.PassportSummaryDto> listVersions(@PathVariable String passportCode) {
        return passportService.listVersions(passportCode);
    }

    @GetMapping("/api/v1/passports/{passportCode}/view")
    @PreAuthorize("hasAnyRole('ADMIN', 'FACTORY', 'BRAND', 'AUDITOR')")
    @Operation(summary = "Get audience-scoped passport JSON (BRAND sees own brand only; AUDITOR sees full internal details)")
    public ResponseEntity<PassportDocument> getAudienceView(
            @PathVariable String passportCode,
            @RequestParam(required = false) Integer version) {
        PassportAccessPort.PassportPayload payload = passportProxy.getAudienceScopedPassport(passportCode, version);
        return ResponseEntity.ok()
                .eTag("\"" + payload.etag() + "\"")
                .body(payload.document());
    }

    public record PublicCatalogItem(String passportCode, String styleCode, int version) {}

    @GetMapping("/api/v1/public/passports")
    @Operation(summary = "List publicly browsable Digital Product Passports (strictly non-confidential catalog summary)")
    public List<PublicCatalogItem> listPublicCatalog(@PageableDefault(size = 20) Pageable pageable) {
        return passportService.listPassports(null, pageable).getContent().stream()
                .map(p -> new PublicCatalogItem(p.passportCode(), p.styleCode(), p.version()))
                .toList();
    }

    @GetMapping("/api/v1/public/passports/{passportCode}")
    @Operation(summary = "Public cached Digital Product Passport JSON (zero confidential fields; DB-down resilient via Redis)")
    public ResponseEntity<PassportDocument> getPublicJson(
            @PathVariable String passportCode,
            @RequestParam(required = false) Integer version) {
        PassportAccessPort.PassportPayload payload = passportProxy.getPublicPassport(passportCode, version);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(5, TimeUnit.MINUTES).cachePublic())
                .eTag("\"" + payload.etag() + "\"")
                .header("X-ThreadTrace-Cache", payload.servedFromCache() ? "HIT" : "MISS")
                .body(payload.document());
    }
}
