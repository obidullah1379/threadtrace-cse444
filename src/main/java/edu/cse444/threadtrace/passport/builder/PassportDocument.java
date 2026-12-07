package edu.cse444.threadtrace.passport.builder;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Immutable Digital Product Passport document supporting audience-specific projections (FR7, FR8, QA5).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PassportDocument(
        String passportCode,
        int version,
        UUID lotId,
        UUID brandId,
        String styleCode,
        String shipmentRef,
        String lotCode,
        String audienceView,
        String fibreComposition,
        BigDecimal verifiedOrganicPct,
        BigDecimal verifiedRecycledPct,
        List<OriginStep> originSteps,
        List<CertificationBadge> certifications,
        String careAndRepair,
        String endOfLifeGuidance,
        FootprintView footprint,
        boolean integrityVerified,
        Map<String, Object> additionalAttributes,
        BrandSupplierDetail brandDetails,
        AuditorInternalDetail auditorDetails,
        Instant generatedAt
) {
    public record OriginStep(String step, String country, String regionCity, String facilityName) {}
    public record CertificationBadge(String certificateType, String certificateNumber, String issuer, String validUntil, String claimType) {}
    public record FootprintView(String allocationStrategy, BigDecimal waterLitersPerPiece, BigDecimal energyKwhPerPiece, BigDecimal co2eKgPerPiece) {}
    public record BrandSupplierDetail(List<String> supplierCodes, List<String> factoryCodes, boolean flaggedEventsPresent) {}
    public record AuditorInternalDetail(List<String> exactStreetAddresses, List<BigDecimal> supplierUnitPricesUsd, List<Integer> workerCounts, int totalEventsChecked) {}

    /**
     * Produces a strictly sanitized PUBLIC copy guaranteed to contain zero confidential fields (FR8 / QA3).
     */
    public PassportDocument toPublicProjection() {
        return new PassportDocument(
                passportCode, version, lotId, null, styleCode, shipmentRef, lotCode, "PUBLIC",
                fibreComposition, verifiedOrganicPct, verifiedRecycledPct, originSteps, certifications,
                careAndRepair, endOfLifeGuidance, footprint, integrityVerified,
                additionalAttributes, null, null, generatedAt
        );
    }

    /**
     * Produces a BRAND-scoped projection (includes supplier codes, excludes auditor-only pricing/worker counts).
     */
    public PassportDocument toBrandProjection() {
        return new PassportDocument(
                passportCode, version, lotId, brandId, styleCode, shipmentRef, lotCode, "BRAND",
                fibreComposition, verifiedOrganicPct, verifiedRecycledPct, originSteps, certifications,
                careAndRepair, endOfLifeGuidance, footprint, integrityVerified,
                additionalAttributes, brandDetails, null, generatedAt
        );
    }

    public static Builder builder() {
        return new Builder();
    }

    /**
     * Builder Pattern (C8 / FR7 / QA5): Fluent construction of multi-section versioned passports.
     * New passport fields can be added via additionalAttributes without editing lineage or mass-balance code.
     */
    public static final class Builder {
        private String passportCode;
        private int version = 1;
        private UUID lotId;
        private UUID brandId;
        private String styleCode;
        private String shipmentRef;
        private String lotCode;
        private String audienceView = "AUDITOR";
        private String fibreComposition;
        private BigDecimal verifiedOrganicPct = BigDecimal.ZERO;
        private BigDecimal verifiedRecycledPct = BigDecimal.ZERO;
        private List<OriginStep> originSteps = List.of();
        private List<CertificationBadge> certifications = List.of();
        private String careAndRepair = "Wash cold at 30C. Line dry. Repair small tears to extend garment life.";
        private String endOfLifeGuidance = "Return to textile recycling collection point; 100% mechanically recyclable.";
        private FootprintView footprint;
        private boolean integrityVerified;
        private final Map<String, Object> additionalAttributes = new LinkedHashMap<>();
        private BrandSupplierDetail brandDetails;
        private AuditorInternalDetail auditorDetails;
        private Instant generatedAt = Instant.now();

        public Builder identity(String passportCode, int version, UUID lotId, UUID brandId,
                                String styleCode, String shipmentRef, String lotCode) {
            this.passportCode = passportCode;
            this.version = version;
            this.lotId = lotId;
            this.brandId = brandId;
            this.styleCode = styleCode;
            this.shipmentRef = shipmentRef;
            this.lotCode = lotCode;
            return this;
        }

        public Builder composition(String fibreComposition, BigDecimal verifiedOrganicPct, BigDecimal verifiedRecycledPct) {
            this.fibreComposition = fibreComposition;
            this.verifiedOrganicPct = verifiedOrganicPct != null ? verifiedOrganicPct : BigDecimal.ZERO;
            this.verifiedRecycledPct = verifiedRecycledPct != null ? verifiedRecycledPct : BigDecimal.ZERO;
            return this;
        }

        public Builder originSteps(List<OriginStep> steps) {
            this.originSteps = steps != null ? List.copyOf(steps) : List.of();
            return this;
        }

        public Builder certifications(List<CertificationBadge> certs) {
            this.certifications = certs != null ? List.copyOf(certs) : List.of();
            return this;
        }

        public Builder careAndEndOfLife(String careAndRepair, String endOfLifeGuidance) {
            if (careAndRepair != null && !careAndRepair.isBlank()) this.careAndRepair = careAndRepair;
            if (endOfLifeGuidance != null && !endOfLifeGuidance.isBlank()) this.endOfLifeGuidance = endOfLifeGuidance;
            return this;
        }

        public Builder footprint(FootprintView footprint) {
            this.footprint = footprint;
            return this;
        }

        public Builder integrityVerified(boolean intact) {
            this.integrityVerified = intact;
            return this;
        }

        public Builder additionalAttributes(Map<String, Object> attrs) {
            if (attrs != null) this.additionalAttributes.putAll(attrs);
            return this;
        }

        public Builder brandDetails(BrandSupplierDetail details) {
            this.brandDetails = details;
            return this;
        }

        public Builder auditorDetails(AuditorInternalDetail details) {
            this.auditorDetails = details;
            return this;
        }

        public PassportDocument build() {
            return new PassportDocument(
                    passportCode, version, lotId, brandId, styleCode, shipmentRef, lotCode, audienceView,
                    fibreComposition, verifiedOrganicPct, verifiedRecycledPct, originSteps, certifications,
                    careAndRepair, endOfLifeGuidance, footprint, integrityVerified,
                    additionalAttributes.isEmpty() ? null : Collections.unmodifiableMap(additionalAttributes),
                    brandDetails, auditorDetails, generatedAt
            );
        }
    }
}
