# Contrato de la API · AgroPesa v1.1.0

Documento para el frontend (Angular). La especificación completa y siempre actualizada está en **Swagger UI**
(`http://localhost:8080/swagger-ui.html`) y en [`openapi.json`](openapi.json), que sirve para generar clientes
TypeScript con `openapi-generator` u `orval`.

> **v1.1.0: todo el código está en inglés** (rutas, campos JSON, enums, códigos de error). Los textos que ve el
> usuario siguen en español: `detail` de los errores, títulos y columnas de los reportes, PDF y Excel.

## Reglas generales

| Tema | Regla |
|---|---|
| Base | `http://localhost:8080/api/v1` (en Docker, el servicio se llama `backend`: `http://backend:8080/api/v1`) |
| Autenticación | `Authorization: Bearer <token>`. El token dura 12 h. Sin token o con token vencido: **401** |
| Formato | JSON UTF-8. Fechas `YYYY-MM-DD`, fecha-hora `YYYY-MM-DDTHH:mm:ss` en hora de Lima (sin zona) |
| Números | Kilos con 2 decimales, soles con 2, precio por kg hasta 4. Llegan como número JSON |
| Ids | UUID en texto |
| Fecha y hora de compras y ventas | **Las pone el servidor** al registrar. El cliente nunca las envía |
| Totales | **Los calcula el servidor** (kilos, importes, merma). El cliente los muestra en vivo pero no los envía |
| Borrado | No existe. Compras, ventas y mermas se **anulan** (`POST …/{id}/cancel`); proveedores, compradores y fábricas se **dan de baja** (`PATCH …/{id}/deactivate`) |
| Multiempresa | Cada cuenta ve solo los datos de su empresa (el id va dentro del token, claim `companyId`) |

### Errores (RFC 9457, `application/problem+json`)

```json
{
  "type": "about:blank",
  "title": "Unprocessable Content",
  "status": 422,
  "detail": "Solo hay 260.00 kg de Primera en inventario",
  "instance": "/api/v1/sales",
  "code": "INSUFFICIENT_STOCK"
}
```

* `detail`: mensaje **en español** listo para mostrar al usuario.
* `code`: estable, en inglés, para la lógica del frontend.
* En 400 por validación llega además `fields`: `{ "lines[0].weighings[0].kilograms": "must be greater than or equal to 0.01" }`.

| HTTP | Cuándo | Ejemplos de `code` |
|---|---|---|
| 400 | JSON mal formado o validación de campos | `INVALID_DATA`, `MALFORMED_REQUEST` |
| 401 | Sin sesión o credenciales malas | `UNAUTHENTICATED`, `INVALID_CREDENTIALS` |
| 404 | No existe o es de otra empresa | `PURCHASE_NOT_FOUND`, `SUPPLIER_NOT_FOUND`, `ROUTE_NOT_FOUND` |
| 409 | Duplicado o editado por otro | `EMAIL_ALREADY_REGISTERED`, `RUC_ALREADY_REGISTERED`, `DUPLICATE_DOCUMENT`, `CONCURRENT_UPDATE` |
| 422 | Regla del negocio | `INSUFFICIENT_STOCK`, `LOT_ALREADY_SOLD`, `PRICE_REQUIRED`, `INACTIVE_SUPPLIER`, `INVALID_RUC` |
| 503 | Integración no configurada | `GOOGLE_NOT_CONFIGURED` |

### Enumeraciones

| Enum | Valores |
|---|---|
| `ContainerType` | `BOX` (caja), `CRATE` (jaba) |
| `RecordStatus` | `REGISTERED`, `CANCELLED` (anulada) |
| `PartnerType` | `SUPPLIER` (proveedor), `BUYER` (comprador), `FACTORY` (fábrica) |
| `DestinationType` (venta) | `BUYER`, `FACTORY` |
| `ReportType` | `FARMER_SETTLEMENT`, `PURCHASES`, `SALES`, `FACTORY_SHRINKAGE`, `RANKING`, `SUMMARY` |
| `Trend` (dashboard) | `UP`, `DOWN`, `SAME`, `NO_DATA` |

