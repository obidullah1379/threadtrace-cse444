package edu.cse444.threadtrace.footprint.strategy;

import java.math.BigDecimal;

/**
 * Strategy Pattern (C8 / FR6): Configurable footprint allocation across splits & merges
 * (BY_MASS or BY_PIECE_COUNT).
 */
public interface AllocationStrategy {
    String name();
    BigDecimal allocatePerPiece(BigDecimal totalMetric, BigDecimal totalMassKg, int pieceCount);
}
