package edu.cse444.threadtrace.lineage.repository;

import edu.cse444.threadtrace.lineage.domain.Lot;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LotRepository extends JpaRepository<Lot, UUID> {
    boolean existsByLotCode(String lotCode);
    Optional<Lot> findByLotCode(String lotCode);
    Page<Lot> findByBrandId(UUID brandId, Pageable pageable);
    Page<Lot> findByStyleCode(String styleCode, Pageable pageable);
    List<Lot> findByOrphanFlagTrue();
}
