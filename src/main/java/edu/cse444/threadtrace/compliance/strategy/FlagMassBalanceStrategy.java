package edu.cse444.threadtrace.compliance.strategy;

import org.springframework.stereotype.Component;

@Component
public class FlagMassBalanceStrategy implements MassBalanceViolationStrategy {
    @Override
    public String mode() {
        return "FLAG";
    }

    @Override
    public Outcome handleViolation(String reason) {
        return new Outcome(true, reason);
    }
}
