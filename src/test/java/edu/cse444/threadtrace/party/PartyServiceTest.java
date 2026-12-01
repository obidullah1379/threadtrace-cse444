package edu.cse444.threadtrace.party;

import edu.cse444.threadtrace.party.domain.Party;
import edu.cse444.threadtrace.party.domain.PartyType;
import edu.cse444.threadtrace.party.dto.PartyDtos.CreatePartyRequest;
import edu.cse444.threadtrace.party.dto.PartyDtos.PartyResponse;
import edu.cse444.threadtrace.party.repository.FactoryRepository;
import edu.cse444.threadtrace.party.repository.PartyRepository;
import edu.cse444.threadtrace.party.repository.ProductionLineRepository;
import edu.cse444.threadtrace.party.service.PartyService;
import edu.cse444.threadtrace.shared.error.DuplicateResourceException;
import edu.cse444.threadtrace.shared.security.AudienceRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PartyServiceTest {

    @Mock private PartyRepository partyRepository;
    @Mock private FactoryRepository factoryRepository;
    @Mock private ProductionLineRepository productionLineRepository;

    private PartyService partyService;

    @BeforeEach
    void setUp() {
        partyService = new PartyService(partyRepository, factoryRepository, productionLineRepository);
    }

    @Test
    void createParty_hidesConfidentialFieldsForBrandAudience() {
        var req = new CreatePartyRequest(
                "MILL-BD-01",
                "Gazipur Organic Spinning Mill",
                PartyType.SPINNING_MILL,
                "Bangladesh",
                "Gazipur",
                "Plot 42, BSCIC Industrial Area, Tongi",
                "ops@gazipurmill.com",
                new BigDecimal("4.75")
        );
        when(partyRepository.existsByCode("MILL-BD-01")).thenReturn(false);
        when(partyRepository.save(any(Party.class))).thenAnswer(inv -> inv.getArgument(0));

        PartyResponse brandView = partyService.createParty(req, AudienceRole.BRAND);
        assertThat(brandView.code()).isEqualTo("MILL-BD-01");
        assertThat(brandView.exactStreetAddress()).isNull();
        assertThat(brandView.defaultUnitPriceUsd()).isNull();

        PartyResponse auditorView = partyService.createParty(req, AudienceRole.AUDITOR);
        assertThat(auditorView.exactStreetAddress()).isEqualTo("Plot 42, BSCIC Industrial Area, Tongi");
        assertThat(auditorView.defaultUnitPriceUsd()).isEqualByComparingTo("4.75");
    }

    @Test
    void createParty_rejectsDuplicateCode() {
        var req = new CreatePartyRequest(
                "MILL-DUP", "Dup Mill", PartyType.FABRIC_MILL, "Bangladesh", "Narayanganj", null, null, null);
        when(partyRepository.existsByCode("MILL-DUP")).thenReturn(true);

        assertThatThrownBy(() -> partyService.createParty(req, AudienceRole.ADMIN))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("MILL-DUP");
    }

    @Test
    void getParty_returnsEntityForPublicWithoutConfidentialFields() {
        UUID id = UUID.randomUUID();
        Party party = new Party(id, "DYE-01", "Savar Eco Dye", PartyType.DYE_HOUSE,
                "Bangladesh", "Savar", "Secret Road 12", "dye@savar.com", new BigDecimal("2.10"));
        when(partyRepository.findById(id)).thenReturn(Optional.of(party));

        PartyResponse publicView = partyService.getParty(id, AudienceRole.PUBLIC);
        assertThat(publicView.regionCity()).isEqualTo("Savar");
        assertThat(publicView.exactStreetAddress()).isNull();
        assertThat(publicView.contactEmail()).isNull();
        assertThat(publicView.defaultUnitPriceUsd()).isNull();
    }
}
