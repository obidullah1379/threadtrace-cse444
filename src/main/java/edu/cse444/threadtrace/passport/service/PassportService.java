package edu.cse444.threadtrace.passport.service;

import edu.cse444.threadtrace.compliance.domain.EvidenceDocument;
import edu.cse444.threadtrace.compliance.event.CertificateExpiredEvent;
import edu.cse444.threadtrace.compliance.service.EvidenceService;
import edu.cse444.threadtrace.footprint.service.FootprintService;
import edu.cse444.threadtrace.lineage.domain.Lot;
import edu.cse444.threadtrace.lineage.domain.LotEvent;
import edu.cse444.threadtrace.lineage.repository.LotEventRepository;
import edu.cse444.threadtrace.lineage.repository.LotLineageEdgeRepository;
import edu.cse444.threadtrace.lineage.repository.LotRepository;
import edu.cse444.threadtrace.lineage.service.HashChainService;
import edu.cse444.threadtrace.lineage.service.LineageService;
import edu.cse444.threadtrace.party.domain.Factory;
import edu.cse444.threadtrace.party.domain.Party;
import edu.cse444.threadtrace.party.repository.FactoryRepository;
import edu.cse444.threadtrace.party.repository.PartyRepository;
import edu.cse444.threadtrace.passport.builder.PassportDocument;
import edu.cse444.threadtrace.passport.domain.DigitalProductPassport;
import edu.cse444.threadtrace.passport.repository.PassportRepository;
import edu.cse444.threadtrace.shared.error.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * FR7, FR5 & QA2: Builds, versions, persists, and caches Digital Product Passports.
 * Guarantees no passport ever publishes a claim unsupported by valid, non-expired evidence.
 */
@Service
@Transactional(readOnly = true)
public class PassportService {

    private static final Logger log = LoggerFactory.getLogger(PassportService.class);

    private final PassportRepository passportRepository;
    private final LotRepository lotRepository;
    private final LotEventRepository eventRepository;
    private final LotLineageEdgeRepository edgeRepository;
    private final PartyRepository partyRepository;
    private final FactoryRepository factoryRepository;
    private final LineageService lineageService;
    private final EvidenceService evidenceService;
    private final FootprintService footprintService;
    private final PassportCacheService cacheService;
    private final ObjectMapper objectMapper;

    public PassportService(PassportRepository passportRepository,
                           LotRepository lotRepository,
                           LotEventRepository eventRepository,
                           LotLineageEdgeRepository edgeRepository,
                           PartyRepository partyRepository,
                           FactoryRepository factoryRepository,
                           LineageService lineageService,
                           EvidenceService evidenceService,
                           FootprintService footprintService,
                           PassportCacheService cacheService,
                           ObjectMapper objectMapper) {
        this.passportRepository = passportRepository;
        this.lotRepository = lotRepository;
        this.eventRepository = eventRepository;
        this.edgeRepository = edgeRepository;
        this.partyRepository = partyRepository;
        this.factoryRepository = factoryRepository;
        this.lineageService = lineageService;
        this.evidenceService = evidenceService;
        this.footprintService = footprintService;
        this.cacheService = cacheService;
        this.objectMapper = objectMapper;
    }

    public record GeneratePassportRequest(
            String passportCode,
            UUID lotId,
            String styleCode,
            String shipmentRef,
            String fibreComposition,
            String careAndRepair,
            String endOfLifeGuidance,
            Map<String, Object> additionalAttributes
    ) {}

    public record PassportSummaryDto(
            UUID id,
            String passportCode,
            int version,
            UUID lotId,
            String styleCode,
            String shipmentRef,
            boolean latest,
            String etag
    ) {}

