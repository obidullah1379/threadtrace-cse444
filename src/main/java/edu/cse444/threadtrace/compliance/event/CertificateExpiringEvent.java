package edu.cse444.threadtrace.compliance.event;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Observer Pattern (C8 / FR5): Published when a certificate enters the 30-day expiry warning window.
 */
public record CertificateExpiringEvent(
        UUID evidenceId,
        UUID lotId,
        UUID partyId,
        String certificateType,
        String certificateNumber,
        LocalDate validUntil
) {}
