package edu.cse444.threadtrace.party.service;

import edu.cse444.threadtrace.party.domain.Factory;
import edu.cse444.threadtrace.party.domain.Party;
import edu.cse444.threadtrace.party.domain.PartyType;
import edu.cse444.threadtrace.party.domain.ProductionLine;
import edu.cse444.threadtrace.party.dto.PartyDtos.CreateFactoryRequest;
import edu.cse444.threadtrace.party.dto.PartyDtos.CreatePartyRequest;
import edu.cse444.threadtrace.party.dto.PartyDtos.CreateProductionLineRequest;
import edu.cse444.threadtrace.party.dto.PartyDtos.FactoryResponse;
import edu.cse444.threadtrace.party.dto.PartyDtos.PartyResponse;
import edu.cse444.threadtrace.party.dto.PartyDtos.ProductionLineResponse;
import edu.cse444.threadtrace.party.repository.FactoryRepository;
import edu.cse444.threadtrace.party.repository.PartyRepository;
import edu.cse444.threadtrace.party.repository.ProductionLineRepository;
import edu.cse444.threadtrace.shared.error.DuplicateResourceException;
import edu.cse444.threadtrace.shared.error.ResourceNotFoundException;
import edu.cse444.threadtrace.shared.security.AudienceRole;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class PartyService {

    private static final Logger log = LoggerFactory.getLogger(PartyService.class);

    private final PartyRepository partyRepository;
    private final FactoryRepository factoryRepository;
    private final ProductionLineRepository productionLineRepository;

    public PartyService(PartyRepository partyRepository,
                        FactoryRepository factoryRepository,
                        ProductionLineRepository productionLineRepository) {
        this.partyRepository = partyRepository;
        this.factoryRepository = factoryRepository;
        this.productionLineRepository = productionLineRepository;
    }

    @Transactional
    public PartyResponse createParty(CreatePartyRequest req, AudienceRole role) {
        if (partyRepository.existsByCode(req.code())) {
            throw new DuplicateResourceException("Party with code '%s' already exists".formatted(req.code()));
        }
        Party party = new Party(
                UUID.randomUUID(),
                req.code(),
                req.name(),
                req.partyType(),
                req.country(),
                req.regionCity(),
                req.exactStreetAddress(),
                req.contactEmail(),
                req.defaultUnitPriceUsd()
        );
        Party saved = partyRepository.save(party);
        log.info("Registered party code={} type={} country={}", saved.getCode(), saved.getPartyType(), saved.getCountry());
        return PartyResponse.from(saved, role);
    }

    public Page<PartyResponse> listParties(PartyType type, Pageable pageable, AudienceRole role) {
        Page<Party> page = (type != null)
                ? partyRepository.findByPartyType(type, pageable)
                : partyRepository.findAll(pageable);
        return page.map(p -> PartyResponse.from(p, role));
    }

    public PartyResponse getParty(UUID id, AudienceRole role) {
        Party party = partyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Party not found: " + id));
        return PartyResponse.from(party, role);
    }

    @Transactional
    public FactoryResponse createFactory(CreateFactoryRequest req, AudienceRole role) {
        if (factoryRepository.existsByCode(req.code())) {
            throw new DuplicateResourceException("Factory with code '%s' already exists".formatted(req.code()));
        }
        Party party = partyRepository.findById(req.partyId())
                .orElseThrow(() -> new ResourceNotFoundException("Owner party not found: " + req.partyId()));

        Factory factory = new Factory(
                UUID.randomUUID(),
                party,
                req.code(),
                req.name(),
                req.country(),
                req.regionCity(),
                req.exactStreetAddress(),
                req.workerCount()
        );
        Factory saved = factoryRepository.save(factory);
        log.info("Registered factory code={} partyId={}", saved.getCode(), party.getId());
        return FactoryResponse.from(saved, role);
    }

    public Page<FactoryResponse> listFactories(UUID partyId, Pageable pageable, AudienceRole role) {
        Page<Factory> page = (partyId != null)
                ? factoryRepository.findByPartyId(partyId, pageable)
                : factoryRepository.findAll(pageable);
        return page.map(f -> FactoryResponse.from(f, role));
    }

    @Transactional
    public ProductionLineResponse createProductionLine(UUID factoryId, CreateProductionLineRequest req) {
        Factory factory = factoryRepository.findById(factoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Factory not found: " + factoryId));

        if (productionLineRepository.existsByFactoryIdAndCode(factoryId, req.code())) {
            throw new DuplicateResourceException("Production line '%s' already exists in factory %s".formatted(req.code(), factoryId));
        }

        ProductionLine line = new ProductionLine(
                UUID.randomUUID(),
                factory,
                req.code(),
                req.name(),
                req.processCapability(),
                req.dailyCapacityPieces()
        );
        ProductionLine saved = productionLineRepository.save(line);
        log.info("Registered production line code={} factoryId={}", saved.getCode(), factoryId);
        return ProductionLineResponse.from(saved);
    }

    public Page<ProductionLineResponse> listProductionLines(UUID factoryId, Pageable pageable) {
        if (!factoryRepository.existsById(factoryId)) {
            throw new ResourceNotFoundException("Factory not found: " + factoryId);
        }
        return productionLineRepository.findByFactoryId(factoryId, pageable)
                .map(ProductionLineResponse::from);
    }
}
