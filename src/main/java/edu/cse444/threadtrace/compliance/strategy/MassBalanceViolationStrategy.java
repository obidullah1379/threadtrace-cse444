package edu.cse444.threadtrace.compliance.strategy;

/**
 * Strategy Pattern (C8 / FR4): Configurable handling when a mass-balance or claim rule is violated.
 */
public interface MassBalanceViolationStrategy {
    record Outcome(boolean flagged, String reason) {}

    String mode();
    Outcome handleViolation(String reason);
}
