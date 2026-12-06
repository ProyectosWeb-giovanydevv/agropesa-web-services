# Registro de decisiones de arquitectura (ADR)

Cada ADR documenta una decisión importante: el contexto, lo que se decidió y sus consecuencias. Formato basado en [Michael Nygard](https://cognitect.com/blog/2011/11/15/documenting-architecture-decisions).

| # | Decisión | Estado |
|---|---|---|
| [0001](0001-registrar-decisiones.md) | Registrar las decisiones de arquitectura | Aceptada |
| [0002](0002-monolito-modular.md) | Monolito modular en lugar de microservicios | Aceptada |
| [0003](0003-clean-architecture-y-ddd.md) | Clean Architecture y DDD táctico por módulo | Aceptada |
| [0004](0004-integracion-entre-modulos.md) | Integración entre módulos con puertos, ACL y eventos | Aceptada |
| [0005](0005-postgresql-y-flyway.md) | PostgreSQL con tablas creadas por Hibernate, H2 solo para tests | Aceptada |
| [0006](0006-autenticacion-jwt-y-google.md) | JWT propio y login con Google | Aceptada |
| [0007](0007-anular-en-lugar-de-borrar.md) | Anular registros en lugar de borrarlos | Aceptada |
| [0008](0008-merma-por-lotes.md) | La pasa se controla por lotes para medir la merma | Aceptada |
| [0009](0009-reportes-pdf-excel.md) | Reportes con Strategy sobre OpenPDF y Apache POI | Aceptada |
| [0010](0010-multiempresa.md) | Datos separados por empresa desde la versión 1 | Aceptada |
| [0011](0011-java-25-spring-boot-4.md) | Java 25 y Spring Boot 4 | Aceptada |
| [0012](0012-dinero-y-kilos-como-objetos-de-valor.md) | Dinero y kilos como objetos de valor con BigDecimal | Aceptada |
| [0013](0013-codigo-en-ingles-interfaz-en-espanol.md) | Código en inglés, interfaz en español | Aceptada |

Para una decisión nueva copia [plantilla.md](plantilla.md) con el siguiente número.
