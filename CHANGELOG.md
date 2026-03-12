# Changelog

## 0.2.0

- Prepared the project for first Maven Central publication via the Sonatype Central Portal Maven plugin.
- Switched published coordinates to the GitHub-backed namespace `io.github.alexkovalchuk2k`.
- Added release-profile wiring for sources, javadocs, and GPG signatures.
- Released the Micrometer integration and maintainer-hardening changes as the first public release candidate.

## 0.2.0-SNAPSHOT

- Added `context-futures-micrometer` with a `MicrometerPropagator` bridge for Micrometer context snapshots.
- Expanded CI to validate Java 17 and Java 21.
- Added support metadata and project automation with contributing guidance, security reporting, PR template, and Dependabot.
- Added deeper coverage for context install/close ordering, deadline boundaries, and outcome invariants.

## 0.1.0-SNAPSHOT

- Added `context-futures-core` with typed fan-in/fan-out helpers and deadline support.
- Added generic context propagation primitives for `ThreadLocal`-style state.
- Added `context-futures-slf4j` with SLF4J MDC integration.
- Added unit and integration tests for cancellation, deadlines, and context cleanup.
- Added GitHub Actions CI and public project metadata.
