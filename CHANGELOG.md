# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.1.0] - 2026-12-24

The owner of the platform now approves and manages the client companies.

### Added

- Platform administrator (`PLATFORM_ADMIN`), created on startup from `PLATFORM_ADMIN_EMAIL` and `PLATFORM_ADMIN_PASSWORD`. It belongs to no company and can only use the administration endpoints.
- Company status (`PENDING`, `ACTIVE`, `SUSPENDED`, `REJECTED`) with its reason and dates.
- Administration API under `/api/v1/admin`: summary; search, approve, reject, suspend and reactivate companies; list, create, activate and deactivate their users, and reset their passwords with a temporary one that is shown only once.
- `PATCH /auth/me/password` to change the own password. A temporary password must be changed before using the rest of the API (`PASSWORD_CHANGE_REQUIRED`).
- Acceptance of the terms and the privacy policy when creating an account (`acceptTerms`), stored with its version and time. The version is set in `app.legal.terms-version`.
- `role`, `mustChangePassword` and `termsVersion` in the user, and `status` in the company, in every session response.

### Changed

- **New companies wait for approval.** `POST /auth/register`, and `POST /auth/google` the first time, create the company as `PENDING` and return `token: null`.
- `POST /auth/register` requires `acceptTerms: true` (422 `TERMS_NOT_ACCEPTED`), and so does `POST /auth/google` when it creates an account.
- Signing in answers 403 with `COMPANY_PENDING`, `COMPANY_SUSPENDED`, `COMPANY_REJECTED` or `USER_INACTIVE` when the user may not work.
- Every request checks the user and the company in the database, so a suspension or a deactivation also stops the tokens already issued.
- Companies and users created before this version stay active and need no action. The new columns are added on startup.

### Documentation

- Administration section in the API contract, new variables in the deployment guide and ADR 0014.

## [1.0.1] - 2026-12-24

### Added

- Test that covers CORS with several origins, the `Authorization` header and every HTTP method used by the API.

### Changed

- The production deployment runs only the database, the backend, Caddy and the backups on the VM. The frontend is served from Cloudflare Pages.
- Caddy proxies directly to the backend.
- `CORS_ALLOWED_ORIGINS` is required in the production Docker Compose file. It no longer defaults to `https://DOMAIN`.

### Documentation

- Deployment guide, README and C4 model updated for the new deployment.

## [1.0.0] - 2026-12-22

First release of the AgroPesa API, the backend for a passion fruit buying business: purchases from farmers with individual weighings, sales to buyers, factory sales with shrinkage control, price history and reports.

### Added

#### Accounts and company

- Sign-up that creates the administrator account and its company in one step, with an optional RUC (Peruvian taxpayer number) validated by length, prefix and SUNAT check digit.
- Sign-in with email and password, and with Google. The first Google sign-in creates a company whose profile the user completes later; a verified Google email that matches an existing account is linked to it.
- Company profile (name, RUC, phone and address) and logo upload (PNG or JPG, up to 1 MB), both printed on the reports.
- Data isolation per company: every account only sees the records of its own company.

#### Suppliers, buyers and factories

- Suppliers (farmers), buyers and factories with document, phone, address and notes, plus search by name or document.
- Deactivation and reactivation instead of deletion, so the history is always kept.

#### Products, grades and prices

- Editable products and grades. Every new company starts with passion fruit (`Maracuyá`) and two grades: first grade (`Primera`), sold to buyers, and factory grade (`Fábrica`), sold to factories.
- Purchase prices per grade with an effective date, full history and correction of mistyped prices.

#### Purchases

- Purchases with one line per grade and any number of weighings per line, each with its kilograms, container count and container type (`BOX` or `CRATE`). The server calculates every total.
- Price per line taken from the price in force, or typed for that purchase.
- Optional `dateTime` (Lima time) when registering or correcting a purchase. Without it, the current time is used when registering and the stored one is kept when correcting. Future dates are rejected with `FUTURE_DATE`.
- Correction, and cancellation with a reason. A purchase whose factory fruit has already been sold can be neither corrected nor cancelled.
- Purchase receipt with every weighing, as PDF, Excel or JSON.

#### Sales to buyers

- Sales with the price agreed with the buyer and either a total weight or separate weighings.
- Stock check that prevents selling more than what is available (configurable).
- Optional `dateTime` with the same rules as purchases, correction, and cancellation with a reason.

#### Factory sales and shrinkage

- Pending factory fruit: the lots bought and not sold yet, with total kilograms, cost and days in stock.
- Factory sales that settle the chosen lots, or every pending lot, and calculate the shrinkage in kilograms and as a percentage, the average days in stock and the days since the first pickup.
- Carry-over for the next delivery (`carriedOverKilograms`): fruit that is not delivered is not counted as shrinkage and becomes a pending lot that a later sale can settle.
- Comparison endpoint that shows stored against sold kilograms, shrinkage, cost and result before saving the sale.
- Optional `dateTime`, correction, and cancellation with a reason, which returns the lots to pending. A sale whose carry-over has already been sold can be neither corrected nor cancelled.

#### Inventory

- Stock per grade, always calculated from purchases, sales, settled lots and shrinkage.
- Manual shrinkage with a reason for damaged or discarded fruit, which can be cancelled.

#### Dashboard and reports

- Dashboard in a single request: current prices with their trend, totals for the day and the month, stock, pending factory fruit, latest purchase and sale, 30-day series and top suppliers of the month.
- Reports as JSON, PDF and Excel with the company letterhead: farmer settlement, purchases, sales, factory and shrinkage, ranking, and general summary.
- Report filters by supplier, buyer or factory, grade and container type, depending on the report, over date ranges of up to 400 days.

#### API

- Versioned REST API under `/api/v1`, with paginated lists and filters.
- Errors in the RFC 9457 format (`application/problem+json`) with a stable `code`, a user-facing `detail` message in Spanish and, for validation errors, a `fields` map.
- OpenAPI specification and Swagger UI.
- Health and info endpoints, with liveness and readiness probes.

#### Platform

- Java 25 and Spring Boot 4.1, organized as a modular monolith with Clean Architecture.
- PostgreSQL 17, with the database created automatically on startup when it does not exist and the tables managed by Hibernate.
- `dev` and `prod` profiles. Production is configured through environment variables and does not start if a required one is missing.
- Multi-stage Dockerfile and `docker-compose.yml` with PostgreSQL.
- GitHub Actions workflows that run the tests on H2 and PostgreSQL, build the Docker image, and publish it to GitHub Container Registry when a version tag is pushed.
- Documentation: README, API contract, architecture overview, architecture decision records, UML diagrams and C4 model.

### Security

- Stateless authentication with signed JWTs (HS256) that expire after 12 hours by default.
- Passwords hashed with BCrypt (cost 12).
- Google ID tokens verified by signature, issuer, audience and expiration.
- CORS restricted to the configured origins, and Swagger UI disabled by default in production.
- Error responses that never expose stack traces.

[1.1.0]: https://github.com/ProyectosWeb-giovanydevv/agropesa-web-services/compare/v1.0.1...v1.1.0
[1.0.1]: https://github.com/ProyectosWeb-giovanydevv/agropesa-web-services/compare/v1.0.0...v1.0.1
[1.0.0]: https://github.com/ProyectosWeb-giovanydevv/agropesa-web-services/releases/tag/v1.0.0
