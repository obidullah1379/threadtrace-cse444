package edu.cse444.threadtrace.compliance.storage;

import edu.cse444.threadtrace.shared.config.ThreadTraceProperties;
import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.InputStream;

@Component
@ConditionalOnProperty(name = "threadtrace.storage.mode", havingValue = "minio")
public class MinioStorageAdapter implements EvidenceStoragePort {

    private final MinioClient minioClient;
    private final String bucket;

    public MinioStorageAdapter(ThreadTraceProperties properties) {
        var cfg = properties.storage();
        this.bucket = cfg.minioBucket();
        this.minioClient = MinioClient.builder()
                .endpoint(cfg.minioEndpoint())
                .credentials(cfg.minioAccessKey(), cfg.minioSecretKey())
                .build();
    }

    @Override
    public String store(String objectKey, InputStream content, long sizeBytes, String contentType) {
        try {
            boolean exists = minioClient.bucketExists(BucketExistsArgs.builder().bucket(bucket).build());
            if (!exists) {
                minioClient.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
            }
            minioClient.putObject(PutObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectKey)
                    .stream(content, sizeBytes, -1)
                    .contentType(contentType)
                    .build());
            return objectKey;
        } catch (Exception e) {
            throw new IllegalStateException("Failed to store evidence in MinIO: " + objectKey, e);
        }
    }

    @Override
    public byte[] load(String objectKey) {
        try (InputStream in = minioClient.getObject(GetObjectArgs.builder().bucket(bucket).object(objectKey).build())) {
            return in.readAllBytes();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to load evidence from MinIO: " + objectKey, e);
        }
    }
}
