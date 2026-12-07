package edu.cse444.threadtrace.lineage;

import edu.cse444.threadtrace.lineage.domain.LotEvent;
import edu.cse444.threadtrace.lineage.domain.LotStatus;
import edu.cse444.threadtrace.lineage.domain.LotUnit;
import edu.cse444.threadtrace.lineage.service.HashChainService;
import edu.cse444.threadtrace.lineage.state.LotStateMachine;
import edu.cse444.threadtrace.shared.error.DomainRuleViolationException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class HashChainAndStateTest {

    private final HashChainService hashChainService = new HashChainService();
    private final LotStateMachine stateMachine = new LotStateMachine();

    @Test
    void hashChain_verifiesIntactChainAndDetectsTampering() {
        UUID lotId = UUID.randomUUID();
        Instant t1 = Instant.parse("2026-12-01T10:00:00Z");
        Instant t2 = Instant.parse("2026-12-01T12:00:00Z");

        String h1 = hashChainService.computeEventHash(
                HashChainService.GENESIS_HASH, lotId, 1, "RECEIVE", new BigDecimal("500"), LotUnit.KG, t1, null);
        LotEvent e1 = new LotEvent(UUID.randomUUID(), lotId, 1, "RECEIVE", new BigDecimal("500"), LotUnit.KG,
                new BigDecimal("500"), BigDecimal.ZERO, null, null, "factory", t1, null,
                HashChainService.GENESIS_HASH, h1, null, false, null);

        String h2 = hashChainService.computeEventHash(
                h1, lotId, 2, "CUT", new BigDecimal("450"), LotUnit.KG, t2, null);
        LotEvent e2 = new LotEvent(UUID.randomUUID(), lotId, 2, "CUT", new BigDecimal("450"), LotUnit.KG,
                new BigDecimal("500"), new BigDecimal("10.00"), null, null, "factory", t2, null,
                h1, h2, null, false, null);

        assertThat(hashChainService.verifyChain(List.of(e1, e2)).intact()).isTrue();

        // Simulate DB tampering: quantity altered from 450 -> 499 without updating hash
        LotEvent tampered = new LotEvent(e2.getId(), lotId, 2, "CUT", new BigDecimal("499"), LotUnit.KG,
                new BigDecimal("500"), new BigDecimal("0.20"), null, null, "factory", t2, null,
                h1, h2, null, false, null);

        var report = hashChainService.verifyChain(List.of(e1, tampered));
        assertThat(report.intact()).isFalse();
        assertThat(report.tamperedEvents()).hasSize(1);
    }

    @Test
    void stateMachine_enforcesLifecycleAndAllowsCorrections() {
        assertThat(stateMachine.nextStatus(LotStatus.CREATED, "CUT", false)).isEqualTo(LotStatus.IN_PROCESS);
        assertThat(stateMachine.nextStatus(LotStatus.IN_PROCESS, "PACK", false)).isEqualTo(LotStatus.PACKED);
        assertThat(stateMachine.nextStatus(LotStatus.PACKED, "SHIP", false)).isEqualTo(LotStatus.SHIPPED);
        assertThat(stateMachine.nextStatus(LotStatus.SHIPPED, "CORRECTION", false)).isEqualTo(LotStatus.SHIPPED);

        assertThatThrownBy(() -> stateMachine.nextStatus(LotStatus.SHIPPED, "CUT", false))
                .isInstanceOf(DomainRuleViolationException.class);
        assertThatThrownBy(() -> stateMachine.nextStatus(LotStatus.FLAGGED, "SHIP", false))
                .isInstanceOf(DomainRuleViolationException.class);
    }
}
