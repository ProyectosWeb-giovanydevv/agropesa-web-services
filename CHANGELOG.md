# Changelog

Todos los cambios importantes de este proyecto se registran aquí.

El formato sigue [Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/) y el proyecto usa [Versionado Semántico](https://semver.org/lang/es/).

## [Sin publicar]

### Añadido

- **Compras con fecha y hora editables**: campo opcional `dateTime` (hora de Lima, `yyyy-MM-ddTHH:mm:ss`) en `POST` y `PUT /purchases`. Sin él, al registrar se usa la hora actual y al corregir se conserva la guardada. Una fecha futura responde 422 `FUTURE_DATE`.
- **Sobrante para la próxima entrega en ventas a fábrica**: campo `carriedOverKilograms`. Merma = almacenado − vendido − sobrante. El sobrante vuelve a `/factory/pending` como lote con `carryOver: true` y lo puede liquidar la siguiente venta. Una venta cuyo sobrante ya se entregó no se puede corregir ni anular (`CARRY_OVER_ALREADY_SOLD`, `editable: false`).
- Columnas nuevas (nulas, Hibernate las agrega solo): `sale.carried_over_kilograms`, `sale.carried_over_cost`, `sale_lot.carry_over`.

## [1.1.0] - 2026-12-04

### Cambiado

- **Todo el código en inglés** ([ADR 0013](docs/adr/0013-codigo-en-ingles-interfaz-en-espanol.md)): paquete `pe.agropesa`, clases, métodos, variables, comentarios y Javadoc, rutas y campos JSON, enums, códigos de error, tablas y columnas. Lo que ve el usuario (mensajes de error, reportes, PDF y Excel) sigue en español.
- Rutas nuevas: `/purchases`, `/sales`, `/factory/sales`, `/factory/pending`, `/suppliers`, `/buyers`, `/factories`, `/products`, `/grades`, `/prices`, `/inventory`, `/reports/{type}`, `/company`, `/auth/register`, `/auth/me`. La tabla completa está al final de [docs/API.md](docs/API.md).
- Anular pasa de `PATCH …/anular {motivo}` a `POST …/cancel {reason}`; el estado es `REGISTERED` o `CANCELLED`.
- Los errores traen `code` (antes `codigo`) y `fields` (antes `campos`).
- Variables de entorno: `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `CORS_ALLOWED_ORIGINS`, `SWAGGER_ENABLED`, `PORT`, `CREATE_DATABASE`, `TOKEN_DURATION`. Claves de configuración bajo `app.security.*`, `app.database.*`, `app.inventory.*` y `app.time-zone`.
- Artefacto Maven `pe.agropesa:agropesa-api`; clase principal `AgroPesaApplication`. Los archivos descargados se llaman `agropesa-…pdf` / `.xlsx`.
- Las tablas tienen nombres nuevos (`purchase`, `purchase_line`, `sale`…): una base creada con la 1.0.0 no se reutiliza.
- El diagrama del modelo de datos se genera a partir de las tablas reales que crea Hibernate.

## [1.0.1] - 2026-12-04

### Cambiado

- **Rutas versionadas:** todos los endpoints pasan de `/api/...` a `/api/v1/...` (por ejemplo `/api/v1/compras`).
- La configuración pasa de `application.yml` a `application.properties`, `application-dev.properties` y `application-prod.properties`. Desarrollo usa PostgreSQL local; H2 queda solo para los tests.
- Si la base de datos PostgreSQL no existe, la app la crea al arrancar (hoy `app.database.create-if-missing`); luego Hibernate crea las tablas.
- Se quita Flyway: Hibernate crea y actualiza las tablas (`ddl-auto=update` en dev y prod, `create-drop` en tests). Las restricciones únicas e índices se declaran en las entidades JPA.
- En producción las variables `DB_URL`, `DB_USUARIO`, `DB_CLAVE`, `JWT_SECRETO` y `ORIGENES_CORS` son obligatorias.
- La liquidación del agricultor y el comprobante de compra muestran el cálculo de cada calidad (kilos × precio = importe) y la suma de las calidades en el total de cada compra.

## [1.0.0] - 2026-12-04

Primera versión.

### Agregado

- **Cuentas**: registro de la empresa (nombre, RUC opcional validado con dígito verificador de SUNAT, teléfono, dirección y logo), inicio de sesión con correo y contraseña y con Google, token JWT de 12 horas.
- **Socios**: proveedores (agricultores), compradores y fábricas, con búsqueda, dar de baja y reactivar.
- **Catálogo y precios**: productos y calidades editables (Maracuyá con Primera y Fábrica se crean al registrar la empresa), precios de compra por calidad con historial y corrección.
- **Compras**: registro con bloques por calidad (Primera y Pasa) y pesas con kilos, cantidad de envases y tipo (caja o jaba); totales automáticos, precio prellenado y editable, corrección y anulación con motivo, comprobante de liquidación para el agricultor.
- **Ventas**: ventas a compradores con kilos y precio del día, pesas opcionales, control de stock.
- **Fábrica**: pasa pendiente por lotes, venta a fábrica que liquida lotes, merma en kilos y porcentaje, días desde el primer recojo y comparativa compra contra venta.
- **Inventario**: stock por calidad y merma manual.
- **Inicio**: precio del día con variación porcentual y mini historial, resumen del día y del mes, últimas compra y venta, mejores agricultores del mes.
- **Reportes** en JSON, PDF y Excel con el membrete de la empresa: liquidación de agricultores, compras, ventas, fábrica y merma, ranking de proveedores y resumen general.
- Errores en formato RFC 9457 con campo `codigo`.
- PostgreSQL en producción.
- Dockerfile multietapa, `docker-compose.yml` con PostgreSQL, CI en GitHub Actions (tests en H2 y PostgreSQL, construcción de la imagen) y publicación de la imagen en GHCR al crear un tag.
- Documentación: README, contrato de la API, OpenAPI, ADRs, diagramas UML en PlantUML y modelo C4 en Structurizr DSL.

[1.1.0]: https://github.com/OWNER/agropesa-backend/compare/v1.0.0...v1.1.0
[1.0.0]: https://github.com/OWNER/agropesa-backend/releases/tag/v1.0.0
