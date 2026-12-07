package edu.cse444.threadtrace.footprint.service;

import edu.cse444.threadtrace.footprint.strategy.AllocationStrategy;
import edu.cse444.threadtrace.footprint.visitor.FootprintRollupVisitor;
import edu.cse444.threadtrace.lineage.composite.LotComponent;
import edu.cse444.threadtrace.lineage.domain.Lot;
import edu.cse444.threadtrace.lineage.domain.LotEvent;
import edu.cse444.threadtrace.lineage.domain.LotUnit;
import edu.cse444.threadtrace.lineage.repository.LotEventRepository;
import edu.cse444.threadtrace.lineage.service.LineageService;
import edu.cse444.threadtrace.shared.config.ThreadTraceProperties;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class FootprintService {

    private final LineageService lineageService;
    private final LotEventRepository eventRepository;
    private final ThreadTraceProperties properties;
    private final Map<String, AllocationStrategy> strategies;

    public FootprintService(LineageService lineageService,
                            LotEventRepository eventRepository,
                            ThreadTraceProperties properties,
                            List<AllocationStrategy> strategyList) {
        this.lineageService = lineageService;
        this.eventRepository = eventRepository;
        this.properties = properties;
        this.strategies = strategyList.stream()
                .collect(Collectors.toMap(s -> s.name().toUpperCase(), Function.identity()));
    }

    public record FootprintSummary(
            UUID lotId,
            String lotCode,
            String allocationStrategy,
            int lotsInLineage,
            int estimatedPieces,
            BigDecimal totalWaterLiters,
            BigDecimal totalEnergyKwh,
            BigDecimal totalCo2eKg,
            BigDecimal waterLitersPerPiece,
            BigDecimal energyKwhPerPiece,
            BigDecimal co2eKgPerPiece
    ) {}

    public FootprintSummary calculateFootprint(UUID lotId, String strategyOverride) {
        Lot root = lineageService.findAndAuthorizeLot(lotId);
        return computeForLot(root, strategyOverride);
    }

    public FootprintSummary computeForLot(Lot root, String strategyOverride) {
        LotComponent composite = lineageService.buildBackwardComposite(root.getId());
        Set<UUID> allLotIds = new HashSet<>();
        collectIds(composite, allLotIds);

        Map<UUID, List<LotEvent>> eventsByLot = eventRepository
                .findByLotIdInOrderByLotIdAscSequenceNoAsc(allLotIds)
                .stream()
                .collect(Collectors.groupingBy(LotEvent::getLotId));

        FootprintRollupVisitor visitor = new FootprintRollupVisitor(
                eventsByLot, properties.footprint().emissionFactors());
        composite.accept(visitor);

        String strategyKey = (strategyOverride != null && !strategyOverride.isBlank())
                ? strategyOverride.toUpperCase()
                : properties.footprint().allocationStrategy().toUpperCase();
        AllocationStrategy strategy = strategies.getOrDefault(strategyKey, strategies.get("BY_MASS"));

        int pieces = estimatePieces(root);
        return new FootprintSummary(
                root.getId(),
                root.getLotCode(),
                strategy.name(),
                visitor.getLotsVisited(),
                pieces,
                visitor.getTotalWaterLiters().setScale(2, RoundingMode.HALF_UP),
                visitor.getTotalEnergyKwh().setScale(2, RoundingMode.HALF_UP),
                visitor.getTotalCo2eKg().setScale(2, RoundingMode.HALF_UP),
                strategy.allocatePerPiece(visitor.getTotalWaterLiters(), visitor.getTotalMassKg(), pieces),
                strategy.allocatePerPiece(visitor.getTotalEnergyKwh(), visitor.getTotalMassKg(), pieces),
                strategy.allocatePerPiece(visitor.getTotalCo2eKg(), visitor.getTotalMassKg(), pieces)
        );
    }

    private void collectIds(LotComponent node, Set<UUID> ids) {
        if (!ids.add(node.getLotId())) return;
        for (LotComponent child : node.getRelatedLots()) {
            collectIds(child, ids);
        }
    }

    private int estimatePieces(Lot lot) {
        if (lot.getUnit() == LotUnit.PIECES) return Math.max(lot.getQuantity().intValue(), 1);
        if (lot.getUnit() == LotUnit.CARTONS) return Math.max(lot.getQuantity().intValue() * 50, 1);
        return Math.max(lot.getQuantity().divide(new BigDecimal("0.35"), 0, RoundingMode.HALF_UP).intValue(), 1);
    }
}
