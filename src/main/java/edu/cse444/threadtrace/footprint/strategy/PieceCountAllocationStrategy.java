package edu.cse444.threadtrace.footprint.strategy;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Component
public class PieceCountAllocationStrategy implements AllocationStrategy {

    @Override
    public String name() {
        return "BY_PIECE_COUNT";
    }

    @Override
    public BigDecimal allocatePerPiece(BigDecimal totalMetric, BigDecimal totalMassKg, int pieceCount) {
        int safePieces = Math.max(pieceCount, 1);
        return totalMetric.divide(BigDecimal.valueOf(safePieces), 4, RoundingMode.HALF_UP);
    }
}