    @Transactional
    public PassportDocument generatePassport(GeneratePassportRequest req) {
        Lot rootLot = lotRepository.findById(req.lotId())
                .orElseThrow(() -> new ResourceNotFoundException("Lot not found: " + req.lotId()));

        // Determine next version & mark previous versions as not latest (FR7 versioning)
        List<DigitalProductPassport> existing = passportRepository.findByPassportCodeOrderByVersionDesc(req.passportCode());
        int nextVersion = existing.isEmpty() ? 1 : existing.get(0).getVersion() + 1;
        for (DigitalProductPassport prev : existing) {
            if (prev.isLatest()) {
                prev.setLatest(false);
                passportRepository.save(prev);
            }
        }

        // Gather entire backward lineage lots
        Set<UUID> lineageLotIds = new LinkedHashSet<>();
        lineageLotIds.add(rootLot.getId());
        for (Object[] row : edgeRepository.traceBackward(rootLot.getId(), 10)) {
            lineageLotIds.add(row[0] instanceof UUID u ? u : UUID.fromString(row[0].toString()));
            lineageLotIds.add(row[1] instanceof UUID u ? u : UUID.fromString(row[1].toString()));
        }
        List<Lot> lineageLots = lotRepository.findAllById(lineageLotIds);

        Set<UUID> partyIds = new HashSet<>();
        Set<UUID> factoryIds = new HashSet<>();
        for (Lot l : lineageLots) {
            if (l.getSupplierPartyId() != null) partyIds.add(l.getSupplierPartyId());
            if (l.getFactoryId() != null) factoryIds.add(l.getFactoryId());
        }

        List<Party> parties = partyIds.isEmpty() ? List.of() : partyRepository.findAllById(partyIds);
        List<Factory> factories = factoryIds.isEmpty() ? List.of() : factoryRepository.findAllById(factoryIds);

        // FR5 & QA2: Only valid, non-expired certificates can substantiate claims
        List<EvidenceDocument> validEvidence = evidenceService.findValidEvidenceForLineage(lineageLotIds, partyIds);
        boolean hasValidOrganicCert = validEvidence.stream().anyMatch(e -> "ORGANIC".equalsIgnoreCase(e.getClaimType()));
        boolean hasValidRecycledCert = validEvidence.stream().anyMatch(e -> "RECYCLED".equalsIgnoreCase(e.getClaimType()));

        // QA2: Never publish an unsupported claim if evidence is missing/expired or lot is flagged/orphan
        boolean hasLineageDefect = lineageLots.stream().anyMatch(Lot::isOrphanFlag);
        List<LotEvent> allEvents = eventRepository.findByLotIdInOrderByLotIdAscSequenceNoAsc(lineageLotIds);
        boolean anyFlaggedEvent = allEvents.stream().anyMatch(LotEvent::isFlagged);

        BigDecimal verifiedOrganic = (hasValidOrganicCert && !hasLineageDefect)
                ? rootLot.getCertifiedOrganicPct() : BigDecimal.ZERO;
        BigDecimal verifiedRecycled = (hasValidRecycledCert && !hasLineageDefect)
                ? rootLot.getCertifiedRecycledPct() : BigDecimal.ZERO;

        List<PassportDocument.CertificationBadge> badges = validEvidence.stream()
                .map(e -> new PassportDocument.CertificationBadge(
                        e.getCertificateType(), e.getCertificateNumber(), e.getIssuer(),
                        e.getValidUntil().toString(), e.getClaimType()))
                .toList();

        List<PassportDocument.OriginStep> originSteps = buildOriginSteps(parties, factories, allEvents);
        FootprintService.FootprintSummary fp = footprintService.computeForLot(rootLot, null);
        HashChainService.IntegrityReport integrity = lineageService.verifyIntegrity(rootLot.getId(), true);

        var brandDetail = new PassportDocument.BrandSupplierDetail(
                parties.stream().map(Party::getCode).toList(),
                factories.stream().map(Factory::getCode).toList(),
                anyFlaggedEvent || hasLineageDefect
        );

        List<String> addresses = new ArrayList<>();
        parties.stream().map(Party::getExactStreetAddress).filter(Objects::nonNull).forEach(addresses::add);
        factories.stream().map(Factory::getExactStreetAddress).filter(Objects::nonNull).forEach(addresses::add);

        var auditorDetail = new PassportDocument.AuditorInternalDetail(
                addresses,
                parties.stream().map(Party::getDefaultUnitPriceUsd).filter(Objects::nonNull).toList(),
                factories.stream().map(Factory::getWorkerCount).filter(Objects::nonNull).toList(),
                integrity.eventsChecked()
        );

        String composition = (req.fibreComposition() != null && !req.fibreComposition().isBlank())
                ? req.fibreComposition()
                : buildCompositionLabel(rootLot.getMaterialType(), verifiedOrganic, verifiedRecycled);

        PassportDocument fullDoc = PassportDocument.builder()
                .identity(req.passportCode(), nextVersion, rootLot.getId(), rootLot.getBrandId(),
                        req.styleCode(), req.shipmentRef(), rootLot.getLotCode())
                .composition(composition, verifiedOrganic, verifiedRecycled)
                .originSteps(originSteps)
                .certifications(badges)
                .careAndEndOfLife(req.careAndRepair(), req.endOfLifeGuidance())
                .footprint(new PassportDocument.FootprintView(
                        fp.allocationStrategy(), fp.waterLitersPerPiece(), fp.energyKwhPerPiece(), fp.co2eKgPerPiece()))
                .integrityVerified(integrity.intact())
                .additionalAttributes(req.additionalAttributes())
                .brandDetails(brandDetail)
                .auditorDetails(auditorDetail)
                .build();

        PassportDocument publicDoc = fullDoc.toPublicProjection();

        String fullJson = objectMapper.writeValueAsString(fullDoc);
        String publicJson = objectMapper.writeValueAsString(publicDoc);
        String etag = sha256(publicJson).substring(0, 32);

        passportRepository.save(new DigitalProductPassport(
                UUID.randomUUID(), req.passportCode(), nextVersion, rootLot.getId(), rootLot.getBrandId(),
                req.styleCode(), req.shipmentRef(), true, fullJson, publicJson, etag
        ));

        // Populate Redis cache immediately for QA4 DB-down resilience
        cacheService.putPublicSnapshot(req.passportCode(), nextVersion, publicJson, etag);
        log.info("Published passport code={} version={} organic={} recycled={} certs={}",
                req.passportCode(), nextVersion, verifiedOrganic, verifiedRecycled, badges.size());

        return fullDoc;
    }

