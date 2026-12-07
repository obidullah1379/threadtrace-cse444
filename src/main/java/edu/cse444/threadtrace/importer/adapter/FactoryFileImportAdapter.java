package edu.cse444.threadtrace.importer.adapter;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

/**
 * Adapter Pattern (C8 / FR9): Normalizes heterogeneous factory export formats (CSV, Excel .xlsx)
 * into a uniform stream of FactoryImportRow records for validation and ingestion.
 */
public interface FactoryFileImportAdapter {
    boolean supports(String filename);
    List<FactoryImportRow> parse(InputStream input) throws IOException;
}
