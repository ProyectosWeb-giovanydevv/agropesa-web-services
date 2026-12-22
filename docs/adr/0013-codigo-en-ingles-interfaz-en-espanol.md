# 0013. Code in English, user interface in Spanish

- Status: Accepted
- Date: 2026-12-04

## Context

The project aims for professional code that any developer can read and that uses the standard vocabulary of its libraries
and of the industry. The users of the system, however, work in a fruit buying business in Peru, and everything they read
must be in Spanish.

## Decision

- All the code is in English: the `pe.agropesa` package, classes, methods, variables, comments and Javadoc, API paths and
  JSON fields, error codes, tables and columns, environment variables and the keys of `application*.properties`. The
  project documentation is in English too.
- Everything the user sees is in Spanish: the `detail` of the errors, the text of the JSON, PDF and Excel reports, and the
  frontend interface.
- Vocabulary agreed with the frontend, with the Spanish business term in parentheses: `purchase` (compra), `sale` (venta),
  `grade` (calidad), `weighing` (pesa), `kilograms` (kilos), `pricePerKg` (precio por kg), `containerType` `BOX`/`CRATE`
  (caja/jaba), `factoryDestination` (pasa), `lot` (lote), `shrinkage` (merma), `carryOver` (sobrante),
  `cancel`/`CANCELLED` (anular), `supplier`/`buyer`/`factory` (proveedor/comprador/fábrica).

## Alternatives considered

- **Code in Spanish**: closer to the business, but it mixes languages with Spring and Java and is harder to read for other
  developers.
- **Internationalization (i18n) from the start**: left for later. User-facing text is concentrated in the domain exceptions
  and in `ReportService`, which makes it easier to move it to `messages.properties` when needed.

## Consequences

- The API and the frontend share a single English vocabulary.
- Developers need the vocabulary above to relate the code to the terms used by the business.
