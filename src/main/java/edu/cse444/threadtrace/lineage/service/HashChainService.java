package edu.cse444.threadtrace.lineage.service;

import edu.cse444.threadtrace.lineage.domain.LotEvent;
import edu.cse444.threadtrace.lineage.domain.LotUnit;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

/**
 * FR10: SHA-256 per-lot hash-chain calculation and tamper verification.
 */
@Service
public class HashChainService {

    public static final String GENESIS_HASH = "0".repeat(64);

    public record TamperedEvent(UUID eventId, UUID lotId, long sequenceNo, String expectedHash, String storedHash, String reason) {}
    public record IntegrityReport(boolean intact, int eventsChecked, List<TamperedEvent> tamperedEvents) {}

    public String computeEventHash(String previousHash, UUID lotId, long sequenceNo, String eventType,
                                   BigDecimal quantity, LotUnit unit, Instant occurredAt, String metadataJson) {
        String canonical = String.join("|",
                previousHash != null ? previousHash : GENESIS_HASH,
                lotId.toString(),
                Long.toString(sequenceNo),
                eventType,
                quantity.stripTrailingZeros().toPlainString(),
                unit.name(),
                Long.toString(occurredAt.toEpochMilli()),
                metadataJson != null ? metadataJson : ""
        );
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }

    public IntegrityReport verifyChain(List<LotEvent> orderedEventsForSingleLot) {
        List<TamperedEvent> tampered = new ArrayList<>();
        String expectedPrevHash = GENESIS_HASH;
        long expectedSeq = 1;

        for (LotEvent ev : orderedEventsForSingleLot) {
            if (ev.getSequenceNo() != expectedSeq) {
                tampered.add(new TamperedEvent(
                        ev.getId(), ev.getLotId(), ev.getSequenceNo(),
                        expectedPrevHash, ev.getEventHash(),
                        "Sequence gap: expected " + expectedSeq + " but found " + ev.getSequenceNo()));
            }
            if (!expectedPrevHash.equals(ev.getPreviousHash())) {
                tampered.add(new TamperedEvent(
                        ev.getId(), ev.getLotId(), ev.getSequenceNo(),
                        expectedPrevHash, ev.getPreviousHash(),
                        "Broken previousHash link"));
            }
            String recomputed = computeEventHash(
                    ev.getPreviousHash(), ev.getLotId(), ev.getSequenceNo(), ev.getEventType(),
                    ev.getQuantity(), ev.getUnit(), ev.getOccurredAt(), ev.getMetadataJson());
            if (!recomputed.equals(ev.getEventHash())) {
                tampered.add(new TamperedEvent(
                        ev.getId(), ev.getLotId(), ev.getSequenceNo(),
                        recomputed, ev.getEventHash(),
                        "Payload hash mismatch (event tampered)"));
            }
            expectedPrevHash = ev.getEventHash();
            expectedSeq = ev.getSequenceNo() + 1;
        }
        return new IntegrityReport(tampered.isEmpty(), orderedEventsForSingleLot.size(), tampered);
    }
}
