package edu.cse444.threadtrace.passport.service;

import edu.cse444.threadtrace.shared.config.ThreadTraceProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;

/**
 * QA4: Redis Cache-Aside store for pre-rendered PUBLIC Digital Product Passports.
 * Guarantees public passport delivery (< 2s) even when PostgreSQL is completely unavailable.
 */
@Service
public class PassportCacheService {

    private static final Logger log = LoggerFactory.getLogger(PassportCacheService.class);
    private static final String KEY_PREFIX = "threadtrace:passport:public:";

    private final StringRedisTemplate redisTemplate;
    private final ThreadTraceProperties properties;

    public PassportCacheService(StringRedisTemplate redisTemplate, ThreadTraceProperties properties) {
        this.redisTemplate = redisTemplate;
        this.properties = properties;
    }

    public record CachedPublicPassport(String publicPayloadJson, String etag) {}

    public void putPublicSnapshot(String passportCode, Integer version, String publicPayloadJson, String etag) {
        try {
            Duration ttl = Duration.ofSeconds(properties.passport().cacheTtlSeconds());
            String value = etag + "\n" + publicPayloadJson;
            redisTemplate.opsForValue().set(key(passportCode, version), value, ttl);
            if (version != null) {
                redisTemplate.opsForValue().set(key(passportCode, null), value, ttl);
            }
        } catch (Exception ex) {
            log.warn("Redis cache write skipped for passport={}: {}", passportCode, ex.getMessage());
        }
    }

    public Optional<CachedPublicPassport> getPublicSnapshot(String passportCode, Integer version) {
        try {
            String raw = redisTemplate.opsForValue().get(key(passportCode, version));
            if (raw == null) return Optional.empty();
            int nl = raw.indexOf('\n');
            if (nl < 0) return Optional.empty();
            return Optional.of(new CachedPublicPassport(raw.substring(nl + 1), raw.substring(0, nl)));
        } catch (Exception ex) {
            log.warn("Redis cache read unavailable for passport={}: {}", passportCode, ex.getMessage());
            return Optional.empty();
        }
    }

    private static String key(String passportCode, Integer version) {
        return KEY_PREFIX + passportCode + (version != null ? ":v" + version : ":latest");
    }
}