> **Las calidades no son un enum.** Son datos del catálogo (`GET /products/{id}/grades`). Al registrarse, cada empresa
> recibe el producto **Maracuyá** con dos calidades: **Primera** (`factoryDestination: false`) y **Fábrica**
> (`factoryDestination: true`, la "pasa"). El usuario puede crear otras. El frontend identifica la pasa por
> `factoryDestination`, nunca por el nombre.

---

## 1. Autenticación y empresa

| Método | Ruta | Descripción |
|---|---|---|
| POST | `/auth/register` | Crea cuenta + empresa. **201** → `Session` |
| POST | `/auth/login` | `{ email, password }` → `Session` |
| POST | `/auth/google` | `{ idToken }` (credential de Google Identity Services) → `Session` |
| GET | `/auth/me` | Sesión actual con token renovado |
| GET / PUT | `/company` | Ver / actualizar `{ companyName, ruc?, phone?, address? }` |
| PUT | `/company/logo` | `multipart/form-data`, campo **`file`** (PNG o JPG, máx. 1 MB). **204** |
| GET | `/company/logo` | Imagen binaria (404 si no hay). Úsala con `fetch` + `URL.createObjectURL` (requiere token) |
| DELETE | `/company/logo` | **204** |

```jsonc
// POST /auth/register
{ "name": "Juan Pérez", "email": "juan@correo.pe", "password": "maracuya2026",
  "companyName": "Acopio Pérez", "ruc": "10467793549", "phone": "987654321", "address": "Chulucanas" }

// Session
{
  "token": "eyJ...", "tokenType": "Bearer", "expiresAt": "2026-12-05T03:01:52Z",
  "user": { "id": "…", "name": "Juan Pérez", "email": "juan@correo.pe", "hasPassword": true, "googleLinked": false },
  "company": { "id": "…", "companyName": "Acopio Pérez", "ruc": "10467793549", "phone": "987654321",
               "address": "Chulucanas", "profileComplete": true, "hasLogo": false }
}
```

* Contraseña: 8 a 100 caracteres, con al menos una letra y un número (`WEAK_PASSWORD`).
* RUC opcional: 11 dígitos, prefijo 10/15/16/17/20 y dígito verificador SUNAT válido. Único entre empresas.
* Primer ingreso con Google: se crea la empresa con `profileComplete: false` y el frontend lleva al usuario a
  completar su perfil (`PUT /company`).

## 2. Proveedores, compradores y fábricas

Los tres recursos tienen **exactamente la misma forma**: `/suppliers`, `/buyers`, `/factories`.

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/{resource}?active=true&q=texto` | `active` vacío = todos; `q` busca por nombre o documento |
| GET | `/{resource}/{id}` | Detalle |
| POST | `/{resource}` | `{ name, document?, phone?, address?, notes? }` **201** |
| PUT | `/{resource}/{id}` | Mismo cuerpo |
| PATCH | `/{resource}/{id}/deactivate` | Dar de baja (deja de aparecer en los selectores) |
| PATCH | `/{resource}/{id}/reactivate` | Volver a activar |

```json
{ "id": "…", "type": "SUPPLIER", "name": "Rosa Quispe", "document": "45678912", "phone": "912345678",
  "address": null, "notes": null, "active": true, "createdAt": "2026-12-04T10:01:53", "deactivatedAt": null }
```

Documento opcional: DNI (8 dígitos), RUC (11) o carné de extranjería (9 a 12 alfanuméricos). No se repite dentro del mismo tipo.

## 3. Catálogo y precios (solo compras)

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/products` | Productos (hoy: Maracuyá) |
| POST / PUT | `/products`, `/products/{id}` | `{ name, active? }` |
| GET | `/products/{productId}/grades` | Calidades ordenadas |
| POST | `/products/{productId}/grades` | `{ name, factoryDestination, sortOrder? }` |
| PUT | `/grades/{id}` | `{ name, factoryDestination, sortOrder, active }` |
| GET | `/products/{productId}/prices` | **Pantalla Precios**: precio vigente hoy por calidad |
| POST | `/grades/{gradeId}/prices` | Nuevo precio `{ pricePerKg, effectiveFrom?, note? }` (por defecto hoy) |
| PUT | `/prices/{priceId}` | Corregir un precio mal digitado |
| GET | `/grades/{gradeId}/prices` | Historial (para la gráfica), del más reciente al más antiguo |

