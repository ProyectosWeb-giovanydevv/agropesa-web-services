# AgroPesa API

> Backend para llevar las cuentas de un negocio de acopio de maracuyá (y, más adelante, de cualquier fruta): compras a agricultores con pesaje por pesa, ventas a compradores, venta de la pasa a fábrica con control de merma, precios con historial y reportes en PDF y Excel.

![Java](https://img.shields.io/badge/Java-25-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1-6DB33F)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-17-336791)
![Arquitectura](https://img.shields.io/badge/arquitectura-monolito%20modular-4B1D52)
![Licencia](https://img.shields.io/badge/licencia-MIT-F6C324)

## El problema

En el acopio de maracuyá cada compra se pesa en varias pesas (cajas o jabas), en dos calidades con precios distintos: **Primera** y **Pasa** (la fruta que va a fábrica). La Primera se vende a compradores; la pasa se junta durante la semana y el sábado se vuelve a pesar y se vende a la fábrica. Entre la pesa de compra y la de venta se pierde peso (**merma**), y sin registro nadie sabe cuánto se perdió, ni cuánto se le debe a cada agricultor, ni quién es el mejor proveedor de la temporada.

AgroPesa resuelve eso:

| Necesidad | Cómo la cubre |
|---|---|
| Registrar una compra pesa por pesa | Compra con bloques por calidad, pesas con kg, envases y caja/jaba, totales automáticos |
| Precio del día | Precios por calidad con historial y gráfico; se prellenan en la compra y se pueden cambiar |
| Pagarle al agricultor con respaldo | Liquidación en PDF/Excel con todas las pesas, totales y el logo de la empresa |
| Vender la Primera | Venta a comprador con kg y precio del día (pesas opcionales) |
| Saber cuánto se perdió en la pasa | Cada compra deja un lote de pasa; la venta a fábrica liquida lotes y calcula merma (kg y %) y días desde el primer recojo |
| Ver el negocio de un vistazo | Inicio con precio del día y tendencia, resumen del día y del mes, stock y accesos directos |
| Llevar las cuentas | Reportes de compras, ventas, fábrica y merma, ranking de proveedores y resumen general |

## Stack

- **Java 25** y **Spring Boot 4.1** (Web MVC, Data JPA, Validation, Security, OAuth2 Resource Server, Actuator)
- **PostgreSQL 17** en desarrollo y producción, **H2** (modo PostgreSQL) solo para los tests, tablas creadas por **Hibernate** (`ddl-auto`)
- **JWT** propio (HS256) y **inicio de sesión con Google** (verificación del ID token contra las JWKS de Google)
- **OpenPDF** y **Apache POI** para reportes PDF y Excel
- **springdoc-openapi** (Swagger UI)
- **Docker**, **docker compose** y **GitHub Actions** (CI con tests en H2 y en PostgreSQL, imagen en GHCR al publicar un tag)

## Arquitectura en una imagen

Monolito modular con un módulo por contexto delimitado; cada módulo sigue Clean Architecture (dominio → aplicación → infraestructura) y se comunica con los demás solo por puertos y capas anticorrupción.

```
pe.agropesa
├── shared       Núcleo compartido: Kilograms, Money, PricePerKg, errores, seguridad, reloj (America/Lima)
├── accounts     Empresa (RUC, logo), cuenta del administrador, login con correo y con Google
├── partners     Proveedores (agricultores), compradores y fábricas
├── catalog      Productos (maracuyá…), calidades y precios de compra con historial
├── purchases    Compra → líneas por calidad → pesas; cada línea de pasa es un lote
├── sales        Ventas a compradores y a fábrica (liquidación de lotes y merma)
├── inventory    Stock por calidad y merma manual
└── reports      Inicio (dashboard) y reportes PDF / Excel / JSON
```

El código está en inglés; todo lo que ve el usuario (errores, reportes, PDF y Excel) está en español ([ADR 0013](docs/adr/0013-codigo-en-ingles-interfaz-en-espanol.md)).

Más detalle en [docs/architecture.md](docs/architecture.md), las decisiones en [docs/adr](docs/adr), los diagramas UML en [docs/uml](docs/uml) y el modelo C4 en [docs/c4/workspace.dsl](docs/c4/workspace.dsl).

### Patrones usados

| Patrón | Dónde |
|---|---|
| Agregado, Entidad, Objeto de valor (DDD) | `Purchase`/`PurchaseLine`, `Sale`, `Partner`, `Company`; `Kilograms`, `Money`, `Ruc`, `Weighing`… |
| Evento de dominio + Observer | `CompanyRegistered` → el catálogo crea Maracuyá con Primera y Fábrica |
| Puertos y adaptadores (Hexagonal) | `PurchaseRepository` en dominio, `PurchaseRepositoryAdapter` en infraestructura |
| Capa anticorrupción (ACL) | `GoogleIdentityAcl`, `PurchasesAcl`, `SalesAcl`, `InventoryAcl` |
| Open Host Service | `CatalogQueries`, `PartnerService.info()` |
| Repository + Data Mapper | Entidades JPA separadas del modelo de dominio |
| Factory Method | `Purchase.register(...)`, `Sale.register(...)`, `Ruc.optional(...)` |
| Strategy + Factory | `ReportExporter` con `PdfReportExporter` y `ExcelReportExporter`, elegidos por `ReportExporters` |
| Builder | `SectionBuilder` para armar reportes |
| Template Method | `PartnerController`, `SaleController` |
| Specification | Filtros de compras y ventas con `Specification` de JPA |
| Money | `Money` y `PricePerKg` con `BigDecimal` y redondeo explícito |

## Empezar

### Requisitos

- JDK 25 (o solo Docker)
- Maven no hace falta: el proyecto trae el wrapper `mvnw`

### Configuración por entorno

En `src/main/resources` hay tres archivos:

| Archivo | Cuándo se usa |
|---|---|
| `application.properties` | Siempre. Configuración común y elige el entorno con `SPRING_PROFILES_ACTIVE` (por defecto `dev`) |
| `application-dev.properties` | Desarrollo en tu PC: PostgreSQL local, Swagger activo, logs detallados |
| `application-prod.properties` | Producción: todo sale de variables de entorno; si falta una obligatoria, no arranca |

Las tablas las crea Hibernate a partir de las entidades JPA (`spring.jpa.hibernate.ddl-auto=update` en dev y prod): la primera vez crea todo y en los siguientes arranques solo agrega lo que falte, sin borrar datos. Los tests usan `create-drop`.

### En desarrollo con IntelliJ IDEA

1. Instala PostgreSQL. No necesitas crear la base: si `agropesa` no existe, la app la crea al arrancar (`app.database.create-if-missing=true`).
2. Abre `Run > Edit Configurations…`, elige la configuración de `AgroPesaApplication` y en **Environment variables** pon:

   ```
   SPRING_PROFILES_ACTIVE=dev;DB_URL=jdbc:postgresql://localhost:5432/agropesa;DB_USERNAME=postgres;DB_PASSWORD=tu-clave
   ```

   Si tu usuario y clave son `postgres`/`postgres`, no necesitas ponerlas: son los valores por defecto de `application-dev.properties`.
3. Ejecuta `AgroPesaApplication`. Hibernate crea las tablas la primera vez.

Desde la terminal: `./mvnw spring-boot:run` (Windows: `mvnw.cmd spring-boot:run`).

- API: http://localhost:8080/api/v1
- Swagger UI: http://localhost:8080/swagger-ui.html
- Salud: http://localhost:8080/actuator/health

### En producción con Docker

```bash
cp .env.example .env            # y cambia DB_PASSWORD y JWT_SECRET
docker compose up -d --build
```

`docker compose` arranca la API con `SPRING_PROFILES_ACTIVE=prod` y le pasa las variables del archivo `.env`.

### Variables de entorno

| Variable | Para qué | dev | prod |
|---|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `dev` o `prod` | `dev` | `prod` |
| `DB_URL` | URL JDBC de PostgreSQL | `jdbc:postgresql://localhost:5432/agropesa` | obligatoria |
| `DB_USERNAME`, `DB_PASSWORD` | Usuario y clave de PostgreSQL | `postgres` / `postgres` | obligatorias |
| `JWT_SECRET` | Firma de los tokens, mínimo 32 caracteres | uno de desarrollo | obligatoria |
| `CORS_ALLOWED_ORIGINS` | Orígenes del frontend, separados por coma | `http://localhost:4200` | obligatoria |
| `GOOGLE_CLIENT_ID` | Client ID de Google; vacío desactiva el login con Google | vacío | vacío |
| `CREATE_DATABASE` | Crea la base si no existe | siempre activo | `true` |
| `TOKEN_DURATION` | Duración del token | `12h` | `12h` |
| `SWAGGER_ENABLED` | Muestra Swagger | siempre activo | `false` |
| `PORT` | Puerto HTTP | `8080` | `8080` |

### Tests

```bash
./mvnw verify
```

Incluye pruebas de objetos de valor y agregados, y un flujo completo por la API (registro → compra → venta → venta a fábrica con merma → reportes PDF y Excel). En CI se corren también contra PostgreSQL.

## API

El contrato completo, con ejemplos y códigos de error, está en [docs/API.md](docs/API.md). La especificación OpenAPI generada está en [docs/openapi.json](docs/openapi.json).

Los errores siguen RFC 9457 (`application/problem+json`) con un campo `code` estable en inglés (por ejemplo `INSUFFICIENT_STOCK`, `RUC_ALREADY_REGISTERED`, `LOT_ALREADY_SOLD`) y el mensaje en español en `detail` para que el frontend muestre mensajes claros.

## Reglas de negocio destacadas

- El RUC es opcional, pero si se ingresa debe ser válido (11 dígitos, prefijo de contribuyente y dígito verificador de SUNAT) y no puede repetirse.
- No hay kilos ni precios negativos; un pesaje tiene al menos un envase.
- Una compra siempre ofrece los bloques Primera y Pasa; los bloques sin pesas se ignoran.
- Nada se borra: compras y ventas se **anulan** con motivo, para no perder trazabilidad.
- No se puede anular ni corregir una compra cuya pasa ya se vendió a fábrica.
- No se vende más de lo que hay en stock (configurable con `app.inventory.allow-negative-stock`).
- Todo se separa por empresa (multiempresa por el claim `companyId` del token).
- Las fechas se manejan en hora de Perú (`America/Lima`).

## Despliegue

Recomendado: un VPS pequeño (2 GB de RAM) con `docker compose`, el frontend servido por Nginx y HTTPS con Let's Encrypt (Caddy o Traefik lo hacen solos). Alternativas sin servidor propio: Railway o Render con su PostgreSQL administrado. Al publicar un tag `vX.Y.Z`, GitHub Actions construye la imagen y la sube a `ghcr.io`.

No olvides programar respaldos de PostgreSQL (`pg_dump` diario fuera del servidor).

## Documentación

- [Arquitectura](docs/architecture.md)
- [Decisiones de arquitectura (ADR)](docs/adr)
- [Diagramas UML (PlantUML)](docs/uml)
- [Modelo C4 (Structurizr DSL)](docs/c4/workspace.dsl)
- [Contrato de la API](docs/API.md)
- [Cómo contribuir](CONTRIBUTING.md)
- [Historial de cambios](CHANGELOG.md)
- [Seguridad](SECURITY.md)

## Licencia

[MIT](LICENSE)
