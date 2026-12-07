package edu.cse444.threadtrace.lineage.service;

import edu.cse444.threadtrace.compliance.service.MassBalanceValidator;
import edu.cse444.threadtrace.lineage.composite.LotComponent;
import edu.cse444.threadtrace.lineage.composite.RawMaterialLotNode;
import edu.cse444.threadtrace.lineage.composite.TransformedLotNode;
import edu.cse444.threadtrace.lineage.domain.Lot;
import edu.cse444.threadtrace.lineage.domain.LotEvent;
import edu.cse444.threadtrace.lineage.domain.LotLineageEdge;
import edu.cse444.threadtrace.lineage.domain.LotStatus;
import edu.cse444.threadtrace.lineage.dto.LineageDtos.CreateLotRequest;
import edu.cse444.threadtrace.lineage.dto.LineageDtos.LotEventResponse;
import edu.cse444.threadtrace.lineage.dto.LineageDtos.LotResponse;
import edu.cse444.threadtrace.lineage.dto.LineageDtos.OutputLotSpec;
import edu.cse444.threadtrace.lineage.dto.LineageDtos.ParentAllocation;
import edu.cse444.threadtrace.lineage.dto.LineageDtos.RecordEventRequest;
import edu.cse444.threadtrace.lineage.dto.LineageDtos.TraceEdgeDto;
import edu.cse444.threadtrace.lineage.dto.LineageDtos.TraceResponse;
import edu.cse444.threadtrace.lineage.dto.LineageDtos.TransformLotsRequest;
import edu.cse444.threadtrace.lineage.dto.LineageDtos.TransformLotsResponse;
import edu.cse444.threadtrace.lineage.repository.LotEventRepository;
import edu.cse444.threadtrace.lineage.repository.LotLineageEdgeRepository;
import edu.cse444.threadtrace.lineage.repository.LotRepository;
import edu.cse444.threadtrace.lineage.state.LotStateMachine;
import edu.cse444.threadtrace.shared.error.DuplicateResourceException;
import edu.cse444.threadtrace.shared.error.ResourceNotFoundException;
import edu.cse444.threadtrace.shared.security.AudienceRole;
import edu.cse444.threadtrace.shared.security.CurrentUserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class LineageService {

    private static final Logger log = LoggerFactory.getLogger(LineageService.class);

    private final LotRepository lotRepository;
    private final LotEventRepository eventRepository;
    private final LotLineageEdgeRepository edgeRepository;
    private final LotStateMachine stateMachine;
    private final HashChainService hashChainService;
    private final MassBalanceValidator massBalanceValidator;
    private final CurrentUserService currentUserService;

    public LineageService(LotRepository lotRepository,
                          LotEventRepository eventRepository,
                          LotLineageEdgeRepository edgeRepository,
                          LotStateMachine stateMachine,
                          HashChainService hashChainService,
                          MassBalanceValidator massBalanceValidator,
                          CurrentUserService currentUserService) {
        this.lotRepository = lotRepository;
        this.eventRepository = eventRepository;
        this.edgeRepository = edgeRepository;
        this.stateMachine = stateMachine;
        this.hashChainService = hashChainService;
        this.massBalanceValidator = massBalanceValidator;
        this.currentUserService = currentUserService;
    }

    @Transactional
    public LotResponse createLot(CreateLotRequest req) {
        if (lotRepository.existsByLotCode(req.lotCode())) {
            throw new DuplicateResourceException("Lot with code '%s' already exists".formatted(req.lotCode()));
        }
        Lot lot = new Lot(
                UUID.randomUUID(), req.lotCode(), req.brandId(), req.styleCode(),
                req.materialType(), req.unit(), req.quantity(),
                req.certifiedOrganicPct(), req.certifiedRecycledPct(),
                req.supplierPartyId(), req.factoryId(), req.productionLineId()
        );
        Lot saved = lotRepository.save(lot);

        appendHashedEvent(saved, "RECEIVE", saved.getQuantity(), saved.getUnit(), saved.getQuantity(),
                BigDecimal.ZERO, saved.getFactoryId(), saved.getProductionLineId(),
                "{\"initial\":true}", null, false, null);

        log.info("Created source lot code={} brandId={} qty={} {}", saved.getLotCode(), saved.getBrandId(), saved.getQuantity(), saved.getUnit());
        return LotResponse.from(saved);
    }

    public Page<LotResponse> listLots(Pageable pageable) {
        AudienceRole role = currentUserService.resolveAudienceRole();
        if (role == AudienceRole.BRAND) {
            UUID brandId = currentUserService.currentBrandId()
                    .orElseThrow(() -> new AccessDeniedException("Brand token missing brandId claim"));
            return lotRepository.findByBrandId(brandId, pageable).map(LotResponse::from);
        }
        return lotRepository.findAll(pageable).map(LotResponse::from);
    }

    public LotResponse getLot(UUID lotId) {
        Lot lot = findAndAuthorizeLot(lotId);
        return LotResponse.from(lot);
    }

    @Transactional
    public LotEventResponse recordEvent(UUID lotId, RecordEventRequest req) {
        Lot lot = findAndAuthorizeLot(lotId);

        BigDecimal inputQty = req.inputQuantity() != null ? req.inputQuantity() : lot.getQuantity();
        MassBalanceValidator.ValidationResult mb = "CORRECTION".equalsIgnoreCase(req.eventType())
                ? new MassBalanceValidator.ValidationResult(BigDecimal.ZERO, false, null)
                : massBalanceValidator.validateTransformation(req.eventType(), inputQty, req.quantity(), req.violationModeOverride());

        LotStatus nextStatus = stateMachine.nextStatus(lot.getStatus(), req.eventType(), mb.flagged());
        lot.setStatus(nextStatus);
        lotRepository.save(lot);

        LotEvent savedEvent = appendHashedEvent(
                lot, req.eventType().toUpperCase(), req.quantity(), req.unit(), inputQty, mb.lossPercent(),
                req.facilityId(), req.productionLineId(), req.metadataJson(), req.correctionOfEventId(),
                mb.flagged(), mb.flagReason());

        return LotEventResponse.from(savedEvent);
    }

    public Page<LotEventResponse> listEvents(UUID lotId, Pageable pageable) {
        findAndAuthorizeLot(lotId);
        return eventRepository.findByLotIdOrderBySequenceNoAsc(lotId, pageable).map(LotEventResponse::from);
    }

    /**
     * FR2 & FR4: Split (1->N) or Merge (N->1 or N->M) lots with mass balance, certified claim cap,
     * orphan lot detection (QA2), and hash-chained events.
     */
    @Transactional
    public TransformLotsResponse transformLots(TransformLotsRequest req) {
        List<ParentAllocation> inputs = req.inputs() != null ? req.inputs() : List.of();
        BigDecimal totalInput = BigDecimal.ZERO;
        BigDecimal weightedOrganic = BigDecimal.ZERO;
        BigDecimal weightedRecycled = BigDecimal.ZERO;
        Map<UUID, Lot> parentMap = new LinkedHashMap<>();

        for (ParentAllocation alloc : inputs) {
            Lot parent = lotRepository.findById(alloc.parentLotId())
                    .orElseThrow(() -> new ResourceNotFoundException("Parent lot not found: " + alloc.parentLotId()));
            parentMap.put(parent.getId(), parent);
            totalInput = totalInput.add(alloc.quantityUsed());
            weightedOrganic = weightedOrganic.add(alloc.quantityUsed().multiply(parent.getCertifiedOrganicPct()));
            weightedRecycled = weightedRecycled.add(alloc.quantityUsed().multiply(parent.getCertifiedRecycledPct()));
        }

        BigDecimal totalOutput = req.outputs().stream()
                .map(OutputLotSpec::quantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        boolean isOrphan = inputs.isEmpty();
        BigDecimal maxCertifiedOrganic = totalInput.compareTo(BigDecimal.ZERO) > 0
                ? weightedOrganic.divide(totalInput, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;
        BigDecimal maxCertifiedRecycled = totalInput.compareTo(BigDecimal.ZERO) > 0
                ? weightedRecycled.divide(totalInput, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        MassBalanceValidator.ValidationResult mb = massBalanceValidator.validateTransformation(
                req.processStep(), totalInput, totalOutput, req.violationModeOverride());

        boolean anyFlagged = mb.flagged() || isOrphan;
        List<String> reasons = new ArrayList<>();
        if (mb.flagReason() != null) reasons.add(mb.flagReason());
        if (isOrphan) reasons.add("Orphan lot detected: no upstream parent lot provided");

        List<LotResponse> createdResponses = new ArrayList<>();

        for (OutputLotSpec out : req.outputs()) {
            if (lotRepository.existsByLotCode(out.lotCode())) {
                throw new DuplicateResourceException("Output lot code already exists: " + out.lotCode());
            }

            BigDecimal claimedOrg = out.claimedOrganicPct() != null ? out.claimedOrganicPct() : BigDecimal.ZERO;
            BigDecimal claimedRec = out.claimedRecycledPct() != null ? out.claimedRecycledPct() : BigDecimal.ZERO;

            MassBalanceValidator.ValidationResult orgCheck = massBalanceValidator.validateClaimCap(
                    "ORGANIC", claimedOrg, maxCertifiedOrganic, req.violationModeOverride());
            MassBalanceValidator.ValidationResult recCheck = massBalanceValidator.validateClaimCap(
                    "RECYCLED", claimedRec, maxCertifiedRecycled, req.violationModeOverride());

            boolean lotFlagged = anyFlagged || orgCheck.flagged() || recCheck.flagged();
            List<String> lotReasons = new ArrayList<>(reasons);
            if (orgCheck.flagReason() != null) lotReasons.add(orgCheck.flagReason());
            if (recCheck.flagReason() != null) lotReasons.add(recCheck.flagReason());

            // Never store more certified content than verified upstream input (FR4 / QA2)
            BigDecimal verifiedOrganic = claimedOrg.min(maxCertifiedOrganic);
            BigDecimal verifiedRecycled = claimedRec.min(maxCertifiedRecycled);

            Lot child = new Lot(
                    UUID.randomUUID(), out.lotCode(), req.brandId(), out.styleCode(),
                    out.materialType(), out.unit(), out.quantity(),
                    verifiedOrganic, verifiedRecycled, null, req.factoryId(), req.productionLineId()
            );
            child.setOrphanFlag(isOrphan);
            child.setStatus(stateMachine.nextStatus(LotStatus.CREATED, req.processStep(), lotFlagged));
            Lot savedChild = lotRepository.save(child);

            String combinedReason = lotReasons.isEmpty() ? null : String.join("; ", lotReasons);
            LotEvent childEvent = appendHashedEvent(
                    savedChild, req.processStep().toUpperCase(), savedChild.getQuantity(), savedChild.getUnit(),
                    totalInput, mb.lossPercent(), req.factoryId(), req.productionLineId(),
                    null, null, lotFlagged, combinedReason);

            for (ParentAllocation alloc : inputs) {
                BigDecimal ratio = totalInput.compareTo(BigDecimal.ZERO) > 0
                        ? alloc.quantityUsed().divide(totalInput, 6, RoundingMode.HALF_UP)
                        : BigDecimal.ONE;
                edgeRepository.save(new LotLineageEdge(
                        UUID.randomUUID(), alloc.parentLotId(), savedChild.getId(),
                        childEvent.getId(), alloc.quantityUsed(), ratio));
            }

            if (lotFlagged) {
                anyFlagged = true;
                if (combinedReason != null && !reasons.contains(combinedReason)) {
                    reasons.add(combinedReason);
                }
            }
            createdResponses.add(LotResponse.from(savedChild));
        }

        // Mark parent lots as IN_PROCESS if still CREATED
        for (Lot parent : parentMap.values()) {
            if (parent.getStatus() == LotStatus.CREATED) {
                parent.setStatus(LotStatus.IN_PROCESS);
                lotRepository.save(parent);
            }
        }

        return new TransformLotsResponse(
                req.processStep().toUpperCase(),
                totalInput,
                totalOutput,
                mb.lossPercent(),
                anyFlagged,
                reasons.isEmpty() ? null : String.join("; ", reasons),
                createdResponses
        );
    }

    /**
     * FR3 & QA1: Backward or Forward Traceability using PostgreSQL Recursive CTE.
     */
    public TraceResponse trace(UUID startLotId, boolean backward, int maxDepth) {
        long startNs = System.nanoTime();
        Lot root = findAndAuthorizeLot(startLotId);

        List<Object[]> rawRows = backward
                ? edgeRepository.traceBackward(startLotId, maxDepth)
                : edgeRepository.traceForward(startLotId, maxDepth);

        Set<UUID> lotIds = new HashSet<>();
        lotIds.add(root.getId());
        int maxReached = 0;

        for (Object[] row : rawRows) {
            UUID parentId = toUuid(row[0]);
            UUID childId = toUuid(row[1]);
            int depth = ((Number) row[4]).intValue();
            lotIds.add(parentId);
            lotIds.add(childId);
            if (depth > maxReached) maxReached = depth;
        }

        Map<UUID, Lot> lotMap = new HashMap<>();
        for (Lot l : lotRepository.findAllById(lotIds)) {
            lotMap.put(l.getId(), l);
        }

        List<TraceEdgeDto> edges = new ArrayList<>(rawRows.size());
        for (Object[] row : rawRows) {
            UUID parentId = toUuid(row[0]);
            UUID childId = toUuid(row[1]);
            BigDecimal qty = new BigDecimal(row[2].toString());
            BigDecimal ratio = new BigDecimal(row[3].toString());
            int depth = ((Number) row[4]).intValue();
            Lot p = lotMap.get(parentId);
            Lot c = lotMap.get(childId);
            edges.add(new TraceEdgeDto(
                    parentId, p != null ? p.getLotCode() : parentId.toString(),
                    childId, c != null ? c.getLotCode() : childId.toString(),
                    qty, ratio, depth));
        }

        long elapsedMs = (System.nanoTime() - startNs) / 1_000_000L;
        List<LotResponse> lots = lotMap.values().stream().map(LotResponse::from).toList();

        return new TraceResponse(
                root.getId(),
                root.getLotCode(),
                backward ? "BACKWARD" : "FORWARD",
                maxReached,
                lots.size(),
                elapsedMs,
                lots,
                edges
        );
    }

    /**
     * Builds the Composite Pattern tree (LotComponent) for Visitor-based roll-ups (FR4, FR6).
     */
    public LotComponent buildBackwardComposite(UUID rootLotId) {
        Lot root = lotRepository.findById(rootLotId)
                .orElseThrow(() -> new ResourceNotFoundException("Lot not found: " + rootLotId));
        return buildCompositeRecursive(root, new HashSet<>(), 0, 10);
    }

    private LotComponent buildCompositeRecursive(Lot current, Set<UUID> visited, int depth, int maxDepth) {
        List<LotLineageEdge> parentEdges = depth < maxDepth
                ? edgeRepository.findByChildLotId(current.getId())
                : List.of();
        if (parentEdges.isEmpty() || !visited.add(current.getId())) {
            return new RawMaterialLotNode(
                    current.getId(), current.getLotCode(), current.getMaterialType(),
                    current.getQuantity(), current.getCertifiedOrganicPct(), current.getCertifiedRecycledPct());
        }
        TransformedLotNode node = new TransformedLotNode(
                current.getId(), current.getLotCode(), current.getMaterialType(),
                current.getQuantity(), current.getCertifiedOrganicPct(), current.getCertifiedRecycledPct());
        for (LotLineageEdge edge : parentEdges) {
            lotRepository.findById(edge.getParentLotId())
                    .ifPresent(parent -> node.addRelated(buildCompositeRecursive(parent, visited, depth + 1, maxDepth)));
        }
        return node;
    }

    /**
     * FR10: Verifies SHA-256 hash chain integrity for a lot and all upstream lots in its lineage.
     */
    public HashChainService.IntegrityReport verifyIntegrity(UUID lotId, boolean includeLineage) {
        findAndAuthorizeLot(lotId);
        List<UUID> targetLots = new ArrayList<>();
        targetLots.add(lotId);

        if (includeLineage) {
            List<Object[]> rows = edgeRepository.traceBackward(lotId, 10);
            Set<UUID> seen = new HashSet<>(targetLots);
            for (Object[] row : rows) {
                UUID p = toUuid(row[0]);
                if (seen.add(p)) targetLots.add(p);
            }
        }

        int totalChecked = 0;
        List<HashChainService.TamperedEvent> allTampered = new ArrayList<>();
        for (UUID id : targetLots) {
            List<LotEvent> events = eventRepository.findByLotIdOrderBySequenceNoAsc(id);
            HashChainService.IntegrityReport r = hashChainService.verifyChain(events);
            totalChecked += r.eventsChecked();
            allTampered.addAll(r.tamperedEvents());
        }
        return new HashChainService.IntegrityReport(allTampered.isEmpty(), totalChecked, allTampered);
    }

    private LotEvent appendHashedEvent(Lot lot, String eventType, BigDecimal quantity,
                                       edu.cse444.threadtrace.lineage.domain.LotUnit unit,
                                       BigDecimal inputQty, BigDecimal lossPct,
                                       UUID facilityId, UUID productionLineId, String metadataJson,
                                       UUID correctionOfEventId, boolean flagged, String flagReason) {
        LotEvent last = eventRepository.findTopByLotIdOrderBySequenceNoDesc(lot.getId()).orElse(null);
        long nextSeq = last != null ? last.getSequenceNo() + 1 : 1L;
        String prevHash = last != null ? last.getEventHash() : HashChainService.GENESIS_HASH;
        Instant now = Instant.now();

        String eventHash = hashChainService.computeEventHash(
                prevHash, lot.getId(), nextSeq, eventType, quantity, unit, now, metadataJson);

        LotEvent event = new LotEvent(
                UUID.randomUUID(), lot.getId(), nextSeq, eventType, quantity, unit,
                inputQty, lossPct, facilityId, productionLineId,
                currentUserService.currentUsername(), now, metadataJson,
                prevHash, eventHash, correctionOfEventId, flagged, flagReason
        );
        return eventRepository.save(event);
    }

    public Lot findAndAuthorizeLot(UUID lotId) {
        Lot lot = lotRepository.findById(lotId)
                .orElseThrow(() -> new ResourceNotFoundException("Lot not found: " + lotId));
        if (currentUserService.resolveAudienceRole() == AudienceRole.BRAND) {
            UUID callerBrand = currentUserService.currentBrandId()
                    .orElseThrow(() -> new AccessDeniedException("Brand token missing brandId claim"));
            if (!callerBrand.equals(lot.getBrandId())) {
                throw new AccessDeniedException("Cross-brand access refused for lot " + lot.getLotCode());
            }
        }
        return lot;
    }

    private static UUID toUuid(Object value) {
        return value instanceof UUID u ? u : UUID.fromString(value.toString());
    }
}