```json
// GET /products/{id}/prices
[ { "grade": { "id": "…", "productId": "…", "name": "Primera", "factoryDestination": false, "active": true, "sortOrder": 1 },
    "pricePerKg": 1.5000, "effectiveFrom": "2026-12-04" },
  { "grade": { "…": "…", "name": "Fábrica", "factoryDestination": true }, "pricePerKg": null, "effectiveFrom": null } ]

// Price (historial)
{ "id": "…", "gradeId": "…", "pricePerKg": 1.5, "effectiveFrom": "2026-12-04", "note": null, "recordedAt": "2026-12-04T07:30:00" }
```

## 4. Compras (con pesajes)

| Método | Ruta | Descripción |
|---|---|---|
| POST | `/purchases` | Registrar. **201** → `Purchase` |
| GET | `/purchases?supplierId&gradeId&containerType&from&to&includeCancelled&page&size` | Lista paginada (`page` desde 0, `size` 1 a 200) |
| GET | `/purchases/{id}` | Detalle con todas las pesas |
| PUT | `/purchases/{id}` | Corregir (mantiene número, fecha y hora). Mismo cuerpo que POST |
| POST | `/purchases/{id}/cancel` | Anular: `{ reason }` |
| GET | `/purchases/{id}/receipt?format=pdf` | Comprobante imprimible con todas las pesas (`pdf`, `xlsx` o `json`) |

**Pantalla Registrar compra.** Un bloque por cada calidad activa (Primera y Pasa). Cada bloque tiene su precio y sus
pesas; cada pesa tiene kilos, cantidad de envases y si es caja o jaba.

```jsonc
// POST /purchases
{
  "supplierId": "…",
  "productId": null,               // opcional: null = Maracuyá
  "notes": "Chacra de arriba",
  "lines": [
    { "gradeId": "<Primera>",
      "pricePerKg": null,          // null = usa el precio vigente de la pantalla Precios
      "weighings": [
        { "kilograms": 100.0, "containerCount": 5, "containerType": "CRATE" },
        { "kilograms": 98.5,  "containerCount": 5, "containerType": "CRATE" },
        { "kilograms": 61.5,  "containerCount": 3, "containerType": "BOX" } ] },
    { "gradeId": "<Fábrica>", "pricePerKg": 0.65,
      "weighings": [ { "kilograms": 200, "containerCount": 10, "containerType": "CRATE" } ] }
  ]
}
```

* Un bloque con `weighings: []` se ignora (por ejemplo, un día sin pasa). Las filas vacías de la pantalla no se envían.
* El número de cada pesa lo asigna el servidor (1, 2, 3… en el orden enviado).
* Sin precio digitado ni precio vigente → 422 `PRICE_REQUIRED`.
* Proveedor dado de baja → 422 `INACTIVE_SUPPLIER`.
* Si la pasa de la compra ya se vendió a una fábrica: `editable: false`, y corregir o anular → 422 `LOT_ALREADY_SOLD`.

```jsonc
// Purchase (respuesta). Cálculo por calidad: kilograms × pricePerKg = subtotal; luego la suma = totalAmount
{
  "id": "…", "number": 1, "dateTime": "2026-12-04T10:01:53",
  "supplier": { "id": "…", "name": "Rosa Quispe", "document": null },
  "productId": "…",
  "lines": [
    { "id": "<lineId = id del lote>", "gradeId": "…", "grade": "Primera", "factoryDestination": false,
      "pricePerKg": 1.5, "kilograms": 260.0, "subtotal": 390.0,
      "boxKilograms": 61.5, "crateKilograms": 198.5, "boxes": 3, "crates": 10,
      "weighings": [ { "number": 1, "kilograms": 100.0, "containerCount": 5, "containerType": "CRATE" } ] }
  ],
  "totalKilograms": 460.0, "totalAmount": 520.0, "weighingCount": 4, "boxes": 3, "crates": 20,
  "notes": null, "status": "REGISTERED", "cancelledAt": null, "cancellationReason": null, "editable": true
}

// Page<T>
{ "content": [ … ], "page": 0, "size": 20, "totalElements": 1, "totalPages": 1 }
```

