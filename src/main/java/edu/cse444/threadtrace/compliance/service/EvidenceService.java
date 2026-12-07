package edu.cse444.threadtrace.compliance.service;

import edu.cse444.threadtrace.compliance.domain.ComplianceAlert;
import edu.cse444.threadtrace.compliance.domain.EvidenceDocument;
import edu.cse444.threadtrace.compliance.event.CertificateExpiredEvent;
import edu.cse444.threadtrace.compliance.event.CertificateExpiringEvent;
import edu.cse444.threadtrace.compliance.repository.ComplianceAlertRepository;
import edu.cse444.threadtrace.compliance.repository.EvidenceDocumentRepository;
import edu.cse444.threadtrace.compliance.storage.EvidenceStoragePort;
import edu.cse444.threadtrace.shared.config.ThreadTraceProperties;
import edu.cse444.threadtrace.shared.error.DomainRuleViolationException;
import edu.cse444.threadtrace.shared.error.ResourceNotFoundException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class EvidenceService {

    private final EvidenceDocumentRepository evidenceRepository;
    private final ComplianceAlertRepository alertRepository;
    private final EvidenceStoragePort storagePort;
    private final ThreadTraceProperties properties;
    private final ApplicationEventPublisher eventPublisher;

    public EvidenceService(EvidenceDocumentRepository evidenceRepository,
                           ComplianceAlertRepository alertRepository,
                           EvidenceStoragePort storagePort,
                           ThreadTraceProperties properties,
                           ApplicationEventPublisher eventPublisher) {
        this.evidenceRepository = evidenceRepository;
        this.alertRepository = alertRepository;
        this.storagePort = storagePort;
        this.properties = properties;
        this.eventPublisher = eventPublisher;
    }

    public record ExpiryScanSummary(int expiringSoonCount, int expiredCount) {}

    @Transactional
    public EvidenceDocument attachEvidence(UUID partyId, UUID lotId, String certificateType, String certificateNumber,
                                           String issuer, String scope, String claimType,
                                           LocalDate validFrom, LocalDate validUntil, MultipartFile file) {
        if (partyId == null && lotId == null) {
            throw new DomainRuleViolationException("Evidence must be attached to either a partyId or a lotId");
        }
        String normalizedType = certificateType.toUpperCase();
        boolean allowed = properties.compliance().certificateTypes().stream()
                .anyMatch(t -> t.equalsIgnoreCase(normalizedType));
        if (!allowed) {
            throw new DomainRuleViolationException("Unsupported certificate type '%s'. Allowed config types: %s"
                    .formatted(normalizedType, properties.compliance().certificateTypes()));
        }

        byte[] bytes;
        try {
            bytes = file != null ? file.getBytes() : ("Certificate " + certificateNumber).getBytes();
        } catch (IOException e) {
            throw new IllegalStateException("Could not read uploaded evidence file", e);
        }

        String checksum = sha256(bytes);
        UUID id = UUID.randomUUID();
        String filename = file != null && file.getOriginalFilename() != null ? file.getOriginalFilename() : certificateNumber + ".pdf";
        String contentType = file != null && file.getContentType() != null ? file.getContentType() : "application/pdf";
        String objectKey = "evidence/%s/%s-%s".formatted(normalizedType.toLowerCase(), id, filename.replaceAll("[^a-zA-Z0-9._-]", "_"));

        storagePort.store(objectKey, new ByteArrayInputStream(bytes), bytes.length, contentType);

        LocalDate today = LocalDate.now();
        int alertDays = properties.compliance().expiryAlertDays();
        EvidenceDocument.Status status;
        if (validUntil.isBefore(today)) {
            status = EvidenceDocument.Status.EXPIRED;
        } else if (!validUntil.isAfter(today.plusDays(alertDays))) {
            status = EvidenceDocument.Status.EXPIRING_SOON;
        } else {
            status = EvidenceDocument.Status.ACTIVE;
        }

        EvidenceDocument doc = new EvidenceDocument(
                id, partyId, lotId, normalizedType, certificateNumber, issuer, scope,
                claimType.toUpperCase(), validFrom, validUntil, objectKey, filename, contentType, bytes.length, checksum, status);
        EvidenceDocument saved = evidenceRepository.save(doc);

        if (status == EvidenceDocument.Status.EXPIRING_SOON) {
            eventPublisher.publishEvent(new CertificateExpiringEvent(
                    saved.getId(), saved.getLotId(), saved.getPartyId(), saved.getCertificateType(), saved.getCertificateNumber(), saved.getValidUntil()));
        } else if (status == EvidenceDocument.Status.EXPIRED) {
            eventPublisher.publishEvent(new CertificateExpiredEvent(
                    saved.getId(), saved.getLotId(), saved.getPartyId(), saved.getCertificateType(), saved.getClaimType(), saved.getValidUntil()));
        }
        return saved;
    }

    /**
     * FR5: Scheduled and on-demand scan for certificates expiring within 30 days or already expired.
     */
    @Scheduled(cron = "0 0 * * * *")
    @Transactional
    public ExpiryScanSummary scanExpiry() {
        LocalDate today = LocalDate.now();
        LocalDate warningCutoff = today.plusDays(properties.compliance().expiryAlertDays());

        List<EvidenceDocument> newlyExpired = evidenceRepository.findByStatusInAndValidUntilBefore(
                List.of(EvidenceDocument.Status.ACTIVE, EvidenceDocument.Status.EXPIRING_SOON), today);
        for (EvidenceDocument doc : newlyExpired) {
            doc.setStatus(EvidenceDocument.Status.EXPIRED);
            evidenceRepository.save(doc);
            eventPublisher.publishEvent(new CertificateExpiredEvent(
                    doc.getId(), doc.getLotId(), doc.getPartyId(), doc.getCertificateType(), doc.getClaimType(), doc.getValidUntil()));
        }

        List<EvidenceDocument> expiringSoon = evidenceRepository.findByStatusAndValidUntilBetween(
                EvidenceDocument.Status.ACTIVE, today, warningCutoff);
        for (EvidenceDocument doc : expiringSoon) {
            doc.setStatus(EvidenceDocument.Status.EXPIRING_SOON);
            evidenceRepository.save(doc);
            eventPublisher.publishEvent(new CertificateExpiringEvent(
                    doc.getId(), doc.getLotId(), doc.getPartyId(), doc.getCertificateType(), doc.getCertificateNumber(), doc.getValidUntil()));
        }

        return new ExpiryScanSummary(expiringSoon.size(), newlyExpired.size());
    }

    public List<EvidenceDocument> findValidEvidenceForLineage(Collection<UUID> lotIds, Collection<UUID> partyIds) {
        LocalDate today = LocalDate.now();
        Set<UUID> safeLots = lotIds.isEmpty() ? Set.of(new UUID(0, 0)) : Set.copyOf(lotIds);
        Set<UUID> safeParties = partyIds.isEmpty() ? Set.of(new UUID(0, 0)) : Set.copyOf(partyIds);
        return evidenceRepository.findByLotIdInOrPartyIdIn(safeLots, safeParties).stream()
                .filter(doc -> doc.isValidOn(today))
                .collect(Collectors.toList());
    }

    public Page<EvidenceDocument> listEvidence(UUID lotId, UUID partyId, Pageable pageable) {
        if (lotId != null) return evidenceRepository.findByLotId(lotId, pageable);
        if (partyId != null) return evidenceRepository.findByPartyId(partyId, pageable);
        return evidenceRepository.findAll(pageable);
    }

    public Page<ComplianceAlert> listAlerts(Pageable pageable) {
        return alertRepository.findAllByOrderByCreatedAtDesc(pageable);
    }

    public byte[] downloadEvidenceFile(UUID id) {
        EvidenceDocument doc = evidenceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Evidence not found: " + id));
        return storagePort.load(doc.getStorageKey());
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
