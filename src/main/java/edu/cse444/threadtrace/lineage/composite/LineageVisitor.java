package edu.cse444.threadtrace.lineage.composite;

/**
 * Visitor Pattern interface (C8 / FR4 / FR6) operating over the Composite Lot lineage structure.
 */
public interface LineageVisitor {
    void visitRawMaterial(RawMaterialLotNode leaf);
    void visitTransformed(TransformedLotNode composite);
}
