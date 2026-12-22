# 0005. PostgreSQL with tables created by Hibernate, H2 for tests only

- Status: Accepted
- Date: 2026-12-04

## Context

The data is relational (purchases with lines and weighings, sales with lots) and the amounts must be exact. The project needs a free, reliable database engine that is easy to host. The database should create itself, both on a developer's computer and when deploying (Render, VPS), without separate scripts.

## Decision

- **PostgreSQL 17** in development (`dev` profile) and production (`prod` profile).
- **Hibernate** creates the schema from the JPA entities with `spring.jpa.hibernate.ddl-auto=update`: the first start creates every table, and later starts only add what is missing, without deleting data.
- The application creates the database itself on startup if it does not exist (`app.database.create-if-missing`).
- Unique constraints (RUC, email, purchase and sale number per company) and indexes are declared in the `@Table` annotation of each entity.
- **H2 in PostgreSQL mode** in the tests only, with `create-drop`.
- Settings in `application.properties`, `application-dev.properties` and `application-prod.properties`; credentials in environment variables.
- CI runs the tests against H2 and against a real PostgreSQL server.

## Alternatives considered

- **Flyway or Liquibase**: they version every change with SQL scripts and allow columns to be renamed or deleted in a controlled way. Discarded for now so that the schema comes directly from the entities. If delicate schema changes on real data are needed later, Flyway can be adopted starting from the current schema (`baselineOnMigrate`).
- **MongoDB**: the data is not a set of isolated documents, but relationships with totals that must add up.

## Consequences

- There are no SQL files to maintain; the JPA entities are the only source of the schema.
- `update` does not delete or rename columns: a rename leaves the old column behind, and it must be removed by hand.
- Never use `create` or `create-drop` outside the tests.
- Backups (`pg_dump`) must be scheduled.
