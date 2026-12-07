package edu.cse444.threadtrace.lineage.composite;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Composite Pattern (C8 / FR3): Uniform tree/DAG abstraction for raw-material leaf lots
 * and transformed composite lots (splits and merges).
 */
public interface LotComponent {
    UUID getLotId();
    String getLotCode();
    String getMaterialType();
    BigDecimal getQuantity();
    BigDecimal getCertifiedOrganicPct();
    BigDecimal getCertifiedRecycledPct();
    List<LotComponent> getRelatedLots();
    void accept(LineageVisitor visitor);
}
