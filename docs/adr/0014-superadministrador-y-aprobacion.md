# 0014. Platform administrator and approval of companies

- Status: Accepted
- Date: 2026-12-24

## Context

AgroPesa is offered as a service to several businesses. Its owner needs to decide who may use it, and to block a company that stops paying. [ADR 0006](0006-autenticacion-jwt-y-google.md) accepted that tokens could not be revoked before they expire.

## Decision

- Every company has a status: `PENDING`, `ACTIVE`, `SUSPENDED` or `REJECTED`. A sign-up creates it as `PENDING`, without a session.
- A `PLATFORM_ADMIN` account manages the companies through `/api/v1/admin`. It is created on startup from environment variables, never through the API.
- That account belongs to no company. The domain has a `null` company; the `account.company_id` column, which is `NOT NULL` in the existing databases, stores the nil UUID.
- A security filter checks the state of the user and the company in the database on every request, with one query.
- The new columns are nullable. Rows from version 1.0 are read as active, so no migration is needed.

## Alternatives considered

- **Status inside the token**: no query, but a suspension would take up to 12 hours.
- **Cache of the status**: unnecessary for the current load, and it would delay the block.
- **Separate table and sign-in for the administrator**: more isolation, but it duplicates authentication.

## Consequences

- Suspending and deactivating take effect on the next request, at the cost of one primary key query per request.
- Without `PLATFORM_ADMIN_EMAIL` and `PLATFORM_ADMIN_PASSWORD`, nobody can approve new companies.
- An email used by a company cannot be the platform administrator.
