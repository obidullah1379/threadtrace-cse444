package edu.cse444.threadtrace.compliance.event;

import edu.cse444.threadtrace.compliance.domain.ComplianceAlert;
import edu.cse444.threadtrace.compliance.repository.ComplianceAlertRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Observer listener persisting compliance alerts for expiring & expired certificates (FR5).
 */
@Component
public class ExpiryAlertListener {

    private static final Logger log = LoggerFactory.getLogger(ExpiryAlertListener.class);
    private final ComplianceAlertRepository alertRepository;

    public ExpiryAlertListener(ComplianceAlertRepository alertRepository) {
        this.alertRepository = alertRepository;
    }

    @EventListener
    public void onCertificateExpiring(CertificateExpiringEvent event) {
        String msg = "Certificate %s (%s) expires on %s (within 30-day alert window)"
                .formatted(event.certificateNumber(), event.certificateType(), event.validUntil());
        alertRepository.save(new ComplianceAlert(
                UUID.randomUUID(), "CERTIFICATE_EXPIRING_SOON", event.evidenceId(), event.lotId(), msg, "WARNING"));
        log.warn("Compliance alert: {}", msg);
    }

    @EventListener
    public void onCertificateExpired(CertificateExpiredEvent event) {
        String msg = "Certificate %s expired on %s — claim '%s' dropped from dependent passports"
                .formatted(event.certificateType(), event.expiredOn(), event.claimType());
        alertRepository.save(new ComplianceAlert(
                UUID.randomUUID(), "CERTIFICATE_EXPIRED", event.evidenceId(), event.lotId(), msg, "CRITICAL"));
        log.error("Compliance alert: {}", msg);
    }
}
