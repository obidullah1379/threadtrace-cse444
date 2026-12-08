package edu.cse444.threadtrace;

import edu.cse444.threadtrace.compliance.service.EvidenceService;
import edu.cse444.threadtrace.lineage.domain.LotUnit;
import edu.cse444.threadtrace.lineage.dto.LineageDtos.CreateLotRequest;
import edu.cse444.threadtrace.lineage.dto.LineageDtos.OutputLotSpec;
import edu.cse444.threadtrace.lineage.dto.LineageDtos.ParentAllocation;
import edu.cse444.threadtrace.lineage.dto.LineageDtos.TransformLotsRequest;
import edu.cse444.threadtrace.lineage.repository.LotRepository;
import edu.cse444.threadtrace.lineage.service.LineageService;
import edu.cse444.threadtrace.party.domain.PartyType;
import edu.cse444.threadtrace.party.dto.PartyDtos.CreateFactoryRequest;
import edu.cse444.threadtrace.party.dto.PartyDtos.CreatePartyRequest;
import edu.cse444.threadtrace.party.dto.PartyDtos.CreateProductionLineRequest;
import edu.cse444.threadtrace.party.service.PartyService;
import edu.cse444.threadtrace.passport.service.PassportService;
import edu.cse444.threadtrace.shared.security.AudienceRole;
import edu.cse444.threadtrace.shared.security.AuthController;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Seeds a realistic Bangladeshi RMG-to-EU supply chain on first startup (docker/dev profiles)
 * so /passports/DPP-NORDIC-2026-001 and Swagger endpoints are immediately demonstrable.
 */
