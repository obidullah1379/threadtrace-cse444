package edu.cse444.threadtrace.lineage.composite;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

public final class TransformedLotNode implements LotComponent {

    private final UUID lotId;
    private final String lotCode;
    private final String materialType;
    private final BigDecimal quantity;
    private final BigDecimal certifiedOrganicPct;
    private final BigDecimal certifiedRecycledPct;
    private final List<LotComponent> relatedLots = new ArrayList<>();

    public TransformedLotNode(UUID lotId, String lotCode, String materialType, BigDecimal quantity,
                              BigDecimal certifiedOrganicPct, BigDecimal certifiedRecycledPct) {
        this.lotId = lotId;
        this.lotCode = lotCode;
        this.materialType = materialType;
        this.quantity = quantity;
        this.certifiedOrganicPct = certifiedOrganicPct;
        this.certifiedRecycledPct = certifiedRecycledPct;
    }

    public void addRelated(LotComponent child) {
        relatedLots.add(child);
    }

    @Override public UUID getLotId() { return lotId; }
    @Override public String getLotCode() { return lotCode; }
    @Override public String getMaterialType() { return materialType; }
    @Override public BigDecimal getQuantity() { return quantity; }
    @Override public BigDecimal getCertifiedOrganicPct() { return certifiedOrganicPct; }
    @Override public BigDecimal getCertifiedRecycledPct() { return certifiedRecycledPct; }
    @Override public List<LotComponent> getRelatedLots() { return Collections.unmodifiableList(relatedLots); }

    @Override
    public void accept(LineageVisitor visitor) {
        visitor.visitTransformed(this);
        for (LotComponent related : relatedLots) {
            related.accept(visitor);
        }
    }
}
