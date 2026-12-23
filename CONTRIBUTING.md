# Contributing

Thank you for helping to improve AgroPesa. These guidelines keep the project consistent.

## Setting up the environment

1. Install JDK 25 (or use Docker).
2. Clone the repository and run `./mvnw verify`. It must end with `BUILD SUCCESS`.
3. Start the API with the `dev` profile and a local PostgreSQL server (see the IntelliJ IDEA section of the README), or with `docker compose up -d --build`. The `agropesa` database is created on startup if it does not exist.

## Branches

- `main` is always ready to deploy.
- Work on a short-lived branch created from `main`: `feat/advance-payments`, `fix/negative-shrinkage`, `docs/report-adr`.
- Open a pull request against `main`. CI must pass before merging.

## Commits

We use [Conventional Commits](https://www.conventionalcommits.org/en/v1.0.0/):

```
feat(purchases): allow weighings in 25 kg crates
fix(sales): exclude cancelled sales from stock
docs(adr): record the decision about reports
test(sales): cover shrinkage with several lots
refactor(shared): extract Money rounding
```

Types: `feat`, `fix`, `docs`, `test`, `refactor`, `perf`, `build`, `ci`, `chore`. The scope is the module (`accounts`, `partners`, `catalog`, `purchases`, `sales`, `inventory`, `reports`, `shared`).

## Architecture rules

- Every module has `domain`, `application` and `infrastructure` layers. The domain does not import Spring, JPA or anything from another module.
- A module never uses the internal classes of another one: it goes through a port in its application layer and an ACL adapter in its infrastructure.
- Business rules live in aggregates and value objects, not in controllers.
- Purchases and sales are never deleted: they are cancelled with a reason.
- Use `Money` or `PricePerKg` for amounts and `Kilograms` for weights, never `double`.
- Read the date and time from the injected `Clock` (Peruvian time), never directly from `LocalDateTime.now()`.

## Database

- Hibernate creates the tables from the JPA entities (`ddl-auto=update`). To change a table, change its `*Jpa` entity.
- `update` adds tables and columns, but it does not delete or rename columns: if you rename a field, the old column remains and must be removed from the database by hand.
- Never use `create` or `create-drop` in dev or prod: they delete the data.
- Write SQL that is compatible with PostgreSQL and with H2 in PostgreSQL mode (the tests use H2). CI tests both.
- Settings go in `application.properties` (shared), `application-dev.properties` and `application-prod.properties`. Never write secrets in these files; use environment variables.

## Tests

- New business rule: add a unit test for the aggregate or value object.
- New or changed endpoint: cover it in `FullApiFlowTest` or in a new API test.
- `./mvnw verify` must pass locally before you open a pull request.

## API and documentation

- If the API changes, update `docs/API.md`, regenerate `docs/openapi.json` (with the application running: `curl localhost:8080/v3/api-docs > docs/openapi.json`) and record the change in `CHANGELOG.md` under **Unreleased**, adding that section if it does not exist.
- If you make an architecture decision, add an ADR to `docs/adr` by copying the template.

## Releasing a version

1. Move the **Unreleased** entries to a new version in `CHANGELOG.md`, and update the version in `pom.xml`, `Dockerfile`, `docker-compose.yml`, the README badge and `docs/API.md`.
2. Create the tag, for example: `git tag v1.0.0 && git push origin v1.0.0`.
3. GitHub Actions publishes the image `ghcr.io/<owner>/<repository>:1.0.0`.

## Language

- **Code and documentation in English**: classes, packages, variables, methods, comments, Javadoc, API paths and fields, tables, columns, environment variables, configuration keys and every document in the repository.
- **User-facing text in Spanish**: error messages (`detail`), and the titles and columns of reports, PDF and Excel files.
- See [ADR 0013](docs/adr/0013-codigo-en-ingles-interfaz-en-espanol.md).
