package edu.cse444.threadtrace.compliance;

import edu.cse444.threadtrace.compliance.service.MassBalanceValidator;
import edu.cse444.threadtrace.compliance.strategy.BlockMassBalanceStrategy;
import edu.cse444.threadtrace.compliance.strategy.FlagMassBalanceStrategy;
import edu.cse444.threadtrace.shared.config.ThreadTraceProperties;
import edu.cse444.threadtrace.shared.error.DomainRuleViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MassBalanceValidatorTest {

    private MassBalanceValidator validator;

    @BeforeEach
    void setUp() {
        var props = new ThreadTraceProperties(
                new ThreadTraceProperties.SecurityProperties("secret", "iss", 3600),
                new ThreadTraceProperties.StorageProperties("local", "./tmp", "http://minio", "u", "p", "b"),
                new ThreadTraceProperties.ComplianceProperties(
                        "FLAG", 30,
                        Map.of("CUT", new BigDecimal("12.0"), "SEW", new BigDecimal("3.0")),
                        List.of("GOTS", "GRS")),
                new ThreadTraceProperties.FootprintProperties("BY_MASS", Map.of()),
                new ThreadTraceProperties.PassportProperties("http://localhost:8080", 3600)
        );
        validator = new MassBalanceValidator(props, List.of(new BlockMassBalanceStrategy(), new FlagMassBalanceStrategy()));
    }

    @Test
    void cuttingWithin12PercentLimitPasses() {
        var res = validator.validateTransformation("CUT", new BigDecimal("100"), new BigDecimal("90"), null);
        assertThat(res.flagged()).isFalse();
        assertThat(res.lossPercent()).isEqualByComparingTo("10.00");
    }

    @Test
    void cuttingExceeding12PercentFlagsOrBlocksByStrategy() {
        var flagged = validator.validateTransformation("CUT", new BigDecimal("100"), new BigDecimal("80"), "FLAG");
        assertThat(flagged.flagged()).isTrue();
        assertThat(flagged.flagReason()).contains("exceeds allowed limit");

        assertThatThrownBy(() -> validator.validateTransformation("CUT", new BigDecimal("100"), new BigDecimal("80"), "BLOCK"))
                .isInstanceOf(DomainRuleViolationException.class);
    }

    @Test
    void overClaimedRecycledContentIsDetected() {
        var res = validator.validateClaimCap("RECYCLED", new BigDecimal("80"), new BigDecimal("50"), "FLAG");
        assertThat(res.flagged()).isTrue();
        assertThat(res.flagReason()).contains("Over-claimed RECYCLED");
    }
}
