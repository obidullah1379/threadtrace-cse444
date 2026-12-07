package edu.cse444.threadtrace.compliance.storage;

import java.io.InputStream;

/**
 * Hexagonal Storage Port (Adapter Pattern — C8 / FR5 / ADR-04).
 * Decouples evidence file persistence from Local Disk or MinIO object storage.
 */
public interface EvidenceStoragePort {
    String store(String objectKey, InputStream content, long sizeBytes, String contentType);
    byte[] load(String objectKey);
}
