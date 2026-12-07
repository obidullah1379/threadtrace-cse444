package edu.cse444.threadtrace.compliance.event;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Observer Pattern (C8 / FR5 / QA2): Published when a certificate expires so downstream passports
 * automatically drop unsupported claims and invalidate cached snapshots.
 */
public record CertificateExpiredEvent(
        UUID evidenceId,
        UUID lotId,
        UUID partyId,
        String certificateType,
        String claimType,
        LocalDate expiredOn
) {}