## 5. Ventas a compradores

| Método | Ruta | Descripción |
|---|---|---|
| POST | `/sales` | Registrar. **201** → `Sale` |
| GET | `/sales?customerId&gradeId&from&to&includeCancelled&page&size` | Lista paginada |
| GET / PUT | `/sales/{id}` | Detalle / corregir |
| POST | `/sales/{id}/cancel` | Anular: `{ reason }` |

```jsonc
// Sin pesas: total directo
{ "customerId": "…", "gradeId": "<Primera>", "pricePerKg": 2.10, "kilograms": 200, "notes": null }

// Con el check "registrar pesas por separado": los kilos son la suma de las pesas
{ "customerId": "…", "gradeId": "<Primera>", "pricePerKg": 2.10,
  "weighings": [ { "kilograms": 150, "containerCount": 7, "containerType": "CRATE" },
                 { "kilograms": 50,  "containerCount": 2, "containerType": "BOX" } ] }
```

* El precio **siempre se digita** (lo pone el comprador).
* No se puede vender más Primera de la que hay → 422 `INSUFFICIENT_STOCK`.
* Una calidad con `factoryDestination: true` no se vende aquí → 422 `GRADE_FACTORY_ONLY`.

## 6. Fábrica (pasa y merma)

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/factory/pending?gradeId` | **Pasa por vender**: lotes guardados y aún no vendidos, total de kg y días |
| POST | `/factory/sales/comparison` | Calcula la comparativa **sin guardar** (mismo cuerpo que registrar) |
| POST | `/factory/sales` | Registrar venta a fábrica **201** → `Sale` |
| GET | `/factory/sales?customerId&gradeId&from&to&…` | Lista paginada |
| GET / PUT | `/factory/sales/{id}` | Detalle / corregir |
| POST | `/factory/sales/{id}/cancel` | Anular: `{ reason }`. Sus lotes vuelven a quedar pendientes |

Un **lote** es la línea de pasa de una compra (`lines[].id` con `factoryDestination: true`).

```jsonc
// POST /factory/sales  (customerId es el id de una FÁBRICA)
{ "customerId": "<fábrica>", "gradeId": "<Fábrica>", "pricePerKg": 0.90, "kilograms": 188,
  "lots": ["<purchaseLineId>", "…"] }
// o, para vender todo lo pendiente:
{ "customerId": "<fábrica>", "gradeId": "<Fábrica>", "pricePerKg": 0.90, "kilograms": 188, "settleAllPending": true }

// GET /factory/pending
{ "lots": [ { "purchaseLineId": "…", "purchaseId": "…", "purchaseNumber": 1, "purchaseDate": "2026-11-30T08:00:00",
              "supplier": { "id": "…", "name": "Rosa Quispe", "document": null },
              "gradeId": "…", "grade": "Fábrica", "kilograms": 200.0, "pricePerKg": 0.65, "cost": 130.0, "daysInStock": 4 } ],
  "totalKilograms": 200.0, "totalCost": 130.0, "firstPickup": "2026-11-30T08:00:00", "daysSinceFirstPickup": 4 }

// POST /factory/sales/comparison   (result = saleAmount − lotCost)
{ "storedKilograms": 200.0, "soldKilograms": 188.0, "shrinkageKilograms": 12.0, "shrinkagePercentage": 6.0,
  "lotCost": 130.0, "saleAmount": 169.2, "result": 39.2,
  "averageDaysInStock": 4.1, "daysSinceFirstPickup": 4, "lotCount": 1 }
