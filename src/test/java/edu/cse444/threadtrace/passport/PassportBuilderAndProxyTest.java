package edu.cse444.threadtrace.passport;

import edu.cse444.threadtrace.passport.builder.PassportDocument;
import edu.cse444.threadtrace.passport.domain.DigitalProductPassport;
import edu.cse444.threadtrace.passport.proxy.AudienceFilteringPassportProxy;
import edu.cse444.threadtrace.passport.repository.PassportRepository;
import edu.cse444.threadtrace.passport.service.PassportCacheService;
import edu.cse444.threadtrace.shared.security.AudienceRole;
import edu.cse444.threadtrace.shared.security.CurrentUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PassportBuilderAndProxyTest {

    @Mock private PassportRepository passportRepository;
    @Mock private PassportCacheService cacheService;
    @Mock private CurrentUserService currentUserService;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private AudienceFilteringPassportProxy proxy;

    private static final UUID BRAND_A = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID BRAND_B = UUID.fromString("22222222-2222-2222-2222-222222222222");

    @BeforeEach
    void setUp() {
        proxy = new AudienceFilteringPassportProxy(passportRepository, cacheService, currentUserService, objectMapper);
    }

    @Test
    void publicProjectionStripsAllConfidentialFields() {
        PassportDocument full = samplePassport(BRAND_A);
        PassportDocument pub = full.toPublicProjection();

        String pubJson = objectMapper.writeValueAsString(pub);
        assertThat(pub.audienceView()).isEqualTo("PUBLIC");
        assertThat(pub.brandDetails()).isNull();
        assertThat(pub.auditorDetails()).isNull();
        assertThat(pubJson).doesNotContain("Secret Plot 99");
        assertThat(pubJson).doesNotContain("4.95");
        assertThat(pubJson).doesNotContain("1250");
        assertThat(pub.additionalAttributes()).containsEntry("repairScore", "9.2/10");
    }

    @Test
    void proxyServesPublicPassportFromRedisWhenDatabaseIsDown() {
        PassportDocument pub = samplePassport(BRAND_A).toPublicProjection();
        String pubJson = objectMapper.writeValueAsString(pub);
        when(cacheService.getPublicSnapshot("DPP-001", null))
                .thenReturn(Optional.of(new PassportCacheService.CachedPublicPassport(pubJson, "etag-123")));

        var payload = proxy.getPublicPassport("DPP-001", null);
        assertThat(payload.servedFromCache()).isTrue();
        assertThat(payload.etag()).isEqualTo("etag-123");
        assertThat(payload.document().passportCode()).isEqualTo("DPP-001");
        verifyNoInteractions(passportRepository);
    }

    @Test
    void proxyRefusesCrossBrandAccess() {
        PassportDocument full = samplePassport(BRAND_A);
        String fullJson = objectMapper.writeValueAsString(full);
        String pubJson = objectMapper.writeValueAsString(full.toPublicProjection());
        var entity = new DigitalProductPassport(
                UUID.randomUUID(), "DPP-001", 1, full.lotId(), BRAND_A, "ST-1", "SHP-1", true, fullJson, pubJson, "e1");

        when(currentUserService.resolveAudienceRole()).thenReturn(AudienceRole.BRAND);
        when(currentUserService.currentBrandId()).thenReturn(Optional.of(BRAND_B));
        when(passportRepository.findByPassportCodeAndLatestTrue("DPP-001")).thenReturn(Optional.of(entity));

        assertThatThrownBy(() -> proxy.getAudienceScopedPassport("DPP-001", null))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Cross-brand");
    }

    private PassportDocument samplePassport(UUID brandId) {
        return PassportDocument.builder()
                .identity("DPP-001", 1, UUID.randomUUID(), brandId, "ST-2026-HOODIE", "SHP-EU-99", "LOT-99")
                .composition("60% Certified Recycled, 40% Organic Cotton", new BigDecimal("40"), new BigDecimal("60"))
                .integrityVerified(true)
                .additionalAttributes(Map.of("repairScore", "9.2/10"))
                .brandDetails(new PassportDocument.BrandSupplierDetail(List.of("MILL-01"), List.of("FAC-01"), false))
                .auditorDetails(new PassportDocument.AuditorInternalDetail(
                        List.of("Secret Plot 99, Ashulia"), List.of(new BigDecimal("4.95")), List.of(1250), 12))
                .build();
    }
}
