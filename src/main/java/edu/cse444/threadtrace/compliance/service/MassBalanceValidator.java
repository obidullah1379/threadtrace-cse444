package edu.cse444.threadtrace.compliance.service;

import edu.cse444.threadtrace.compliance.strategy.MassBalanceViolationStrategy;
import edu.cse444.threadtrace.shared.config.ThreadTraceProperties;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * FR4 & QA2: Enforces transformation mass-balance loss limits and certified organic/recycled claim caps.
 * Process loss thresholds are loaded purely from ThreadTraceProperties (QA5).
 */
@Service
public class MassBalanceValidator {

    private final ThreadTraceProperties properties;
    private final Map<String, MassBalanceViolationStrategy> strategies;

    public MassBalanceValidator(ThreadTraceProperties properties, List<MassBalanceViolationStrategy> strategyList) {
        this.properties = properties;
        this.strategies = strategyList.stream()
                .collect(Collectors.toMap(s -> s.mode().toUpperCase(), Function.identity()));
    }

    public record ValidationResult(BigDecimal lossPercent, boolean flagged, String flagReason) {}

    public ValidationResult validateTransformation(String processStep, BigDecimal inputQty, BigDecimal outputQty,
                                                   String modeOverride) {
        if (inputQty == null || inputQty.compareTo(BigDecimal.ZERO) <= 0) {
            return applyViolation("Orphan or zero-input transformation for step " + processStep, BigDecimal.ZERO, modeOverride);
        }
        if (outputQty.compareTo(inputQty) > 0) {
            return applyViolation(
                    "Output quantity (%s) exceeds input quantity (%s) at step %s".formatted(outputQty, inputQty, processStep),
                    BigDecimal.ZERO, modeOverride);
        }

        BigDecimal lossPct = inputQty.subtract(outputQty)
                .multiply(BigDecimal.valueOf(100))
                .divide(inputQty, 2, RoundingMode.HALF_UP);

        BigDecimal maxAllowed = properties.compliance().allowedLossPercent()
                .getOrDefault(processStep.toUpperCase(), BigDecimal.valueOf(100));

        if (lossPct.compareTo(maxAllowed) > 0) {
            return applyViolation(
                    "Process '%s' loss %.2f%% exceeds allowed limit %.2f%%".formatted(processStep, lossPct, maxAllowed),
                    lossPct, modeOverride);
        }
        return new ValidationResult(lossPct, false, null);
    }

    public ValidationResult validateClaimCap(String claimType, BigDecimal claimedPct, BigDecimal maxCertifiedInputPct,
                                             String modeOverride) {
        if (claimedPct == null || claimedPct.compareTo(BigDecimal.ZERO) <= 0) {
            return new ValidationResult(BigDecimal.ZERO, false, null);
        }
        BigDecimal cap = maxCertifiedInputPct != null ? maxCertifiedInputPct : BigDecimal.ZERO;
        if (claimedPct.compareTo(cap) > 0) {
            return applyViolation(
                    "Over-claimed %s content: claimed %.2f%% exceeds certified input %.2f%%".formatted(claimType, claimedPct, cap),
                    BigDecimal.ZERO, modeOverride);
        }
        return new ValidationResult(BigDecimal.ZERO, false, null);
    }

    private ValidationResult applyViolation(String reason, BigDecimal lossPct, String modeOverride) {
        String mode = (modeOverride != null && !modeOverride.isBlank())
                ? modeOverride.toUpperCase()
                : properties.compliance().massBalanceViolationMode().toUpperCase();
        MassBalanceViolationStrategy strategy = strategies.getOrDefault(mode, strategies.get("FLAG"));
        MassBalanceViolationStrategy.Outcome outcome = strategy.handleViolation(reason);
        return new ValidationResult(lossPct, outcome.flagged(), outcome.reason());
    }
}
