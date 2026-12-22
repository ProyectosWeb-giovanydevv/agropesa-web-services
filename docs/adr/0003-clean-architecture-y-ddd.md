# 0003. Clean Architecture and tactical DDD per module

- Status: Accepted
- Date: 2026-12-04

## Context

The business rules are the value of the system: kilograms are never negative, shrinkage is calculated against the purchased lots, a purchase whose factory fruit was sold can no longer be changed, the RUC must be valid. If those rules live in controllers or JPA entities, they get duplicated and break.

## Decision

Each module has three layers:

- `domain`: aggregates (`Purchase`, `Sale`, `Partner`, `Company`…), entities (`PurchaseLine`), value objects (`Kilograms`, `Money`, `Ruc`, `Weighing`…), events and repository ports. Plain Java.
- `application`: use cases, commands, DTOs and ports to other modules.
- `infrastructure`: JPA (entities separate from the domain, Data Mapper pattern), REST and adapters.

Aggregates are created with factory methods (`Purchase.register`) and rebuilt from the database with `restore`.

## Alternatives considered

- **Using JPA entities as the domain model**: less code, but the domain becomes tied to Hibernate (empty constructors, setters, proxies).

## Consequences

- The rules are covered by fast unit tests that do not need Spring.
- There are more classes per aggregate (JPA entity + mapping). That is the price of a clean domain.
