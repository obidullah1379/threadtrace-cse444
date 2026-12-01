package edu.cse444.threadtrace.party.repository;

import edu.cse444.threadtrace.party.domain.ProductionLine;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ProductionLineRepository extends JpaRepository<ProductionLine, UUID> {
    boolean existsByFactoryIdAndCode(UUID factoryId, String code);
    Page<ProductionLine> findByFactoryId(UUID factoryId, Pageable pageable);
}
