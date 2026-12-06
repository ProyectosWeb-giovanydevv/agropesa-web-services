# Arquitectura

AgroPesa es un **monolito modular**: un solo despliegue (una imagen Docker, una base PostgreSQL) dividido en módulos que corresponden a los **contextos delimitados** del negocio. Cada módulo sigue **Clean Architecture** y se comunica con los demás solo por contratos explícitos.

## Contextos delimitados

| Módulo | Responsabilidad | Agregados y objetos de valor | Publica para otros |
|---|---|---|---|
| `accounts` | Empresa, administrador y autenticación | `Company`, `Account`; `Ruc`, `Email`, `Logo` | Evento `CompanyRegistered`, membrete para reportes |
| `partners` | Proveedores, compradores y fábricas | `Partner` (`PartnerType`) | `PartnerService.info/infos` (Open Host Service) |
| `catalog` | Productos, calidades y precios de compra | `Product`, `Grade`, `PurchasePrice` | `CatalogQueries` (Open Host Service) |
| `purchases` | Compras pesa por pesa y lotes de pasa | `Purchase` → `PurchaseLine` → `Weighing`; `GradeRef` | Kilos comprados y lotes de fábrica (vía ACL) |
| `sales` | Ventas a compradores y a fábrica, merma | `Sale`; `SaleWeighing`, `SettledLot`, `SoldGrade` | Kilos vendidos y lotes liquidados (vía ACL) |
| `inventory` | Stock por calidad y merma manual | `ManualShrinkage` | Stock disponible |
| `reports` | Inicio y reportes PDF, Excel y JSON | `ReportDocument` (modelo de lectura) | — |
| `shared` | Núcleo compartido | `Kilograms`, `Money`, `PricePerKg`, `ContainerType`, excepciones | — |

## Mapa de contextos

```
            CompanyRegistered (evento)
 accounts ───────────────────────────────▶ catalog
    │ membrete                                │ CatalogQueries (OHS)
    ▼                                         ▼
 reports ◀───── ACL ──── purchases ◀── puerto ┘
    ▲                    ▲   │ SettledLots (puerto)
    │                    │   ▼
    ├──── ACL ──────── sales ── Stock (puerto) ────────────▶ inventory
    │                    ▲                                        │
    └──── ACL ───────────┴──────────── partners (OHS) ◀───────────┘
```

- **Cliente–proveedor con ACL**: cuando `sales` necesita saber si hay stock, define el puerto `SalePorts.Stock` en su capa de aplicación y la infraestructura lo implementa llamando a `inventory`. El modelo de `inventory` nunca entra al dominio de `sales`.
- **Open Host Service**: `catalog` y `partners` exponen consultas estables (`CatalogQueries`, `PartnerService.info`) con DTO propios.
- **Evento de dominio**: al registrar una empresa, `accounts` publica `CompanyRegistered` y `catalog` crea Maracuyá con las calidades Primera y Fábrica. `accounts` no sabe nada del catálogo.
- **ACL externa**: `GoogleIdentityAcl` traduce el ID token de Google a `ExternalIdentity`, un concepto del dominio.

## Capas dentro de cada módulo

```
modulo
├── domain           Agregados, objetos de valor, reglas, puertos de repositorio. Java puro.
├── application      Casos de uso (servicios), DTO, comandos y puertos hacia otros módulos.
└── infrastructure
    ├── persistence  Entidades JPA, Spring Data, adaptadores de repositorio (Data Mapper)
    ├── web          Controladores REST
    └── acl          Adaptadores hacia otros módulos o servicios externos
```

Regla de dependencia: `infrastructure → application → domain`. El dominio no importa Spring ni JPA.

## Flujo de una compra

1. `PurchaseController` recibe `PurchaseCommand` (proveedor, producto, líneas por calidad con pesas).
2. `PurchaseService` verifica con los puertos que el proveedor esté activo y obtiene la calidad y el precio vigente desde el catálogo (si no se envió precio).
3. `Purchase.register(...)` valida las reglas (al menos una línea con pesas, kilos positivos, envases ≥ 1) y calcula totales.
4. `PurchaseRepository` (adaptador JPA) guarda el agregado completo.
5. Cada línea de una calidad con `factoryDestination = true` queda como **lote de pasa** pendiente.

## Flujo de la venta a fábrica

1. `GET /api/v1/factory/pending` lista los lotes de pasa sin vender.
2. `POST /api/v1/factory/sales` con los lotes elegidos (o `settleAllPending`) y los kilos de la nueva pesada.
3. `Sale` calcula la **merma** (kilos comprados de los lotes − kilos vendidos), el porcentaje y los días desde el primer recojo.
4. Desde ese momento, las compras de esos lotes ya no se pueden corregir ni anular (`LOT_ALREADY_SOLD`).

## Seguridad

- Contraseñas con BCrypt (costo 12).
- Token JWT HS256 de 12 horas, emitido por la propia API, con el claim `companyId`.
- Login con Google: el frontend obtiene el ID token, la API lo verifica contra las JWKS de Google (emisor y audiencia).
- Todos los datos se filtran por `companyId`, nunca por un parámetro del cliente.
- CORS limitado a los orígenes configurados; Swagger apagado en producción por defecto.

## Persistencia

- Hibernate crea y actualiza el esquema a partir de las entidades JPA (`ddl-auto=update`); las restricciones únicas e índices se declaran con `@Table`.
- Bloqueo optimista con `@Version` en los agregados.
- Kilos y montos `NUMERIC(14,2)`, precios por kilo `NUMERIC(12,4)`.

## Observabilidad

- `GET /actuator/health` con sondas `liveness` y `readiness` (usadas por el `HEALTHCHECK` de Docker).
- `GET /actuator/info` con nombre y versión.
