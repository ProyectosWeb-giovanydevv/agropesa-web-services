# Architecture

AgroPesa is a **modular monolith**: a single deployment (one Docker image, one PostgreSQL database) divided into modules that match the **bounded contexts** of the business. Each module follows **Clean Architecture** and communicates with the others only through explicit contracts.

## Bounded contexts

| Module | Responsibility | Aggregates and value objects | What it offers to other modules |
|---|---|---|---|
| `accounts` | Companies and their approval, users, authentication and platform administration | `Company` (`CompanyStatus`), `Account` (`AccountRole`); `Ruc`, `Email`, `Logo` | `CompanyRegistered` event, letterhead for reports |
| `partners` | Suppliers, buyers and factories | `Partner` (`PartnerType`) | `PartnerService.info/infos` (Open Host Service) |
| `catalog` | Products, grades and purchase prices | `Product`, `Grade`, `PurchasePrice` | `CatalogQueries` (Open Host Service) |
| `purchases` | Purchases weighing by weighing and factory fruit lots | `Purchase` → `PurchaseLine` → `Weighing`; `GradeRef` | Purchased kilograms and factory lots (through ACLs) |
| `sales` | Sales to buyers and factories, shrinkage and carry-over | `Sale`; `SaleWeighing`, `SettledLot`, `SoldGrade` | Sold kilograms and settled lots (through ACLs) |
| `inventory` | Stock per grade and manual shrinkage | `ManualShrinkage` | Available stock |
| `reports` | Dashboard and PDF, Excel and JSON reports | `ReportDocument` (read model) | — |
| `shared` | Shared kernel | `Kilograms`, `Money`, `PricePerKg`, `ContainerType`, exceptions | — |

## Context map

```
            CompanyRegistered (event)
 accounts ───────────────────────────────▶ catalog
    │ letterhead                              │ CatalogQueries (OHS)
    ▼                                         ▼
 reports ◀───── ACL ──── purchases ◀── port ──┘
    ▲                    ▲   │ SettledLots (port)
    │                    │   ▼
    ├──── ACL ──────── sales ── Stock (port) ──────────────▶ inventory
    │                    ▲                                        │
    └──── ACL ───────────┴──────────── partners (OHS) ◀───────────┘
```

- **Customer–supplier with an ACL**: when `sales` needs to know whether there is stock, it defines the `SalePorts.Stock` port in its application layer, and the infrastructure implements it by calling `inventory`. The `inventory` model never enters the `sales` domain.
- **Open Host Service**: `catalog` and `partners` expose stable queries (`CatalogQueries`, `PartnerService.info`) with their own DTOs.
- **Domain event**: when a company signs up, `accounts` publishes `CompanyRegistered` and `catalog` creates passion fruit (`Maracuyá`) with the `Primera` and `Fábrica` grades. `accounts` knows nothing about the catalog.
- **External ACL**: `GoogleIdentityAcl` translates the Google ID token into `ExternalIdentity`, a domain concept.

## Layers inside each module

```
module
├── domain           Aggregates, value objects, rules, repository ports. Plain Java.
├── application      Use cases (services), DTOs, commands and ports to other modules.
└── infrastructure
    ├── persistence  JPA entities, Spring Data, repository adapters (Data Mapper)
    ├── web          REST controllers
    └── acl          Adapters to other modules or external services
```

Dependency rule: `infrastructure → application → domain`. The domain does not import Spring or JPA.

## Purchase flow

1. `PurchaseController` receives the request and builds a `PurchaseCommand` (supplier, product, optional date and time, lines per grade with weighings).
2. `PurchaseService` uses the ports to check that the supplier is active and to get the grade and, if no price was sent, the price in force from the catalog.
3. `Purchase.register(...)` validates the rules (at least one line with weighings, one line per grade, positive kilograms) and calculates the totals.
4. `PurchaseRepository` (JPA adapter) stores the whole aggregate.
5. Each line of a grade with `factoryDestination = true` becomes a pending **lot of factory fruit**.

## Factory sale flow

1. `GET /api/v1/factory/pending` lists the lots of factory fruit that have not been sold.
2. `POST /api/v1/factory/sales` receives the chosen lots (or `settleAllPending`), the kilograms of the new weighing and, optionally, the kilograms carried over to the next delivery.
3. `Sale` calculates the **shrinkage** (kilograms purchased in the lots − kilograms sold − kilograms carried over), its percentage and the days since the first pickup.
4. From that moment, the purchases of those lots can be neither corrected nor cancelled (`LOT_ALREADY_SOLD`).
5. The carry-over becomes a pending lot again. Once another sale settles it, the original sale can be neither corrected nor cancelled (`CARRY_OVER_ALREADY_SOLD`).

## Security

- Passwords hashed with BCrypt (cost 12).
- 12-hour HS256 JWT issued by the API itself, with the `companyId` claim.
- Google sign-in: the frontend obtains the ID token and the API verifies it against Google's JWKS (signature, issuer, audience and expiration).
- On every request, `AccountAccessFilter` asks the `AccountAccess` port (one query) whether the user and the company are still active, and takes the role from the database. A suspension therefore stops the tokens already issued ([ADR 0014](adr/0014-superadministrador-y-aprobacion.md)).
- The platform administrator belongs to no company: it can only use `/api/v1/admin/**` and `/api/v1/auth/**`, and nobody else can use the former.
- All data is filtered by the `companyId` of the token, never by a client parameter.
- CORS restricted to the configured origins; Swagger disabled by default in production.

## Persistence

- Hibernate creates and updates the schema from the JPA entities (`ddl-auto=update`); unique constraints and indexes are declared with `@Table`.
- Optimistic locking with `@Version` on the aggregates.
- Kilograms and amounts are `NUMERIC(14,2)`, prices per kilogram `NUMERIC(12,4)`.

## Observability

- `GET /actuator/health` with `liveness` and `readiness` probes (the Docker `HEALTHCHECK` uses readiness).
- `GET /actuator/info` with the name and version.
