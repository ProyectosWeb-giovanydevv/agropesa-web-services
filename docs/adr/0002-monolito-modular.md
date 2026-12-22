# 0002. Modular monolith instead of microservices

- Status: Accepted
- Date: 2026-12-04

## Context

The system is used by a family fruit buying business with one administrator. The infrastructure budget is low (a small VPS) and a single person maintains it. Even so, the domain has clearly distinct parts (purchases, sales, factory, prices, reports), and the business wants to grow into more fruits.

## Decision

A **modular monolith**: a single deployment and a single database, with one package per bounded context (`accounts`, `partners`, `catalog`, `purchases`, `sales`, `inventory`, `reports`) and a `shared` kernel. Modules do not call each other's internal classes (see ADR 0004).

## Alternatives considered

- **Microservices**: real isolation, but they require several deployments, networking, eventual consistency and distributed observability. Too costly for the size of the business.
- **Layered monolith without modules**: quick at first, but the purchase, sale and factory rules would end up mixed together.

## Consequences

- A single Docker image and simple local transactions.
- The boundaries between modules exist only in the code and must be respected through discipline (pull request reviews). If a module ever needs to scale separately, its ports are already defined and it can be extracted.
- Each table belongs to a single module.
