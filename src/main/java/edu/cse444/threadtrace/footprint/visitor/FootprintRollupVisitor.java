package edu.cse444.threadtrace.footprint.visitor;

import edu.cse444.threadtrace.lineage.composite.LineageVisitor;
import edu.cse444.threadtrace.lineage.composite.RawMaterialLotNode;
import edu.cse444.threadtrace.lineage.composite.TransformedLotNode;
import edu.cse444.threadtrace.lineage.domain.LotEvent;
import edu.cse444.threadtrace.lineage.domain.LotUnit;
import edu.cse444.threadtrace.shared.config.ThreadTraceProperties;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Visitor Pattern (C8 / FR6): Traverses the Composite Lot lineage graph to roll up
 * Water (L), Energy (kWh), and CO2e (kg) from process records and config-driven emission factors (QA5).
 */
public class FootprintRollupVisitor implements LineageVisitor {

    private final Map<UUID, List<LotEvent>> eventsByLot;
    private final Map<String, ThreadTraceProperties.EmissionFactor> emissionFactors;
    private final Set<UUID> visitedLots = new HashSet<>();

    private BigDecimal totalWaterLiters = BigDecimal.ZERO;
    private BigDecimal totalEnergyKwh = BigDecimal.ZERO;
    private BigDecimal totalCo2eKg = BigDecimal.ZERO;
    private BigDecimal totalMassKg = BigDecimal.ZERO;
    private int lotsVisited = 0;

    public FootprintRollupVisitor(Map<UUID, List<LotEvent>> eventsByLot,
                                  Map<String, ThreadTraceProperties.EmissionFactor> emissionFactors) {
        this.eventsByLot = eventsByLot;
        this.emissionFactors = emissionFactors;
    }

    @Override
    public void visitRawMaterial(RawMaterialLotNode leaf) {
        accumulateForLot(leaf.getLotId(), leaf.getQuantity());
    }

    @Override
    public void visitTransformed(TransformedLotNode composite) {
        accumulateForLot(composite.getLotId(), composite.getQuantity());
    }

    private void accumulateForLot(UUID lotId, BigDecimal lotQty) {
        if (!visitedLots.add(lotId)) return;
        lotsVisited++;

        List<LotEvent> events = eventsByLot.getOrDefault(lotId, List.of());
        for (LotEvent ev : events) {
            if ("CORRECTION".equalsIgnoreCase(ev.getEventType())) continue;
            if (ev.getUnit() == LotUnit.KG) {
                totalMassKg = totalMassKg.add(ev.getQuantity());
            }
            var factor = emissionFactors.get(ev.getEventType().toUpperCase());
            if (factor != null) {
                totalWaterLiters = totalWaterLiters.add(ev.getQuantity().multiply(factor.waterLitersPerUnit()));
                totalEnergyKwh = totalEnergyKwh.add(ev.getQuantity().multiply(factor.energyKwhPerUnit()));
                totalCo2eKg = totalCo2eKg.add(ev.getQuantity().multiply(factor.co2eKgPerUnit()));
            }
        }
    }

    public BigDecimal getTotalWaterLiters() { return totalWaterLiters; }
    public BigDecimal getTotalEnergyKwh() { return totalEnergyKwh; }
    public BigDecimal getTotalCo2eKg() { return totalCo2eKg; }
    public BigDecimal getTotalMassKg() { return totalMassKg; }
    public int getLotsVisited() { return lotsVisited; }
}
