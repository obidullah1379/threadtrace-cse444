package edu.cse444.threadtrace.footprint.strategy;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Component
public class MassBasedAllocationStrategy implements AllocationStrategy {

    private static final BigDecimal AVG_GARMENT_WEIGHT_KG = new BigDecimal("0.35");

    @Override
    public String name() {
        return "BY_MASS";
    }

    @Override
    public BigDecimal allocatePerPiece(BigDecimal totalMetric, BigDecimal totalMassKg, int pieceCount) {
        if (totalMassKg != null && totalMassKg.compareTo(BigDecimal.ZERO) > 0) {
            // Metric per kg multiplied by average garment mass (kg/piece)
            return totalMetric.divide(totalMassKg, 6, RoundingMode.HALF_UP)
                    .multiply(AVG_GARMENT_WEIGHT_KG)
                    .setScale(4, RoundingMode.HALF_UP);
        }
        int safePieces = Math.max(pieceCount, 1);
        return totalMetric.divide(BigDecimal.valueOf(safePieces), 4, RoundingMode.HALF_UP);
    }
}
