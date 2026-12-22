# 0007. Cancel records instead of deleting them

- Status: Accepted
- Date: 2026-12-04

## Context

Purchases and sales are the basis for paying farmers and charging buyers. Deleting a purchase breaks the numbering, the traceability of the shrinkage and the reports that were already delivered.

## Decision

- Purchases and sales are **cancelled** with a reason and a date (`status = CANCELLED`); they are not deleted.
- Suppliers, buyers and factories are **deactivated** and can be reactivated.
- Reports and stock ignore cancelled records.
- A purchase whose factory fruit has already been sold can be neither corrected nor cancelled (`LOT_ALREADY_SOLD`); the factory sale must be cancelled first.

## Consequences

- The numbering is sequential and has no gaps.
- The database grows slightly more, with no real impact at this volume.
