package edu.cse444.threadtrace.lineage.state;

import edu.cse444.threadtrace.lineage.domain.LotStatus;

/**
 * State Pattern (C8 / FR2 / FR4): Encapsulates valid lifecycle transitions for a Lot.
 */
public interface LotState {
    LotStatus status();
    LotStatus transitionOn(String eventType, boolean flagged);
}
