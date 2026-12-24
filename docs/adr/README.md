# Architecture decision records (ADR)

Each ADR documents an important decision: its context, what was decided and its consequences. The format is based on [Michael Nygard's](https://cognitect.com/blog/2011/11/15/documenting-architecture-decisions).

| # | Decision | Status |
|---|---|---|
| [0001](0001-registrar-decisiones.md) | Record architecture decisions | Accepted |
| [0002](0002-monolito-modular.md) | Modular monolith instead of microservices | Accepted |
| [0003](0003-clean-architecture-y-ddd.md) | Clean Architecture and tactical DDD per module | Accepted |
| [0004](0004-integracion-entre-modulos.md) | Module integration through ports, ACLs and events | Accepted |
| [0005](0005-postgresql-y-flyway.md) | PostgreSQL with tables created by Hibernate, H2 for tests only | Accepted |
| [0006](0006-autenticacion-jwt-y-google.md) | Self-issued JWTs and Google sign-in | Accepted |
| [0007](0007-anular-en-lugar-de-borrar.md) | Cancel records instead of deleting them | Accepted |
| [0008](0008-merma-por-lotes.md) | Track factory fruit by lots to measure shrinkage | Accepted |
| [0009](0009-reportes-pdf-excel.md) | Reports with the Strategy pattern on OpenPDF and Apache POI | Accepted |
| [0010](0010-multiempresa.md) | Data separated by company from the first version | Accepted |
| [0011](0011-java-25-spring-boot-4.md) | Java 25 and Spring Boot 4 | Accepted |
| [0012](0012-dinero-y-kilos-como-objetos-de-valor.md) | Money and kilograms as value objects with BigDecimal | Accepted |
| [0013](0013-codigo-en-ingles-interfaz-en-espanol.md) | Code in English, user interface in Spanish | Accepted |
| [0014](0014-superadministrador-y-aprobacion.md) | Platform administrator and approval of companies | Accepted |

For a new decision, copy [plantilla.md](plantilla.md) using the next number.
