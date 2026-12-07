package edu.cse444.threadtrace.importer.adapter;

public record FactoryImportRow(
        int rowNumber,
        String lotCode,
        String parentLotCode,
        String brandId,
        String styleCode,
        String materialType,
        String processStep,
        String quantity,
        String unit,
        String organicPct,
        String recycledPct
) {}
