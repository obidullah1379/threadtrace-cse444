package edu.cse444.threadtrace.passport.repository;

import edu.cse444.threadtrace.passport.domain.DigitalProductPassport;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PassportRepository extends JpaRepository<DigitalProductPassport, UUID> {
    Optional<DigitalProductPassport> findByPassportCodeAndLatestTrue(String passportCode);
    Optional<DigitalProductPassport> findByPassportCodeAndVersion(String passportCode, int version);
    List<DigitalProductPassport> findByPassportCodeOrderByVersionDesc(String passportCode);
    List<DigitalProductPassport> findByLotIdAndLatestTrue(UUID lotId);
    List<DigitalProductPassport> findByLatestTrue();
    Page<DigitalProductPassport> findByLatestTrue(Pageable pageable);
    Page<DigitalProductPassport> findByBrandIdAndLatestTrue(UUID brandId, Pageable pageable);
}
