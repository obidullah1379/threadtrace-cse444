# AI-Usage Log — ThreadTrace (CSE 444 C11)

**Student:** Obidullah (`0242310005101379`)  
**Tool Used:** Antigravity AI Assistant  

## Key Prompts & Sessions
1. **Project Analysis & Architecture Blueprint (Day 1):** Analyzed `CSE444_Course_Projects.docx` (Project 4 — ThreadTrace + Common Requirements C1–C12), evaluated PostgreSQL Recursive CTE vs. Neo4j for lineage storage, mapped 8 design patterns to FR1–FR10, and created a 6-day incremental execution roadmap.
2. **Foundation & FR1 Implementation (Day 1):** Bootstrapped Spring Boot 4.0.10 Maven project, Docker Compose stack (PostgreSQL 17, Redis 7, MinIO), Flyway V1 schema, JWT Resource Server, RFC 9457 ProblemDetail handler, OpenAPI 3, FR1 Parties/Factories/ProductionLines CRUD, and ArchUnit boundary rules.

## Documented AI Mistakes / Incomplete Outputs & Fixes
*(Minimum 3 real cases required by C11 — recorded honestly as encountered during development.)*

| # | Date | What Was Wrong / Incomplete | How It Was Found | How It Was Fixed |
|---|---|---|---|---|
| 1 | 2026-12-07 | Generated `.github/workflows/ci.yml` called `./mvnw test -B`, but `mvnw` was committed on Windows with file mode `100644` (non-executable on Linux), causing CI to fail in 6 seconds. | GitHub Actions email notification (`Run failed: ThreadTrace CI - main (48ac97b)`). | Ran `git update-index --chmod=+x mvnw`, added `chmod +x mvnw` in `ci.yml`, and pinned Testcontainers images to `postgres:17-alpine` & `redis:7-alpine`. |
| 2 | 2026-12-07 | `.gitignore` contained an unanchored `storage/` pattern, which silently ignored the entire Java package `src/main/java/.../compliance/storage/` (`EvidenceStoragePort`, `LocalDiskStorageAdapter`, `MinioStorageAdapter`). Local builds passed (79 files), but GitHub Actions failed to compile (76 files). | Inspected GitHub Actions run #2 (`9682707`) compilation logs showing `package edu.cse444.threadtrace.compliance.storage does not exist`. | Anchored the ignore rule to `/storage/` in `.gitignore` and committed the missing `compliance/storage` Java files. |
| 3 | 2026-12-07 | Initially placed `DemoDataSeeder` inside `edu.cse444.threadtrace.shared.config`, which imported feature modules (`party`, `lineage`, `compliance`, `passport`) — violating our own ArchUnit boundary rule `sharedModuleShouldNotDependOnFeatureModules`. | Caught during pre-commit architecture review against `ArchitectureRulesTest`. | Moved `DemoDataSeeder` to the root application package `edu.cse444.threadtrace`, keeping `shared` 100% independent of feature modules. |
