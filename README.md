# AgroPesa API

> Backend that keeps the accounts of a passion fruit buying business (and, later on, of any fruit): purchases from farmers recorded weighing by weighing, sales to buyers, factory sales with shrinkage control, price history, and PDF and Excel reports.

![Version](https://img.shields.io/badge/version-1.1.0-4B1D52)
![Java](https://img.shields.io/badge/Java-25-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1-6DB33F)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-17-336791)
![Architecture](https://img.shields.io/badge/architecture-modular%20monolith-4B1D52)
![License](https://img.shields.io/badge/license-MIT-F6C324)

## The problem

A passion fruit buying business weighs each purchase in several weighings (boxes or crates) and in two grades with different prices: **first grade** (*Primera*) and **factory grade** (*Pasa*, the fruit that goes to a factory). First-grade fruit is sold to buyers. Factory fruit is stored during the week, weighed again on Saturday and sold to the factory. Weight is lost between the purchase and the sale (**shrinkage**, or *merma*), and without records nobody knows how much was lost, how much each farmer is owed or who the best supplier of the season is.

AgroPesa solves this:

| Need | How AgroPesa covers it |
|---|---|
| Record a purchase weighing by weighing | Purchases with one block per grade; weighings with kilograms, container count and box or crate; automatic totals |
| Price of the day | Prices per grade with history and chart data; prefilled in the purchase and editable |
| Pay the farmer with proof | PDF or Excel settlement with every weighing, the totals and the company logo |
| Sell first-grade fruit | Sales to buyers with kilograms and the price of the day (weighings are optional) |
| Know how much factory fruit was lost | Each purchase leaves a lot of factory fruit; a factory sale settles lots and calculates the shrinkage (kg and %) and the days since the first pickup |
| See the business at a glance | Dashboard with current prices and trends, daily and monthly totals, and stock |
| Keep the accounts | Purchase, sales, factory and shrinkage, supplier ranking and general summary reports |

## Stack

- **Java 25** and **Spring Boot 4.1** (Web MVC, Data JPA, Validation, Security, OAuth2 Resource Server, Actuator)
- **PostgreSQL 17** in development and production, **H2** (PostgreSQL mode) for the tests only, tables created by **Hibernate** (`ddl-auto`)
- Self-issued **JWTs** (HS256) and **Google sign-in** (ID token verified against Google's JWKS)
- **OpenPDF** and **Apache POI** for the PDF and Excel reports
- **springdoc-openapi** (Swagger UI)
- **Docker**, **Docker Compose** and **GitHub Actions** (CI with tests on H2 and PostgreSQL; image published to GHCR when a tag is pushed)

## Architecture at a glance

A modular monolith with one module per bounded context. Each module follows Clean Architecture (domain → application → infrastructure) and communicates with the others only through ports and anti-corruption layers.

```
pe.agropesa
├── shared       Shared kernel: Kilograms, Money, PricePerKg, errors, security, clock (America/Lima)
├── accounts     Company (RUC, logo, status), users, email and Google sign-in, platform administration
├── partners     Suppliers (farmers), buyers and factories
├── catalog      Products (passion fruit…), grades and purchase prices with history
├── purchases    Purchase → lines per grade → weighings; each factory-grade line is a lot
├── sales        Sales to buyers and to factories (lot settlement and shrinkage)
├── inventory    Stock per grade and manual shrinkage
└── reports      Dashboard and PDF / Excel / JSON reports
```

The code is in English; everything the end user reads (error messages, reports, PDF and Excel files) is in Spanish ([ADR 0013](docs/adr/0013-codigo-en-ingles-interfaz-en-espanol.md)).

For more detail, see [docs/architecture.md](docs/architecture.md), the decisions in [docs/adr](docs/adr), the UML diagrams in [docs/uml](docs/uml) and the C4 model in [docs/c4/workspace.dsl](docs/c4/workspace.dsl).

### Patterns

| Pattern | Where |
|---|---|
| Aggregate, Entity, Value Object (DDD) | `Purchase`/`PurchaseLine`, `Sale`, `Partner`, `Company`; `Kilograms`, `Money`, `Ruc`, `Weighing`… |
| Domain Event + Observer | `CompanyRegistered` → the catalog creates passion fruit with its first and factory grades |
| Ports and Adapters (Hexagonal) | `PurchaseRepository` in the domain, `PurchaseRepositoryAdapter` in the infrastructure |
| Anti-Corruption Layer (ACL) | `GoogleIdentityAcl`, `PurchasesAcl`, `SalesAcl`, `InventoryAcl` |
| Open Host Service | `CatalogQueries`, `PartnerService.info()` |
| Repository + Data Mapper | JPA entities kept separate from the domain model |
| Factory Method | `Purchase.register(...)`, `Sale.register(...)`, `Ruc.optional(...)` |
| Strategy + Factory | `ReportExporter` with `PdfReportExporter` and `ExcelReportExporter`, selected by `ReportExporters` |
| Builder | `SectionBuilder`, used to assemble reports |
| Template Method | `PartnerController`, `SaleController` |
| Specification | Purchase and sale filters with JPA `Specification` |
| Money | `Money` and `PricePerKg` on `BigDecimal` with explicit rounding |

## Getting started

### Requirements

- JDK 25 (or just Docker)
- Maven is not required: the project includes the `mvnw` wrapper

### Configuration per environment

`src/main/resources` contains three files:

| File | When it is used |
|---|---|
| `application.properties` | Always. Shared settings; selects the environment with `SPRING_PROFILES_ACTIVE` (`dev` by default) |
| `application-dev.properties` | Local development: local PostgreSQL, Swagger enabled, detailed logs |
| `application-prod.properties` | Production: everything comes from environment variables; the application does not start if a required one is missing |

Hibernate creates the tables from the JPA entities (`spring.jpa.hibernate.ddl-auto=update` in dev and prod): the first start creates everything, and later starts only add what is missing, without deleting data. The tests use `create-drop`.

### Development with IntelliJ IDEA

1. Install PostgreSQL. There is no need to create the database: if `agropesa` does not exist, the application creates it on startup (`app.database.create-if-missing=true`).
2. Open `Run > Edit Configurations…`, select the `AgroPesaApplication` configuration and set **Environment variables** to:

   ```
   SPRING_PROFILES_ACTIVE=dev;DB_URL=jdbc:postgresql://localhost:5432/agropesa;DB_USERNAME=postgres;DB_PASSWORD=your-password;PLATFORM_ADMIN_EMAIL=owner@example.com;PLATFORM_ADMIN_PASSWORD=choose-one-1
   ```

   If your username and password are `postgres`/`postgres`, you can skip the `DB_*` variables: those are the defaults in `application-dev.properties`. Set the `PLATFORM_ADMIN_*` variables anyway if you want to approve new companies on your PC.
3. Run `AgroPesaApplication`. Hibernate creates the tables on the first start.

From a terminal: `./mvnw spring-boot:run` (Windows: `mvnw.cmd spring-boot:run`).

- API: http://localhost:8080/api/v1
- Swagger UI: http://localhost:8080/swagger-ui.html
- Health: http://localhost:8080/actuator/health

### Production with Docker

```bash
cp .env.example .env            # then change DB_PASSWORD, JWT_SECRET and PLATFORM_ADMIN_*
docker compose up -d --build
```

Docker Compose starts the API with `SPRING_PROFILES_ACTIVE=prod` and passes it the variables from the `.env` file.

### Environment variables

| Variable | Purpose | dev | prod |
|---|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `dev` or `prod` | `dev` | `prod` |
| `DB_URL` | PostgreSQL JDBC URL | `jdbc:postgresql://localhost:5432/agropesa` | required |
| `DB_USERNAME`, `DB_PASSWORD` | PostgreSQL username and password | `postgres` / `postgres` | required |
| `JWT_SECRET` | Token signing key, at least 32 characters | a development-only key | required |
| `CORS_ALLOWED_ORIGINS` | Frontend origins, separated by commas | `http://localhost:4200` | required |
| `PLATFORM_ADMIN_EMAIL`, `PLATFORM_ADMIN_PASSWORD` | Account that approves and manages the companies, created on startup. Without them nobody can approve new companies | empty (disabled) | empty (disabled) |
| `GOOGLE_CLIENT_ID` | Google client ID; set it to an empty value to disable Google sign-in | project client ID | project client ID (empty with Docker Compose unless set in `.env`) |
| `CREATE_DATABASE` | Creates the database if it does not exist | always on | `true` |
| `TOKEN_DURATION` | Token lifetime | `12h` | `12h` |
| `SWAGGER_ENABLED` | Enables Swagger | always on | `false` |
| `PORT` | HTTP port | `8080` | `8080` |

### Tests

```bash
./mvnw verify
```

The suite covers value objects and aggregates, who can sign in, the platform administration, and a complete flow through the API (sign-up → purchase → sale → factory sale with shrinkage → PDF and Excel reports). CI also runs the API tests against PostgreSQL.

## API

The complete contract, with examples and error codes, is in [docs/API.md](docs/API.md). The generated OpenAPI specification is in [docs/openapi.json](docs/openapi.json).

Errors follow RFC 9457 (`application/problem+json`), with a stable `code` in English (for example `INSUFFICIENT_STOCK`, `RUC_ALREADY_REGISTERED` or `LOT_ALREADY_SOLD`) and a `detail` message in Spanish that the frontend can show to the user.

## Key business rules

- The RUC is optional but, when provided, it must be valid (11 digits, taxpayer prefix and SUNAT check digit) and unique.
- Kilograms and prices are never negative, and every weighing must be greater than zero.
- A purchase has at most one block per grade, and blocks without weighings are ignored.
- Nothing is deleted: purchases and sales are **cancelled** with a reason, so traceability is never lost.
- A purchase whose factory fruit has already been sold can be neither cancelled nor corrected.
- Factory fruit that is not delivered can be carried over to the next delivery and is not counted as shrinkage.
- Purchases and sales accept a past date and time, but never a future one.
- Sales to buyers cannot exceed the available stock (configurable with `app.inventory.allow-negative-stock`).
- A new company cannot work until the platform administrator approves it. Suspending a company or deactivating a user takes effect on the next request.
- Creating an account requires accepting the terms and the privacy policy; the accepted version is stored (`app.legal.terms-version`).
- All data is separated by company (multi-tenancy through the `companyId` claim of the token).
- Dates and times use Peruvian time (`America/Lima`).

## Deployment

Recommended: one small VM (2 GB of RAM) that runs PostgreSQL, the API, automatic HTTPS with Caddy, and daily backups with Docker Compose. The frontend is hosted separately on Cloudflare Pages. The files are in [`deploy/`](deploy) and the step-by-step guide for Google Cloud is in [docs/deployment.md](docs/deployment.md).

Managed alternatives: Railway or Render with their hosted PostgreSQL. When a `vX.Y.Z` tag is pushed, GitHub Actions builds the image and publishes it to `ghcr.io`.

The production stack creates a daily `pg_dump` on the server and keeps the last 14 days. Remember to store copies outside the server too.

## Documentation

- [Architecture](docs/architecture.md)
- [Architecture decision records (ADR)](docs/adr)
- [UML diagrams (PlantUML)](docs/uml)
- [C4 model (Structurizr DSL)](docs/c4/workspace.dsl)
- [API contract](docs/API.md)
- [Deployment guide](docs/deployment.md)
- [Contributing](CONTRIBUTING.md)
- [Changelog](CHANGELOG.md)
- [Security](SECURITY.md)

## License

[MIT](LICENSE)
