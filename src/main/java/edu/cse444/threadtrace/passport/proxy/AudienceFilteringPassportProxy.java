package edu.cse444.threadtrace.passport.proxy;

import edu.cse444.threadtrace.passport.builder.PassportDocument;
import edu.cse444.threadtrace.passport.domain.DigitalProductPassport;
import edu.cse444.threadtrace.passport.repository.PassportRepository;
import edu.cse444.threadtrace.passport.service.PassportCacheService;
import edu.cse444.threadtrace.shared.error.ResourceNotFoundException;
import edu.cse444.threadtrace.shared.security.AudienceRole;
import edu.cse444.threadtrace.shared.security.CurrentUserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.util.Optional;
import java.util.UUID;

/**
 * Proxy Pattern (C8 / FR8 / QA3 / QA4):
 * 1) Enforces audience-based field redaction (PUBLIC vs BRAND vs AUDITOR).
 * 2) Enforces strict per-brand isolation (cross-brand requests throw 403 AccessDeniedException).
 * 3) Serves PUBLIC passports from Redis cache first, surviving PostgreSQL downtime (QA4).
 */
@Service
public class AudienceFilteringPassportProxy implements PassportAccessPort {

    private static final Logger log = LoggerFactory.getLogger(AudienceFilteringPassportProxy.class);

    private final PassportRepository passportRepository;
    private final PassportCacheService cacheService;
    private final CurrentUserService currentUserService;
    private final ObjectMapper objectMapper;

    public AudienceFilteringPassportProxy(PassportRepository passportRepository,
                                          PassportCacheService cacheService,
                                          CurrentUserService currentUserService,
                                          ObjectMapper objectMapper) {
        this.passportRepository = passportRepository;
        this.cacheService = cacheService;
        this.currentUserService = currentUserService;
        this.objectMapper = objectMapper;
    }

    @Override
    public PassportPayload getPublicPassport(String passportCode, Integer version) {
        // QA4: Check Redis cache FIRST so public passport loads even if PostgreSQL is down!
        Optional<PassportCacheService.CachedPublicPassport> cached = cacheService.getPublicSnapshot(passportCode, version);
        if (cached.isPresent()) {
            PassportDocument doc = objectMapper.readValue(cached.get().publicPayloadJson(), PassportDocument.class);
            return new PassportPayload(doc.toPublicProjection(), cached.get().etag(), true);
        }

        // Cache miss -> query PostgreSQL and warm Redis
        DigitalProductPassport entity = findEntity(passportCode, version);
        cacheService.putPublicSnapshot(passportCode, version, entity.getPublicPayloadJson(), entity.getEtag());
        PassportDocument doc = objectMapper.readValue(entity.getPublicPayloadJson(), PassportDocument.class);
        return new PassportPayload(doc.toPublicProjection(), entity.getEtag(), false);
    }

    @Override
    public PassportPayload getAudienceScopedPassport(String passportCode, Integer version) {
        AudienceRole role = currentUserService.resolveAudienceRole();
        if (role == AudienceRole.PUBLIC) {
            return getPublicPassport(passportCode, version);
        }

        DigitalProductPassport entity = findEntity(passportCode, version);
        PassportDocument fullDoc = objectMapper.readValue(entity.getFullPayloadJson(), PassportDocument.class);

        if (role == AudienceRole.BRAND) {
            UUID callerBrandId = currentUserService.currentBrandId()
                    .orElseThrow(() -> new AccessDeniedException("Brand JWT missing brandId claim"));
            if (!callerBrandId.equals(entity.getBrandId())) {
                log.warn("Blocked cross-brand passport access: callerBrand={} targetPassport={}", callerBrandId, passportCode);
                throw new AccessDeniedException("Cross-brand passport access is forbidden");
            }
            return new PassportPayload(fullDoc.toBrandProjection(), entity.getEtag(), false);
        }

        // AUDITOR, ADMIN, FACTORY see full unredacted passport
        return new PassportPayload(fullDoc, entity.getEtag(), false);
    }

    private DigitalProductPassport findEntity(String passportCode, Integer version) {
        return (version != null
                ? passportRepository.findByPassportCodeAndVersion(passportCode, version)
                : passportRepository.findByPassportCodeAndLatestTrue(passportCode))
                .orElseThrow(() -> new ResourceNotFoundException("Passport not found: " + passportCode));
    }
}
