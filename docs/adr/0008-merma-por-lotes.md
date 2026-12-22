# 0008. Track factory fruit by lots to measure shrinkage

- Status: Accepted
- Date: 2026-12-04

## Context

Factory fruit (second grade, known as *pasa*) is purchased during the week and sold to the factory on Saturdays, after being weighed again. The difference is the shrinkage. The business wants to know how much was lost and how many days the fruit was stored.

## Decision

- Each purchase line of a grade with `factoryDestination = true` is a **lot**.
- A factory sale states which lots it settles (or all the pending ones) and the kilograms of the new weighing.
- Fruit that is not delivered can be **carried over** to the next delivery: it becomes a pending lot again, at its proportional cost, and is not counted as shrinkage.
- The `Sale` aggregate calculates the shrinkage (`lot kilograms − kilograms sold − kilograms carried over`), its percentage, and the days in stock (since the first pickup and on average).
- Losses outside factory sales can be recorded as manual shrinkage in the inventory.

## Alternatives considered

- **Aggregate stock without lots**: simpler, but it cannot tell which purchases the shrinkage came from or how many days the fruit was stored.

## Consequences

- The factory report shows the shrinkage of each sale, and the general summary shows it week by week.
- A lot can only be sold once.
- A sale whose carry-over has already been sold can be neither corrected nor cancelled (`CARRY_OVER_ALREADY_SOLD`).
