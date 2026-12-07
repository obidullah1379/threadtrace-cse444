package edu.cse444.threadtrace.lineage.dto;

import edu.cse444.threadtrace.lineage.domain.Lot;
import edu.cse444.threadtrace.lineage.domain.LotEvent;
import edu.cse444.threadtrace.lineage.domain.LotStatus;
import edu.cse444.threadtrace.lineage.domain.LotUnit;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class LineageDtos {

    private LineageDtos() {}

    public record CreateLotRequest(
            @NotBlank String lotCode,
            @NotNull UUID brandId,
            String styleCode,
            @NotBlank String materialType,
            @NotNull LotUnit unit,
            @NotNull @Positive BigDecimal quantity,
            @DecimalMin("0.0") @DecimalMax("100.0") BigDecimal certifiedOrganicPct,
            @DecimalMin("0.0") @DecimalMax("100.0") BigDecimal certifiedRecycledPct,
            UUID supplierPartyId,
            UUID factoryId,
            UUID productionLineId
    ) {}

    public record LotResponse(
            UUID id,
            String lotCode,
            UUID brandId,
            String styleCode,
            String materialType,
            LotUnit unit,
            BigDecimal quantity,
            BigDecimal certifiedOrganicPct,
            BigDecimal certifiedRecycledPct,
            LotStatus status,
            UUID supplierPartyId,
            UUID factoryId,
            boolean orphanFlag,
            Instant createdAt
    ) {
        public static LotResponse from(Lot lot) {
            return new LotResponse(
                    lot.getId(), lot.getLotCode(), lot.getBrandId(), lot.getStyleCode(),
                    lot.getMaterialType(), lot.getUnit(), lot.getQuantity(),
                    lot.getCertifiedOrganicPct(), lot.getCertifiedRecycledPct(),
                    lot.getStatus(), lot.getSupplierPartyId(), lot.getFactoryId(),
                    lot.isOrphanFlag(), lot.getCreatedAt()
            );
        }
    }

    public record RecordEventRequest(
            @NotBlank String eventType,
            @NotNull @Positive BigDecimal quantity,
            @NotNull LotUnit unit,
            BigDecimal inputQuantity,
            UUID facilityId,
            UUID productionLineId,
            String metadataJson,
            UUID correctionOfEventId,
            String violationModeOverride
    ) {}

    public record LotEventResponse(
            UUID id,
            UUID lotId,
            long sequenceNo,
            String eventType,
            BigDecimal quantity,
            LotUnit unit,
            BigDecimal inputQuantity,
            BigDecimal lossPercent,
            String recordedBy,
            Instant occurredAt,
            String previousHash,
            String eventHash,
            boolean flagged,
            String flagReason
    ) {
        public static LotEventResponse from(LotEvent e) {
            return new LotEventResponse(
                    e.getId(), e.getLotId(), e.getSequenceNo(), e.getEventType(),
                    e.getQuantity(), e.getUnit(), e.getInputQuantity(), e.getLossPercent(),
                    e.getRecordedBy(), e.getOccurredAt(), e.getPreviousHash(), e.getEventHash(),
                    e.isFlagged(), e.getFlagReason()
            );
        }
    }

    public record ParentAllocation(
            @NotNull UUID parentLotId,
            @NotNull @Positive BigDecimal quantityUsed
    ) {}

    public record OutputLotSpec(
            @NotBlank String lotCode,
            String styleCode,
            @NotBlank String materialType,
            @NotNull LotUnit unit,
            @NotNull @Positive BigDecimal quantity,
            @DecimalMin("0.0") @DecimalMax("100.0") BigDecimal claimedOrganicPct,
            @DecimalMin("0.0") @DecimalMax("100.0") BigDecimal claimedRecycledPct
    ) {}

    public record TransformLotsRequest(
            @NotBlank String processStep,
            @NotNull UUID brandId,
            UUID factoryId,
            UUID productionLineId,
            @Valid List<ParentAllocation> inputs,
            @NotEmpty @Valid List<OutputLotSpec> outputs,
            String violationModeOverride
    ) {}

    public record TransformLotsResponse(
            String processStep,
            BigDecimal totalInputQuantity,
            BigDecimal totalOutputQuantity,
            BigDecimal lossPercent,
            boolean flagged,
            String flagReason,
            List<LotResponse> createdLots
    ) {}

    public record TraceEdgeDto(
            UUID parentLotId,
            String parentLotCode,
            UUID childLotId,
            String childLotCode,
            BigDecimal allocatedQuantity,
            BigDecimal allocatedRatio,
            int depth
    ) {}

    public record TraceResponse(
            UUID rootLotId,
            String rootLotCode,
            String direction,
            int maxDepthReached,
            int totalLotsInPath,
            long elapsedMs,
            List<LotResponse> lots,
            List<TraceEdgeDto> edges
    ) {}
}
