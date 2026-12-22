# 0012. Money and kilograms as value objects with BigDecimal

- Status: Accepted
- Date: 2026-12-04

## Context

A rounding error in a farmer's settlement is real money. With `double`, `0.1 + 0.2` is not `0.3`.

## Decision

- `Kilograms` (2 decimals, never negative, with a reasonable maximum), `Money` (soles, 2 decimals, `HALF_UP`) and `PricePerKg` (4 decimals) are immutable value objects on top of `BigDecimal`.
- `PricePerKg.times(Kilograms)` returns `Money`: the multiplication lives in a single place.

## Consequences

- Totals match on screen, in PDF and in Excel.
- The rules (no negative values) are validated only once, when the value is created.
