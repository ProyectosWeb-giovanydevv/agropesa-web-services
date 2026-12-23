# 0010. Data separated by company from the first version

- Status: Accepted
- Date: 2026-12-04

## Context

Today there is a single business, but the system could be offered to other fruit buyers.

## Decision

All business data belongs to a company through `company_id`. The company is always taken from the `companyId` claim of the token (`CurrentUser`), never from a client parameter.

## Consequences

- Adding another company does not require migrating data.
- Every query filters by company; the tests verify the isolation.
