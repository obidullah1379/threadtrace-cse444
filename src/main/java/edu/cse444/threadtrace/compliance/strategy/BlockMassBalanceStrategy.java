package edu.cse444.threadtrace.compliance.strategy;

import edu.cse444.threadtrace.shared.error.DomainRuleViolationException;
import org.springframework.stereotype.Component;

@Component
public class BlockMassBalanceStrategy implements MassBalanceViolationStrategy {
    @Override
    public String mode() {
        return "BLOCK";
    }

    @Override
    public Outcome handleViolation(String reason) {
        throw new DomainRuleViolationException("Mass balance blocked: " + reason);
    }
}
