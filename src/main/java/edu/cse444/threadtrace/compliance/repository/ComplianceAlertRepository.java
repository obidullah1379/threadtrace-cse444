package edu.cse444.threadtrace.compliance.repository;

import edu.cse444.threadtrace.compliance.domain.ComplianceAlert;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ComplianceAlertRepository extends JpaRepository<ComplianceAlert, UUID> {
    Page<ComplianceAlert> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