```

```jsonc
// Sale (respuesta, igual para /sales y /factory/sales). kilograms × pricePerKg = totalAmount
{ "id": "…", "number": 3, "dateTime": "2026-12-05T10:00:00", "destination": "FACTORY",
  "customer": { "id": "…", "name": "Jugos del Norte SAC", "document": null },
  "productId": "…", "gradeId": "…", "grade": "Fábrica",
  "pricePerKg": 0.9, "kilograms": 188.0, "totalAmount": 169.2, "weighings": [],
  "lots": [ { "purchaseLineId": "…", "purchaseId": "…", "purchaseNumber": 1, "purchaseDate": "…", "kilograms": 200.0 } ],
  "lotKilograms": 200.0, "shrinkageKilograms": 12.0, "shrinkagePercentage": 6.0,
  "averageDaysInStock": 4.1, "daysSinceFirstPickup": 4,
  "notes": null, "status": "REGISTERED", "cancelledAt": null, "cancellationReason": null }
```

## 7. Inventario y merma manual

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/inventory` | Stock por calidad: `purchased`, `sold`, `settledToFactory`, `manualShrinkage`, `available` |
| POST | `/inventory/shrinkage` | `{ gradeId, kilograms, reason }` (fruta malograda, descarte…) **201** |
| GET | `/inventory/shrinkage?from&to` | Lista, del más reciente al más antiguo |
| POST | `/inventory/shrinkage/{id}/cancel` | Anular |

```json
// GET /inventory
[ { "gradeId": "…", "productId": "…", "product": "Maracuyá", "grade": "Primera", "factoryDestination": false,
    "purchased": 260.0, "sold": 200.0, "settledToFactory": 0, "manualShrinkage": 0, "available": 60.0 } ]

// Shrinkage
{ "id": "…", "gradeId": "…", "grade": "Primera", "dateTime": "…", "kilograms": 5.0, "reason": "Fruta malograda", "status": "REGISTERED" }
```

## 8. Inicio (dashboard)

`GET /dashboard` devuelve todo en una llamada:

```jsonc
{
  "generatedAt": "…", "productId": "…", "product": "Maracuyá",
  "dailyPrices": [ { "gradeId": "…", "grade": "Primera", "factoryDestination": false,
      "currentPrice": 1.5, "effectiveFrom": "2026-12-04", "previousPrice": 1.2,
      "changePercentage": 25.0, "trend": "UP",
      "history": [ { "effectiveFrom": "2026-12-01", "pricePerKg": 1.2 }, { "effectiveFrom": "2026-12-04", "pricePerKg": 1.5 } ] } ],
  "today": { "purchases": 1, "purchasedKilograms": 460, "purchaseAmount": 520, "sales": 2, "soldKilograms": 200,
             "salesAmount": 420, "factoryKilograms": 188, "factoryAmount": 169.2, "shrinkageKilograms": 12, "result": 69.2 },
  "month": { "…": "mismos campos que today" },
  "inventory": [ { "…": "igual que GET /inventory" } ],
  "pendingFactoryFruit": { "…": "igual que GET /factory/pending" },
  "lastPurchase": { "…": "Purchase" }, "lastSale": { "…": "Sale" },
  "last30Days": [ { "date": "2026-11-05", "purchasedKilograms": 0, "soldKilograms": 0, "purchaseAmount": 0, "salesAmount": 0 } ],
  "topSuppliersOfMonth": [ { "id": "…", "name": "Rosa Quispe", "purchases": 1, "kilograms": 460, "amount": 520 } ],
  "counters": { "activeSuppliers": 1, "activeBuyers": 1, "activeFactories": 1 }
}
```

`result = salesAmount + factoryAmount − purchaseAmount`. `history` trae hasta 12 puntos para la minigráfica.
`lastPurchase` y `lastSale` pueden ser `null`.

## 9. Reportes

`GET /reports/{type}?from=YYYY-MM-DD&to=YYYY-MM-DD&format=json|pdf|xlsx` (máximo 400 días, `RANGE_TOO_LONG`).

