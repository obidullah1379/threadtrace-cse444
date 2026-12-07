package edu.cse444.threadtrace.compliance.repository;

import edu.cse444.threadtrace.compliance.domain.EvidenceDocument;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface EvidenceDocumentRepository extends JpaRepository<EvidenceDocument, UUID> {
    Page<EvidenceDocument> findByLotId(UUID lotId, Pageable pageable);
    Page<EvidenceDocument> findByPartyId(UUID partyId, Pageable pageable);
    List<EvidenceDocument> findByLotIdInOrPartyIdIn(Collection<UUID> lotIds, Collection<UUID> partyIds);
    List<EvidenceDocument> findByStatusInAndValidUntilBefore(Collection<EvidenceDocument.Status> statuses, LocalDate date);
    List<EvidenceDocument> findByStatusAndValidUntilBetween(EvidenceDocument.Status status, LocalDate start, LocalDate end);
}
