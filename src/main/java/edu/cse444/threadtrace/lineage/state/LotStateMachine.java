package edu.cse444.threadtrace.lineage.state;

import edu.cse444.threadtrace.lineage.domain.LotStatus;
import edu.cse444.threadtrace.shared.error.DomainRuleViolationException;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.Map;

/**
 * State Pattern registry governing Lot lifecycle transitions (FR2, FR4).
 * Supports QA5 config-only custom process steps by treating any non-terminal step as IN_PROCESS.
 */
@Component
public class LotStateMachine {

    private final Map<LotStatus, LotState> states = new EnumMap<>(LotStatus.class);

    public LotStateMachine() {
        states.put(LotStatus.CREATED, new CreatedState());
        states.put(LotStatus.IN_PROCESS, new InProcessState());
        states.put(LotStatus.PACKED, new PackedState());
        states.put(LotStatus.SHIPPED, new ShippedState());
        states.put(LotStatus.FLAGGED, new FlaggedState());
        states.put(LotStatus.QUARANTINED, new QuarantinedState());
    }

    public LotStatus nextStatus(LotStatus current, String eventType, boolean flagged) {
        LotState state = states.get(current);
        if (state == null) {
            throw new DomainRuleViolationException("Unknown lot status: " + current);
        }
        return state.transitionOn(eventType.toUpperCase(), flagged);
    }

    private static final class CreatedState implements LotState {
        @Override public LotStatus status() { return LotStatus.CREATED; }
        @Override
        public LotStatus transitionOn(String eventType, boolean flagged) {
            if (flagged) return LotStatus.FLAGGED;
            return switch (eventType) {
                case "CORRECTION" -> LotStatus.CREATED;
                case "PACK" -> LotStatus.PACKED;
                case "SHIP" -> LotStatus.SHIPPED;
                default -> LotStatus.IN_PROCESS;
            };
        }
    }

    private static final class InProcessState implements LotState {
        @Override public LotStatus status() { return LotStatus.IN_PROCESS; }
        @Override
        public LotStatus transitionOn(String eventType, boolean flagged) {
            if (flagged) return LotStatus.FLAGGED;
            return switch (eventType) {
                case "PACK" -> LotStatus.PACKED;
                case "SHIP" -> LotStatus.SHIPPED;
                default -> LotStatus.IN_PROCESS;
            };
        }
    }

    private static final class PackedState implements LotState {
        @Override public LotStatus status() { return LotStatus.PACKED; }
        @Override
        public LotStatus transitionOn(String eventType, boolean flagged) {
            if ("CORRECTION".equals(eventType)) return flagged ? LotStatus.FLAGGED : LotStatus.PACKED;
            if ("SHIP".equals(eventType)) return flagged ? LotStatus.FLAGGED : LotStatus.SHIPPED;
            throw new DomainRuleViolationException("Packed lot cannot accept event '%s'; only SHIP or CORRECTION allowed".formatted(eventType));
        }
    }

    private static final class ShippedState implements LotState {
        @Override public LotStatus status() { return LotStatus.SHIPPED; }
        @Override
        public LotStatus transitionOn(String eventType, boolean flagged) {
            if ("CORRECTION".equals(eventType)) return LotStatus.SHIPPED;
            throw new DomainRuleViolationException("Shipped lot is immutable; only CORRECTION events are permitted");
        }
    }

    private static final class FlaggedState implements LotState {
        @Override public LotStatus status() { return LotStatus.FLAGGED; }
        @Override
        public LotStatus transitionOn(String eventType, boolean flagged) {
            if ("CORRECTION".equals(eventType)) return flagged ? LotStatus.FLAGGED : LotStatus.IN_PROCESS;
            if ("SHIP".equals(eventType)) {
                throw new DomainRuleViolationException("Flagged lot cannot be shipped until resolved via CORRECTION event");
            }
            return LotStatus.FLAGGED;
        }
    }

    private static final class QuarantinedState implements LotState {
        @Override public LotStatus status() { return LotStatus.QUARANTINED; }
        @Override
        public LotStatus transitionOn(String eventType, boolean flagged) {
            if ("CORRECTION".equals(eventType)) return LotStatus.QUARANTINED;
            throw new DomainRuleViolationException("Quarantined lot cannot undergo process event: " + eventType);
        }
    }
}