| `type` | Filtros extra | Contenido |
|---|---|---|
| `FARMER_SETTLEMENT` | `supplierId` **obligatorio** | Cada compra con todas sus pesas, el cálculo por calidad (kg × precio = importe) y el total a pagar |
| `PURCHASES` | `supplierId`, `gradeId`, `containerType` | Detalle por línea y resumen por agricultor |
| `SALES` | `buyerId`, `gradeId` | Detalle y resumen por comprador |
| `FACTORY_SHRINKAGE` | `buyerId` (fábrica), `gradeId` | Almacenado vs vendido, merma, % y días; mermas manuales |
| `RANKING` | — | Mejores agricultores (kg, soles, % Primera), compradores y fábricas |
| `SUMMARY` | — | Semana a semana: compras, ventas, fábrica, merma y resultado |

Con `format=json` llega un `ReportDocument` que el frontend dibuja de forma genérica (es lo mismo que sale en PDF y
Excel; los textos vienen en español):

```jsonc
{ "type": "PURCHASES", "title": "Reporte de compras", "subtitle": "Todos los registros del periodo",
  "from": "2026-12-01", "to": "2026-12-07", "generatedAt": "…",
  "company": { "name": "Acopio Pérez", "ruc": null, "phone": "987654321", "address": null },
  "indicators": [ { "label": "Total comprado", "value": 520.0, "type": "SOLES", "detail": null, "tone": "PRIMARY" } ],
  "sections": [ { "title": "Detalle de compras", "subtitle": null,
                  "columns": [ { "title": "Fecha", "type": "DATE_TIME" }, { "title": "Kilos", "type": "KG" } ],
                  "rows": [ [ "2026-12-04T10:01:53", 260.0 ] ], "total": [ "Total", 260.0 ], "summary": [] } ],
  "notes": [ "…" ] }
```

`type` de columna: `TEXT`, `INTEGER`, `KG`, `SOLES`, `PRICE`, `PERCENTAGE`, `DAYS`, `DATE`, `DATE_TIME`.
`tone` de indicador: `PRIMARY`, `POSITIVE`, `NEGATIVE`, `NEUTRAL`, `ACCENT`.

Con `pdf` o `xlsx` la respuesta es el archivo con `Content-Disposition: attachment; filename="agropesa-…"` (expuesto
por CORS). Descárgalo con `HttpClient` y `responseType: 'blob'`, porque necesita el token. Un formato distinto → 422
`INVALID_FORMAT`.

## 10. Cambios de nombres respecto a v1.0.0

| v1.0.0 (español) | v1.1.0 (inglés) |
|---|---|
| `/auth/registro`, `/auth/yo` | `/auth/register`, `/auth/me` |
| `/empresa`, campo `archivo` | `/company`, campo `file` |
| `/proveedores`, `/compradores`, `/fabricas` | `/suppliers`, `/buyers`, `/factories` |
| `PATCH …/baja`, `…/reactivar` | `PATCH …/deactivate`, `…/reactivate` |
| `/productos`, `/calidades`, `/precios` | `/products`, `/grades`, `/prices` |
| `/compras`, `/ventas`, `/fabrica/ventas` | `/purchases`, `/sales`, `/factory/sales` |
| `PATCH …/anular` `{ motivo }` | `POST …/cancel` `{ reason }` |
| `/fabrica/pendiente`, `/fabrica/ventas/comparativa` | `/factory/pending`, `/factory/sales/comparison` |
| `/inventario`, `/inventario/mermas` | `/inventory`, `/inventory/shrinkage` |
| `/compras/{id}/comprobante` | `/purchases/{id}/receipt` |
| `/reportes/{tipo}?desde&hasta&formato` | `/reports/{type}?from&to&format` |
| `pagina`, `tamanio`, `incluirAnuladas` | `page`, `size`, `includeCancelled` |
| `kilos`, `precioPorKg`, `cantidadEnvases`, `tipoEnvase` (`CAJA`/`JABA`) | `kilograms`, `pricePerKg`, `containerCount`, `containerType` (`BOX`/`CRATE`) |
| `destinoFabrica`, `lotes`, `liquidarTodoPendiente`, `compradorId` | `factoryDestination`, `lots`, `settleAllPending`, `customerId` |
| `REGISTRADA` / `ANULADA` | `REGISTERED` / `CANCELLED` |
| error `codigo`, `campos` | error `code`, `fields` |
