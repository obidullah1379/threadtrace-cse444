package edu.cse444.threadtrace.lineage.repository;

import edu.cse444.threadtrace.lineage.domain.LotEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LotEventRepository extends JpaRepository<LotEvent, UUID> {
    Optional<LotEvent> findTopByLotIdOrderBySequenceNoDesc(UUID lotId);
    List<LotEvent> findByLotIdOrderBySequenceNoAsc(UUID lotId);
    Page<LotEvent> findByLotIdOrderBySequenceNoAsc(UUID lotId, Pageable pageable);
    List<LotEvent> findByLotIdInOrderByLotIdAscSequenceNoAsc(Collection<UUID> lotIds);
}