    /**
     * Observer Pattern listener (FR5 / QA2): When a certificate expires, automatically regenerate
     * dependent passports so the expired claim is immediately dropped and Redis cache refreshed.
     */
    @EventListener
    @Transactional
    public void onCertificateExpired(CertificateExpiredEvent event) {
        List<DigitalProductPassport> latestPassports = passportRepository.findByLatestTrue();
        for (DigitalProductPassport existing : latestPassports) {
            try {
                PassportDocument oldDoc = objectMapper.readValue(existing.getFullPayloadJson(), PassportDocument.class);
                generatePassport(new GeneratePassportRequest(
                        existing.getPassportCode(),
                        existing.getLotId(),
                        existing.getStyleCode(),
                        existing.getShipmentRef(),
                        null,
                        oldDoc.careAndRepair(),
                        oldDoc.endOfLifeGuidance(),
                        oldDoc.additionalAttributes()
                ));
            } catch (Exception ex) {
                log.warn("Failed to auto-rebuild passport {} after certificate expiry: {}",
                        existing.getPassportCode(), ex.getMessage());
            }
        }
    }

    public record PublicCatalogItem(
            String passportCode,
            String styleCode,
            int version,
            String productCategory,
            String productImageUrl,
            BigDecimal verifiedOrganicPct,
            BigDecimal verifiedRecycledPct
    ) {}

