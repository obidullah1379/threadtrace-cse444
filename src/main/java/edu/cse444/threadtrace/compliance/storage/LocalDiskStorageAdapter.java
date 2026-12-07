package edu.cse444.threadtrace.compliance.storage;

import edu.cse444.threadtrace.shared.config.ThreadTraceProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

@Component
@ConditionalOnProperty(name = "threadtrace.storage.mode", havingValue = "local", matchIfMissing = true)
public class LocalDiskStorageAdapter implements EvidenceStoragePort {

    private final Path baseDir;

    public LocalDiskStorageAdapter(ThreadTraceProperties properties) {
        this.baseDir = Path.of(properties.storage().localDirectory()).toAbsolutePath().normalize();
    }

    @Override
    public String store(String objectKey, InputStream content, long sizeBytes, String contentType) {
        try {
            Path target = baseDir.resolve(objectKey).normalize();
            Files.createDirectories(target.getParent());
            Files.copy(content, target, StandardCopyOption.REPLACE_EXISTING);
            return objectKey;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to store evidence file locally: " + objectKey, e);
        }
    }

    @Override
    public byte[] load(String objectKey) {
        try {
            Path target = baseDir.resolve(objectKey).normalize();
            return Files.readAllBytes(target);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read local evidence file: " + objectKey, e);
        }
    }
}
