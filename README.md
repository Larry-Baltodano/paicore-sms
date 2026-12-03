# PAiCore SMS Gateway

Technical assessment solution for PAiCore Technology: an HTTP-to-SMPP
messaging gateway that receives SMS submission requests over HTTP, processes
them asynchronously with Java Virtual Threads, sends them over SMPP v3.4,
and persists one CDR per submission in PostgreSQL.

> Work in progress — Phase 1 (project skeleton).

## Stack

- Java 25
- Spring Boot 3.5.16
- Maven
- PostgreSQL 17
- jSMPP 3.0.0
- Flyway (managed by Spring Boot BOM)

## Known decisions

- Repository is public per PAiCore confirmation (email), although the
  technical document initially mentioned private.
- No Lombok (avoids Java 25 compatibility risk; use `record` and explicit
  getters/setters).
- Used ./mvnw

_(README is completed in later phases.)_