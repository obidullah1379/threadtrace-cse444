package edu.cse444.threadtrace.party.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import edu.cse444.threadtrace.party.domain.Factory;
import edu.cse444.threadtrace.party.domain.Party;
import edu.cse444.threadtrace.party.domain.PartyType;
import edu.cse444.threadtrace.party.domain.ProductionLine;
import edu.cse444.threadtrace.shared.security.AudienceRole;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public final class PartyDtos {

    private PartyDtos() {}

    public record CreatePartyRequest(
            @NotBlank @Size(max = 64) String code,
            @NotBlank @Size(max = 200) String name,
            @NotNull PartyType partyType,
            @NotBlank @Size(max = 100) String country,
            @NotBlank @Size(max = 120) String regionCity,
            @Size(max = 300) String exactStreetAddress,
            @Email @Size(max = 200) String contactEmail,
            @DecimalMin("0.0") BigDecimal defaultUnitPriceUsd
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record PartyResponse(
            UUID id,
            String code,
            String name,
            PartyType partyType,
            String country,
            String regionCity,
            String exactStreetAddress,
            String contactEmail,
            BigDecimal defaultUnitPriceUsd,
            boolean active,
            Instant createdAt
    ) {
        public static PartyResponse from(Party party, AudienceRole role) {
            boolean includeConfidential = (role == AudienceRole.AUDITOR || role == AudienceRole.ADMIN || role == AudienceRole.FACTORY);
            return new PartyResponse(
                    party.getId(),
                    party.getCode(),
                    party.getName(),
                    party.getPartyType(),
                    party.getCountry(),
                    party.getRegionCity(),
                    includeConfidential ? party.getExactStreetAddress() : null,
                    includeConfidential ? party.getContactEmail() : null,
                    includeConfidential ? party.getDefaultUnitPriceUsd() : null,
                    party.isActive(),
                    party.getCreatedAt()
            );
        }
    }

    public record CreateFactoryRequest(
            @NotNull UUID partyId,
            @NotBlank @Size(max = 64) String code,
            @NotBlank @Size(max = 200) String name,
            @NotBlank @Size(max = 100) String country,
            @NotBlank @Size(max = 120) String regionCity,
            @Size(max = 300) String exactStreetAddress,
            @Min(1) Integer workerCount
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record FactoryResponse(
            UUID id,
            UUID partyId,
            String code,
            String name,
            String country,
            String regionCity,
            String exactStreetAddress,
            Integer workerCount,
            boolean active,
            Instant createdAt
    ) {
        public static FactoryResponse from(Factory factory, AudienceRole role) {
            boolean includeConfidential = (role == AudienceRole.AUDITOR || role == AudienceRole.ADMIN || role == AudienceRole.FACTORY);
            return new FactoryResponse(
                    factory.getId(),
                    factory.getParty().getId(),
                    factory.getCode(),
                    factory.getName(),
                    factory.getCountry(),
                    factory.getRegionCity(),
                    includeConfidential ? factory.getExactStreetAddress() : null,
                    includeConfidential ? factory.getWorkerCount() : null,
                    factory.isActive(),
                    factory.getCreatedAt()
            );
        }
    }

    public record CreateProductionLineRequest(
            @NotBlank @Size(max = 64) String code,
            @NotBlank @Size(max = 160) String name,
            @NotBlank @Size(max = 40) String processCapability,
            @Min(1) int dailyCapacityPieces
    ) {}

    public record ProductionLineResponse(
            UUID id,
            UUID factoryId,
            String code,
            String name,
            String processCapability,
            int dailyCapacityPieces,
            boolean active,
            Instant createdAt
    ) {
        public static ProductionLineResponse from(ProductionLine line) {
            return new ProductionLineResponse(
                    line.getId(),
                    line.getFactory().getId(),
                    line.getCode(),
                    line.getName(),
                    line.getProcessCapability(),
                    line.getDailyCapacityPieces(),
                    line.isActive(),
                    line.getCreatedAt()
            );
        }
    }
}