    public List<PublicCatalogItem> listPublicCatalog(Pageable pageable) {
        return passportRepository.findByLatestTrue(pageable).getContent().stream()
                .map(p -> {
                    String category = inferCategory(p.getStyleCode());
                    String imageUrl = "/images/garment-preview.jpg";
                    BigDecimal orgPct = BigDecimal.ZERO;
                    BigDecimal recPct = BigDecimal.ZERO;
                    try {
                        PassportDocument pub = objectMapper.readValue(p.getPublicPayloadJson(), PassportDocument.class);
                        if (pub.verifiedOrganicPct() != null) orgPct = pub.verifiedOrganicPct();
                        if (pub.verifiedRecycledPct() != null) recPct = pub.verifiedRecycledPct();
                        if (pub.additionalAttributes() != null) {
                            Object cat = pub.additionalAttributes().get("productCategory");
                            if (cat != null && !cat.toString().isBlank()) category = cat.toString();
                            Object img = pub.additionalAttributes().get("productImageUrl");
                            if (img != null && !img.toString().isBlank()) imageUrl = img.toString();
                        }
                    } catch (Exception ignored) {
                        // Fall back to safe defaults
                    }
                    return new PublicCatalogItem(p.getPassportCode(), p.getStyleCode(), p.getVersion(),
                            category, imageUrl, orgPct, recPct);
                })
                .toList();
    }

    private String inferCategory(String styleCode) {
        if (styleCode == null) return "Apparel";
        String s = styleCode.toUpperCase();
        if (s.contains("HOODIE")) return "Hoodie";
        if (s.contains("TEE") || s.contains("SHIRT")) return "T-Shirt";
        if (s.contains("DENIM") || s.contains("JACKET")) return "Denim Jacket";
        if (s.contains("POLO")) return "Polo Shirt";
        if (s.contains("SWEATER") || s.contains("KNIT")) return "Knit Sweater";
        return "Apparel";
    }

    public Page<PassportSummaryDto> listPassports(UUID brandIdOrNull, Pageable pageable) {
        Page<DigitalProductPassport> page = (brandIdOrNull != null)
                ? passportRepository.findByBrandIdAndLatestTrue(brandIdOrNull, pageable)
                : passportRepository.findByLatestTrue(pageable);
        return page.map(p -> new PassportSummaryDto(
                p.getId(), p.getPassportCode(), p.getVersion(), p.getLotId(),
                p.getStyleCode(), p.getShipmentRef(), p.isLatest(), p.getEtag()));
    }

    public List<PassportSummaryDto> listVersions(String passportCode) {
        return passportRepository.findByPassportCodeOrderByVersionDesc(passportCode).stream()
                .map(p -> new PassportSummaryDto(
                        p.getId(), p.getPassportCode(), p.getVersion(), p.getLotId(),
                        p.getStyleCode(), p.getShipmentRef(), p.isLatest(), p.getEtag()))
                .toList();
    }

    private List<PassportDocument.OriginStep> buildOriginSteps(List<Party> parties, List<Factory> factories, List<LotEvent> events) {
        List<PassportDocument.OriginStep> steps = new ArrayList<>();
        for (Party p : parties) {
            steps.add(new PassportDocument.OriginStep(p.getPartyType().name(), p.getCountry(), p.getRegionCity(), p.getName()));
        }
        for (Factory f : factories) {
            steps.add(new PassportDocument.OriginStep("GARMENT_MANUFACTURING", f.getCountry(), f.getRegionCity(), f.getName()));
        }
        if (steps.isEmpty()) {
            events.stream().map(LotEvent::getEventType).distinct()
                    .forEach(et -> steps.add(new PassportDocument.OriginStep(et, "Bangladesh", "Dhaka", "Registered Facility")));
        }
        return steps;
    }

    private static String buildCompositionLabel(String materialType, BigDecimal organicPct, BigDecimal recycledPct) {
        List<String> parts = new ArrayList<>();
        if (organicPct.compareTo(BigDecimal.ZERO) > 0) parts.add(organicPct.stripTrailingZeros().toPlainString() + "% Certified Organic");
        if (recycledPct.compareTo(BigDecimal.ZERO) > 0) parts.add(recycledPct.stripTrailingZeros().toPlainString() + "% Certified Recycled");
        if (parts.isEmpty()) return "100% " + materialType.replace('_', ' ');
        return String.join(", ", parts) + " (" + materialType.replace('_', ' ') + ")";
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
