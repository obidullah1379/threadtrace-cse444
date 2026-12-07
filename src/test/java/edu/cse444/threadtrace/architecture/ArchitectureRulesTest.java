package edu.cse444.threadtrace.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * C6: Architecture rules as automated tests enforcing clean modular & layered boundaries
 * and QA5 adaptability (lineage & mass balance remain isolated from passport & importer).
 */
class ArchitectureRulesTest {

    private final JavaClasses classes = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("edu.cse444.threadtrace");

    @Test
    void domainShouldNotDependOnWebOrServiceLayers() {
        noClasses()
                .that().resideInAPackage("..domain..")
                .should().dependOnClassesThat().resideInAnyPackage("..web..", "..service..", "..repository..")
                .allowEmptyShould(true)
                .check(classes);
    }

    @Test
    void webControllersShouldNotAccessRepositoriesDirectly() {
        noClasses()
                .that().resideInAPackage("..web..")
                .should().dependOnClassesThat().resideInAPackage("..repository..")
                .allowEmptyShould(true)
                .check(classes);
    }

    @Test
    void sharedModuleShouldNotDependOnFeatureModules() {
        noClasses()
                .that().resideInAPackage("..shared..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "..party..", "..lineage..", "..compliance..", "..footprint..", "..passport..", "..importer..")
                .allowEmptyShould(true)
                .check(classes);
    }

    @Test
    void partyModuleShouldStayIndependentOfDownstreamModules() {
        noClasses()
                .that().resideInAPackage("..party..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "..lineage..", "..compliance..", "..footprint..", "..passport..", "..importer..")
                .allowEmptyShould(true)
                .check(classes);
    }

    @Test
    void lineageAndComplianceShouldNotDependOnPassportOrImporter() {
        noClasses()
                .that().resideInAnyPackage("..lineage..", "..compliance..")
                .should().dependOnClassesThat().resideInAnyPackage("..passport..", "..importer..")
                .allowEmptyShould(true)
                .check(classes);
    }
}
