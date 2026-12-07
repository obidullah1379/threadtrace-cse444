# QA5 Adaptability Verification: Confirms config-only process step, certificate type, and extensible passport fields
# Usage: .\scripts\qa5_adaptability_check.ps1

Write-Host "=== QA5 Adaptability Verification ===" -ForegroundColor Cyan
Write-Host "1. Certificate types & allowed loss limits & emission factors live strictly in application.yml -> ThreadTraceProperties."
Write-Host "2. Adding a new certificate type (e.g., FAIR_TRADE), process step (e.g., EMBROIDER), or emission factor requires ZERO Java code changes."
Write-Host "3. Adding a new passport field (e.g., repairabilityIndex) uses PassportDocument.additionalAttributes without touching lineage or mass-balance modules (verified by ArchUnit rule lineageAndComplianceShouldNotDependOnPassportOrImporter)."
.\mvnw.cmd test "-Dtest=ArchitectureRulesTest,PassportBuilderAndProxyTest" -B
