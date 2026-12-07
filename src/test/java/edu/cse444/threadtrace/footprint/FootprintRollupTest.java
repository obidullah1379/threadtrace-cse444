package edu.cse444.threadtrace.footprint;

import edu.cse444.threadtrace.footprint.strategy.MassBasedAllocationStrategy;
import edu.cse444.threadtrace.footprint.strategy.PieceCountAllocationStrategy;
import edu.cse444.threadtrace.footprint.visitor.FootprintRollupVisitor;
import edu.cse444.threadtrace.lineage.composite.RawMaterialLotNode;
import edu.cse444.threadtrace.lineage.composite.TransformedLotNode;
import edu.cse444.threadtrace.lineage.domain.LotEvent;
import edu.cse444.threadtrace.lineage.domain.LotUnit;
import edu.cse444.threadtrace.shared.config.ThreadTraceProperties;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class FootprintRollupTest {

    @Test
    void visitorRollsUpWaterEnergyCo2eAcrossCompositeLineage() {
        UUID fabricId = UUID.randomUUID();
        UUID garmentId = UUID.randomUUID();

        RawMaterialLotNode fabric = new RawMaterialLotNode(
                fabricId, "FAB-01", "ORGANIC_COTTON", new BigDecimal("100"), new BigDecimal("100"), BigDecimal.ZERO);
        TransformedLotNode garment = new TransformedLotNode(
                garmentId, "GRM-01", "TSHIRT", new BigDecimal("200"), new BigDecimal("100"), BigDecimal.ZERO);
        garment.addRelated(fabric);

        LotEvent dyeEv = new LotEvent(UUID.randomUUID(), fabricId, 1, "DYE", new BigDecimal("100"), LotUnit.KG,
                new BigDecimal("100"), BigDecimal.ZERO, null, null, "ops", Instant.now(), null, "0", "h1", null, false, null);
        LotEvent sewEv = new LotEvent(UUID.randomUUID(), garmentId, 1, "SEW", new BigDecimal("200"), LotUnit.PIECES,
                new BigDecimal("200"), BigDecimal.ZERO, null, null, "ops", Instant.now(), null, "0", "h2", null, false, null);

        var factors = Map.of(
                "DYE", new ThreadTraceProperties.EmissionFactor(new BigDecimal("30"), new BigDecimal("1.5"), new BigDecimal("0.7")),
                "SEW", new ThreadTraceProperties.EmissionFactor(new BigDecimal("0"), new BigDecimal("0.3"), new BigDecimal("0.2"))
        );

        FootprintRollupVisitor visitor = new FootprintRollupVisitor(
                Map.of(fabricId, List.of(dyeEv), garmentId, List.of(sewEv)), factors);
        garment.accept(visitor);

        assertThat(visitor.getLotsVisited()).isEqualTo(2);
        assertThat(visitor.getTotalWaterLiters()).isEqualByComparingTo("3000");
        assertThat(visitor.getTotalEnergyKwh()).isEqualByComparingTo("210.0");
        assertThat(visitor.getTotalCo2eKg()).isEqualByComparingTo("110.0");

        var byPiece = new PieceCountAllocationStrategy();
        assertThat(byPiece.allocatePerPiece(visitor.getTotalWaterLiters(), visitor.getTotalMassKg(), 200))
                .isEqualByComparingTo("15.0000");

        var byMass = new MassBasedAllocationStrategy();
        assertThat(byMass.allocatePerPiece(visitor.getTotalWaterLiters(), visitor.getTotalMassKg(), 200))
                .isEqualByComparingTo("10.5000");
    }
}
