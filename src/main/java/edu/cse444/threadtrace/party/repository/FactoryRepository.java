package edu.cse444.threadtrace.party.repository;

import edu.cse444.threadtrace.party.domain.Factory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface FactoryRepository extends JpaRepository<Factory, UUID> {
    boolean existsByCode(String code);
    Optional<Factory> findByCode(String code);
    Page<Factory> findByPartyId(UUID partyId, Pageable pageable);
}
