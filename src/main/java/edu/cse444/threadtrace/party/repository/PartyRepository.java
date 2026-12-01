package edu.cse444.threadtrace.party.repository;

import edu.cse444.threadtrace.party.domain.Party;
import edu.cse444.threadtrace.party.domain.PartyType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PartyRepository extends JpaRepository<Party, UUID> {
    boolean existsByCode(String code);
    Optional<Party> findByCode(String code);
    Page<Party> findByPartyType(PartyType partyType, Pageable pageable);
}