@Component
@Profile({"dev", "docker"})
public class DemoDataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final LotRepository lotRepository;
    private final PartyService partyService;
    private final LineageService lineageService;
    private final EvidenceService evidenceService;
    private final PassportService passportService;

    public DemoDataSeeder(LotRepository lotRepository,
                          PartyService partyService,
                          LineageService lineageService,
                          EvidenceService evidenceService,
                          PassportService passportService) {
        this.lotRepository = lotRepository;
        this.partyService = partyService;
        this.lineageService = lineageService;
        this.evidenceService = evidenceService;
        this.passportService = passportService;
    }

    @Override
    public void run(String... args) {
        if (lotRepository.count() > 0) {
            return;
        }
        log.info("Seeding ThreadTrace demo supply chain (Gazipur Mill -> Savar Dye -> Ashulia Factory -> EU Passport)...");

        var mill = partyService.createParty(new CreatePartyRequest(
                "MILL-GAZIPUR-01", "Gazipur Eco Spinning & Fabric Mill", PartyType.FABRIC_MILL,
                "Bangladesh", "Gazipur", "Plot 18, BSCIC Industrial Road, Tongi", "ops@gazipurmill.bd", new BigDecimal("4.85")), AudienceRole.ADMIN);

        var dye = partyService.createParty(new CreatePartyRequest(
                "DYE-SAVAR-01", "Savar Zero-Discharge Dye House", PartyType.DYE_HOUSE,
                "Bangladesh", "Savar", "Sector 4, DEPZ Extension, Savar", "lab@savardye.bd", new BigDecimal("1.90")), AudienceRole.ADMIN);

        var garmentOrg = partyService.createParty(new CreatePartyRequest(
                "RMG-ASHULIA-01", "Padma Green Apparels Ltd.", PartyType.GARMENT_FACTORY,
                "Bangladesh", "Ashulia, Dhaka", "Plot 77, Jamgora Industrial Zone, Ashulia", "compliance@padmaapparels.bd", new BigDecimal("6.40")), AudienceRole.ADMIN);

        var factory = partyService.createFactory(new CreateFactoryRequest(
                garmentOrg.id(), "FAC-ASHULIA-01", "Padma Unit 1 — Knitwear", "Bangladesh", "Ashulia, Dhaka",
                "Plot 77, Jamgora Industrial Zone, Ashulia", 1450), AudienceRole.ADMIN);

        var cutLine = partyService.createProductionLine(factory.id(), new CreateProductionLineRequest(
                "LINE-CUT-A", "Auto-Spreader Cutting Line A", "CUT", 3000));
        var sewLine = partyService.createProductionLine(factory.id(), new CreateProductionLineRequest(
                "LINE-SEW-04", "Circular Knit Sewing Line 4", "SEW", 1800));

        var organicFabric = lineageService.createLot(new CreateLotRequest(
                "LOT-FAB-ORG-001", AuthController.BRAND_NORDIC_ID, "ST-2026-HOODIE",
                "ORGANIC_COTTON", LotUnit.KG, new BigDecimal("600"),
                new BigDecimal("100"), BigDecimal.ZERO, mill.id(), factory.id(), null));

        var recycledPoly = lineageService.createLot(new CreateLotRequest(
                "LOT-FAB-REC-002", AuthController.BRAND_NORDIC_ID, "ST-2026-HOODIE",
                "RECYCLED_POLYESTER", LotUnit.KG, new BigDecimal("400"),
                BigDecimal.ZERO, new BigDecimal("100"), dye.id(), factory.id(), null));

        evidenceService.attachEvidence(mill.id(), organicFabric.id(), "GOTS", "GOTS-BD-2026-8841",
                "Control Union Certifications", "Organic Cotton Fabric Lots", "ORGANIC",
                LocalDate.now().minusMonths(2), LocalDate.now().plusMonths(10), null);

        evidenceService.attachEvidence(dye.id(), recycledPoly.id(), "GRS", "GRS-BD-2026-3319",
                "Intertek Global", "Post-Consumer Recycled Polyester", "RECYCLED",
                LocalDate.now().minusMonths(1), LocalDate.now().plusMonths(11), null);

        evidenceService.attachEvidence(garmentOrg.id(), null, "OEKO_TEX_100", "OEKO-2026-9910",
                "Hohenstein Institute", "Finished Knitwear", "SAFETY",
                LocalDate.now().minusMonths(11), LocalDate.now().plusDays(15), null);

        var cutResult = lineageService.transformLots(new TransformLotsRequest(
                "CUT", AuthController.BRAND_NORDIC_ID, factory.id(), cutLine.id(),
                List.of(
                        new ParentAllocation(organicFabric.id(), new BigDecimal("600")),
                        new ParentAllocation(recycledPoly.id(), new BigDecimal("400"))
                ),
                List.of(new OutputLotSpec(
                        "LOT-CUT-2026-101", "ST-2026-HOODIE", "ORGANIC_RECYCLED_FLEECE",
                        LotUnit.KG, new BigDecimal("920"), new BigDecimal("60"), new BigDecimal("40"))),
                null));

        var sewResult = lineageService.transformLots(new TransformLotsRequest(
                "SEW", AuthController.BRAND_NORDIC_ID, factory.id(), sewLine.id(),
                List.of(new ParentAllocation(cutResult.createdLots().get(0).id(), new BigDecimal("920"))),
                List.of(new OutputLotSpec(
                        "LOT-SEW-2026-201", "ST-2026-HOODIE", "ORGANIC_RECYCLED_FLEECE",
                        LotUnit.KG, new BigDecimal("900"), new BigDecimal("60"), new BigDecimal("40"))),
                null));

        var washResult = lineageService.transformLots(new TransformLotsRequest(
                "WASH", AuthController.BRAND_NORDIC_ID, factory.id(), sewLine.id(),
                List.of(new ParentAllocation(sewResult.createdLots().get(0).id(), new BigDecimal("900"))),
                List.of(new OutputLotSpec(
                        "LOT-WASH-2026-251", "ST-2026-HOODIE", "ORGANIC_RECYCLED_FLEECE",
                        LotUnit.KG, new BigDecimal("890"), new BigDecimal("60"), new BigDecimal("40"))),
                null));

        var packResult = lineageService.transformLots(new TransformLotsRequest(
                "PACK", AuthController.BRAND_NORDIC_ID, factory.id(), sewLine.id(),
                List.of(new ParentAllocation(washResult.createdLots().get(0).id(), new BigDecimal("890"))),
                List.of(new OutputLotSpec(
                        "LOT-CTN-2026-301", "ST-2026-HOODIE", "FINISHED_HOODIE",
                        LotUnit.PIECES, new BigDecimal("2000"), new BigDecimal("60"), new BigDecimal("40"))),
                null));

        passportService.generatePassport(new PassportService.GeneratePassportRequest(
                "DPP-NORDIC-2026-001",
                packResult.createdLots().get(0).id(),
                "ST-2026-HOODIE",
                "SHP-EU-HAMBURG-2026-09",
                "60% Certified Organic Cotton, 40% Certified Recycled Polyester",
                "Machine wash cold 30C inside-out. Do not bleach. Free seam repair at Nordic Wear stores.",
                "Return to any EU textile take-back bin. Separable cotton/poly blend certified for fibre-to-fibre recycling.",
                Map.of("productCategory", "Hoodie", "season", "AW2026", "euEsprReady", true, "repairabilityIndex", "8.9/10")
        ));

        log.info("Demo seed complete! Open http://localhost:8080/passports/DPP-NORDIC-2026-001");
    }
}
