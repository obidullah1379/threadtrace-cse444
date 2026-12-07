package edu.cse444.threadtrace;

import edu.cse444.threadtrace.compliance.service.EvidenceService;
import edu.cse444.threadtrace.lineage.domain.LotStatus;
import edu.cse444.threadtrace.lineage.domain.LotUnit;
import edu.cse444.threadtrace.lineage.dto.LineageDtos.CreateLotRequest;
import edu.cse444.threadtrace.lineage.dto.LineageDtos.OutputLotSpec;
import edu.cse444.threadtrace.lineage.dto.LineageDtos.ParentAllocation;
import edu.cse444.threadtrace.lineage.dto.LineageDtos.TransformLotsRequest;
import edu.cse444.threadtrace.lineage.service.LineageService;
import edu.cse444.threadtrace.party.domain.PartyType;
import edu.cse444.threadtrace.party.dto.PartyDtos.CreateFactoryRequest;
import edu.cse444.threadtrace.party.dto.PartyDtos.CreatePartyRequest;
import edu.cse444.threadtrace.party.service.PartyService;
import edu.cse444.threadtrace.passport.proxy.PassportAccessPort;
import edu.cse444.threadtrace.passport.service.PassportService;
import edu.cse444.threadtrace.shared.security.AudienceRole;
import edu.cse444.threadtrace.shared.security.AuthController;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * C5 / QA2 / QA3 / QA4 / QA5 End-to-End Integration Suite running against real PostgreSQL 17 + Redis 7 via Testcontainers.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class ThreadTraceQualityAttributesIT {

    @Autowired private PartyService partyService;
    @Autowired private LineageService lineageService;
    @Autowired private EvidenceService evidenceService;
    @Autowired private PassportService passportService;
    @Autowired private PassportAccessPort passportProxy;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void qa2_detectsAllFourPlantedDefectsAndPublishesZeroUnsupportedClaims() {
        authenticateAs("admin", "ROLE_ADMIN", null);

        // Defect 1: Cutting loss beyond 12% limit (100kg -> 70kg = 30% loss)
        var rawFabric = lineageService.createLot(new CreateLotRequest(
                "QA2-FAB-01", AuthController.BRAND_NORDIC_ID, "ST-QA2", "RECYCLED_COTTON",
                LotUnit.KG, new BigDecimal("100"), BigDecimal.ZERO, new BigDecimal("50"), null, null, null));

        var excessLossCut = lineageService.transformLots(new TransformLotsRequest(
                "CUT", AuthController.BRAND_NORDIC_ID, null, null,
                List.of(new ParentAllocation(rawFabric.id(), new BigDecimal("100"))),
                List.of(new OutputLotSpec("QA2-CUT-LOSS", "ST-QA2", "CUT_PANEL", LotUnit.KG,
                        new BigDecimal("70"), BigDecimal.ZERO, new BigDecimal("40"))),
                "FLAG"));
        assertThat(excessLossCut.flagged()).isTrue();
        assertThat(excessLossCut.flagReason()).contains("exceeds allowed limit");
        assertThat(excessLossCut.createdLots().get(0).status()).isEqualTo(LotStatus.FLAGGED);

        // Defect 2: Over-claimed recycled content (parent is 50% recycled, child claims 90%)
        var overClaimed = lineageService.transformLots(new TransformLotsRequest(
                "CUT", AuthController.BRAND_NORDIC_ID, null, null,
                List.of(new ParentAllocation(rawFabric.id(), new BigDecimal("100"))),
                List.of(new OutputLotSpec("QA2-OVERCLAIM", "ST-QA2", "CUT_PANEL", LotUnit.KG,
                        new BigDecimal("92"), BigDecimal.ZERO, new BigDecimal("90"))),
                "FLAG"));
        assertThat(overClaimed.flagged()).isTrue();
        assertThat(overClaimed.flagReason()).contains("Over-claimed RECYCLED");
        // Stored certified pct is capped at 50%, never 90%!
        assertThat(overClaimed.createdLots().get(0).certifiedRecycledPct()).isEqualByComparingTo("50");

        // Defect 3: Expired certificate attached -> passport must drop recycled claim to 0%
        evidenceService.attachEvidence(null, rawFabric.id(), "GRS", "GRS-EXPIRED-001", "OldCert",
                "Recycled Cotton", "RECYCLED", LocalDate.now().minusYears(2), LocalDate.now().minusDays(5), null);
        var passportExpired = passportService.generatePassport(new PassportService.GeneratePassportRequest(
                "DPP-QA2-EXPIRED", overClaimed.createdLots().get(0).id(), "ST-QA2", "SHP-QA2",
                null, null, null, null));
        assertThat(passportExpired.verifiedRecycledPct()).isEqualByComparingTo("0");
        assertThat(passportExpired.certifications()).isEmpty();

        // Defect 4: Orphan lot (no upstream parent lot) -> flagged & zero certified claims in passport
        var orphanRes = lineageService.transformLots(new TransformLotsRequest(
                "SEW", AuthController.BRAND_NORDIC_ID, null, null,
                List.of(),
                List.of(new OutputLotSpec("QA2-ORPHAN", "ST-QA2", "TSHIRT", LotUnit.PIECES,
                        new BigDecimal("100"), new BigDecimal("100"), BigDecimal.ZERO)),
                "FLAG"));
        assertThat(orphanRes.flagged()).isTrue();
        assertThat(orphanRes.createdLots().get(0).orphanFlag()).isTrue();
        assertThat(orphanRes.createdLots().get(0).certifiedOrganicPct()).isEqualByComparingTo("0");
    }

    @Test
    void qa3_and_qa4_confidentialityCrossBrandRefusalAndRedisCacheHit() {
        authenticateAs("admin", "ROLE_ADMIN", null);

        var supplier = partyService.createParty(new CreatePartyRequest(
                "QA3-SUP-01", "Confidential Mill", PartyType.FABRIC_MILL, "Bangladesh", "Gazipur",
                "CONFIDENTIAL_STREET_99", "secret@mill.bd", new BigDecimal("9.99")), AudienceRole.ADMIN);
        var factory = partyService.createFactory(new CreateFactoryRequest(
                supplier.id(), "QA3-FAC-01", "Confidential Factory", "Bangladesh", "Dhaka",
                "CONFIDENTIAL_FACTORY_ADDR_88", 2345), AudienceRole.ADMIN);

        var lot = lineageService.createLot(new CreateLotRequest(
                "QA3-LOT-NORDIC", AuthController.BRAND_NORDIC_ID, "ST-QA3", "ORGANIC_COTTON",
                LotUnit.PIECES, new BigDecimal("500"), new BigDecimal("100"), BigDecimal.ZERO,
                supplier.id(), factory.id(), null));

        passportService.generatePassport(new PassportService.GeneratePassportRequest(
                "DPP-QA3-001", lot.id(), "ST-QA3", "SHP-QA3", null, null, null,
                Map.of("customQa5Field", "ESPR-2027-COMPLIANT")));

        // QA3 Part 1 + QA4: Public view served from Redis cache with ZERO confidential fields
        SecurityContextHolder.clearContext();
        var publicPayload = passportProxy.getPublicPassport("DPP-QA3-001", null);
        assertThat(publicPayload.servedFromCache()).isTrue();
        String publicJson = objectMapper.writeValueAsString(publicPayload.document());
        assertThat(publicJson).doesNotContain("CONFIDENTIAL_STREET_99");
        assertThat(publicJson).doesNotContain("CONFIDENTIAL_FACTORY_ADDR_88");
        assertThat(publicJson).doesNotContain("9.99");
        assertThat(publicJson).doesNotContain("2345");
        // QA5: Custom passport attribute present without editing lineage/mass-balance code
        assertThat(publicPayload.document().additionalAttributes()).containsEntry("customQa5Field", "ESPR-2027-COMPLIANT");

        // QA3 Part 2: Cross-brand access (Brand Verde trying to view Brand Nordic's passport & lot) REFUSED
        authenticateAsBrand("brand_verde", AuthController.BRAND_VERDE_ID);
        assertThatThrownBy(() -> passportProxy.getAudienceScopedPassport("DPP-QA3-001", null))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> lineageService.getLot(lot.id()))
                .isInstanceOf(AccessDeniedException.class);

        // Same-brand access (Brand Nordic) ALLOWED
        authenticateAsBrand("brand_nordic", AuthController.BRAND_NORDIC_ID);
        var brandPayload = passportProxy.getAudienceScopedPassport("DPP-QA3-001", null);
        assertThat(brandPayload.document().audienceView()).isEqualTo("BRAND");
        assertThat(brandPayload.document().brandDetails()).isNotNull();
        assertThat(brandPayload.document().auditorDetails()).isNull();

        SecurityContextHolder.clearContext();
    }

    private void authenticateAs(String username, String role, UUID brandId) {
        var auth = new UsernamePasswordAuthenticationToken(username, "n/a", List.of(new SimpleGrantedAuthority(role)));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    private void authenticateAsBrand(String username, UUID brandId) {
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "HS256")
                .subject(username)
                .claim("roles", List.of("BRAND"))
                .claim("brandId", brandId.toString())
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();
        var auth = new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_BRAND")), username);
        SecurityContextHolder.getContext().setAuthentication(auth);
    }
}
