# API contract · AgroPesa v1.0.1

Reference for the frontend (Angular). The complete, always up-to-date specification is available in **Swagger UI**
(`http://localhost:8080/swagger-ui.html`) and in [`openapi.json`](openapi.json), which can be used to generate TypeScript
clients with `openapi-generator` or `orval`.

> **Language.** Paths, JSON fields, enums and error codes are in English. Everything the end user reads is in Spanish:
> the `detail` of the errors, report titles and columns, and PDF and Excel files. For that reason, the Spanish values in
> the examples below are the ones the API really returns.

## General rules

| Topic | Rule |
|---|---|
| Base URL | `http://localhost:8080/api/v1` (inside Docker Compose the service is called `backend`: `http://backend:8080/api/v1`) |
| Authentication | `Authorization: Bearer <token>`. The token lasts 12 hours by default. Missing or expired token: **401** |
| Format | UTF-8 JSON. Dates as `YYYY-MM-DD`, date-times as `YYYY-MM-DDTHH:mm:ss` in Lima time (no offset) |
| Numbers | Kilograms with 2 decimals, soles with 2, price per kg with up to 4. Sent as JSON numbers |
| Ids | UUIDs as text |
| Date and time of purchases and sales | Optional `dateTime`. Without it, the server uses the current time when registering and keeps the stored value when correcting. Future dates are rejected with 422 `FUTURE_DATE` |
| Totals | **Calculated by the server** (kilograms, amounts, shrinkage). The client can preview them but never sends them |
| Deletion | Not available. Purchases, sales and shrinkage records are **cancelled** (`POST …/{id}/cancel`); suppliers, buyers and factories are **deactivated** (`PATCH …/{id}/deactivate`) |
| Multi-tenancy | Each account only sees the data of its own company (the id travels in the `companyId` claim of the token) |

### Errors (RFC 9457, `application/problem+json`)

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

* `detail`: message **in Spanish**, ready to be shown to the user.
* `code`: stable identifier in English, meant for the frontend logic.
* Validation errors (400) also include `fields`: `{ "lines[0].weighings[0].kilograms": "must be greater than or equal to 0.01" }`.

| HTTP | When | Example `code` values |
|---|---|---|
| 400 | Malformed JSON or field validation | `INVALID_DATA`, `MALFORMED_REQUEST` |
| 401 | No session or wrong credentials | `UNAUTHENTICATED`, `INVALID_CREDENTIALS` |
| 403 | The user is known but may not do this | `COMPANY_PENDING`, `COMPANY_SUSPENDED`, `COMPANY_REJECTED`, `USER_INACTIVE`, `PASSWORD_CHANGE_REQUIRED`, `ACCESS_DENIED`, `PLATFORM_ADMIN_ONLY_ADMIN` |
| 404 | Does not exist or belongs to another company | `PURCHASE_NOT_FOUND`, `SUPPLIER_NOT_FOUND`, `ROUTE_NOT_FOUND` |
| 409 | Duplicate, or edited by someone else | `EMAIL_ALREADY_REGISTERED`, `RUC_ALREADY_REGISTERED`, `DUPLICATE_DOCUMENT`, `CONCURRENT_UPDATE` |
| 413 | Uploaded file too large | `FILE_TOO_LARGE` |
| 422 | Business rule | `INSUFFICIENT_STOCK`, `LOT_ALREADY_SOLD`, `PRICE_REQUIRED`, `FUTURE_DATE`, `INACTIVE_SUPPLIER`, `INVALID_RUC`, `TERMS_NOT_ACCEPTED`, `INVALID_STATUS_TRANSITION` |
| 503 | Integration not configured | `GOOGLE_NOT_CONFIGURED` |

### Enumerations

| Enum | Values |
|---|---|
| `ContainerType` | `BOX`, `CRATE` |
| `CompanyStatus` | `PENDING`, `ACTIVE`, `SUSPENDED`, `REJECTED` |
| `AccountRole` (`user.role`) | `ADMIN`, `PLATFORM_ADMIN` |
| `RecordStatus` | `REGISTERED`, `CANCELLED` |
| `PartnerType` | `SUPPLIER`, `BUYER`, `FACTORY` |
| `DestinationType` (sale) | `BUYER`, `FACTORY` |
| `ReportType` | `FARMER_SETTLEMENT`, `PURCHASES`, `SALES`, `FACTORY_SHRINKAGE`, `RANKING`, `SUMMARY` |
| `Trend` (dashboard) | `UP`, `DOWN`, `SAME`, `NO_DATA` |

> **Grades are not an enum.** They are catalog data (`GET /products/{id}/grades`). When a company signs up, it gets the
> product **Maracuyá** (passion fruit) with two grades: **Primera** (first grade, `factoryDestination: false`) and
> **Fábrica** (factory grade, `factoryDestination: true`). The user can create more. The frontend must identify factory
> fruit by `factoryDestination`, never by the grade name.

---

## 1. Authentication and company

| Method | Path | Description |
|---|---|---|
| POST | `/auth/register` | Creates the account and its company, which waits for approval. **201** → `Session` **without token** |
| POST | `/auth/login` | `{ email, password }` → `Session` |
| POST | `/auth/google` | `{ idToken, acceptTerms? }` (credential from Google Identity Services) → `Session` (without token the first time) |
| GET | `/auth/me` | Current session with a renewed token |
| PATCH | `/auth/me/password` | `{ currentPassword, newPassword }`. **204** |
| GET / PUT | `/company` | Get / update `{ companyName, ruc?, phone?, address? }` |
| PUT | `/company/logo` | `multipart/form-data`, field **`file`** (PNG or JPG, max. 1 MB). **204** |
| GET | `/company/logo` | Binary image (404 if there is none). Load it with `fetch` + `URL.createObjectURL`, because it requires the token |
| DELETE | `/company/logo` | **204** |

```jsonc
// POST /auth/register
{ "name": "Juan Pérez", "email": "juan@correo.pe", "password": "maracuya2026",
  "companyName": "Acopio Pérez", "ruc": "10467793549", "phone": "987654321", "address": "Chulucanas",
  "acceptTerms": true }

// Session (company is null for the platform administrator)
{
  "token": "eyJ...", "tokenType": "Bearer", "expiresAt": "2026-12-05T03:01:52Z",
  "user": { "id": "…", "name": "Juan Pérez", "email": "juan@correo.pe", "hasPassword": true, "googleLinked": false,
            "role": "ADMIN", "mustChangePassword": false, "termsVersion": "2026-12-24" },
  "company": { "id": "…", "companyName": "Acopio Pérez", "ruc": "10467793549", "phone": "987654321",
               "address": "Chulucanas", "profileComplete": true, "hasLogo": false, "status": "ACTIVE" }
}
```

* Password: 8 to 100 characters, with at least one letter and one digit (`WEAK_PASSWORD`).
* `role`: `ADMIN` (user of a company) or `PLATFORM_ADMIN` (see [section 10](#10-administration-of-the-platform)).
* `termsVersion`: version of the terms the user accepted, or `null` in accounts created before version 1.1.0 or by the
  platform administrator.

**Terms.** Creating an account requires `acceptTerms: true`; otherwise 422 `TERMS_NOT_ACCEPTED`. In `/auth/google` it is
only needed when the account does not exist yet: on that error, show the terms and send the request again with
`acceptTerms: true`. Existing accounts are never asked.

**Approval.** A new company is `PENDING` until the platform administrator approves it. The answer that creates the account
(`/auth/register`, or `/auth/google` the first time) has the same shape, but **without a session**: `token` and `expiresAt`
are `null` and `company.status` is `PENDING`. Show the "under review" screen when `token` is `null`. From then on, signing
in answers 403:

| `code` | When |
|---|---|
| `COMPANY_PENDING` | The company waits for approval |
| `COMPANY_REJECTED` | The sign-up was rejected; `detail` includes the reason |
| `COMPANY_SUSPENDED` | The company was suspended |
| `USER_INACTIVE` | The user was deactivated |

The same codes can arrive on **any** request, because a suspension or a deactivation also stops the tokens already issued.

**Change the password.** `PATCH /auth/me/password` answers **204** and the current token keeps working.

* `currentPassword` is wrong → 422 `CURRENT_PASSWORD_INCORRECT`; same password as before → 422 `PASSWORD_UNCHANGED`; an
  account that only uses Google → 422 `PASSWORD_NOT_SET`.
* With `mustChangePassword: true` (temporary password), only `GET /auth/me` and `PATCH /auth/me/password` work. Any other
  endpoint answers 403 `PASSWORD_CHANGE_REQUIRED`.
* There is no sign-out endpoint: the client deletes the token.

**Company data**

* The RUC is optional: 11 digits, prefix 10, 15, 16, 17 or 20, and a valid SUNAT check digit. It must be unique among companies.
* First Google sign-in: the company is created with `profileComplete: false`, and the frontend takes the user to complete
  the profile (`PUT /company`).

## 2. Suppliers, buyers and factories

The three resources have **exactly the same shape**: `/suppliers`, `/buyers`, `/factories`.

| Method | Path | Description |
|---|---|---|
| GET | `/{resource}?active=true&q=text` | Without `active`, returns all; `q` searches by name or document |
| GET | `/{resource}/{id}` | Details |
| POST | `/{resource}` | `{ name, document?, phone?, address?, notes? }` **201** |
| PUT | `/{resource}/{id}` | Same body |
| PATCH | `/{resource}/{id}/deactivate` | Deactivate (no longer offered in the selectors) |
| PATCH | `/{resource}/{id}/reactivate` | Activate again |

```json
{ "id": "…", "type": "SUPPLIER", "name": "Rosa Quispe", "document": "45678912", "phone": "912345678",
  "address": null, "notes": null, "active": true, "createdAt": "2026-12-04T10:01:53", "deactivatedAt": null }
```

The document is optional: DNI (national identity card, 8 digits), RUC (11 digits) or foreign resident card (9 to 12
alphanumeric characters). It cannot be repeated within the same type.

## 3. Catalog and prices (purchases only)

| Method | Path | Description |
|---|---|---|
| GET | `/products` | Products (passion fruit by default) |
| POST / PUT | `/products`, `/products/{id}` | `{ name, active? }` |
| GET | `/products/{productId}/grades` | Grades in order |
| POST | `/products/{productId}/grades` | `{ name, factoryDestination, sortOrder? }` |
| PUT | `/grades/{id}` | `{ name, factoryDestination, sortOrder, active }` |
| GET | `/products/{productId}/prices` | **Prices screen**: price in force today for each grade |
| POST | `/grades/{gradeId}/prices` | New price `{ pricePerKg, effectiveFrom?, note? }` (effective today by default) |
| PUT | `/prices/{priceId}` | Correct a mistyped price |
| GET | `/grades/{gradeId}/prices` | History (for the chart), newest first |

```jsonc
// GET /products/{id}/prices
[ { "grade": { "id": "…", "productId": "…", "name": "Primera", "factoryDestination": false, "active": true, "sortOrder": 1 },
    "pricePerKg": 1.5000, "effectiveFrom": "2026-12-04" },
  { "grade": { "…": "…", "name": "Fábrica", "factoryDestination": true }, "pricePerKg": null, "effectiveFrom": null } ]

// Price (history)
{ "id": "…", "gradeId": "…", "pricePerKg": 1.5, "effectiveFrom": "2026-12-04", "note": null, "recordedAt": "2026-12-04T07:30:00" }
```

## 4. Purchases (with weighings)

| Method | Path | Description |
|---|---|---|
| POST | `/purchases` | Register. **201** → `Purchase` |
| GET | `/purchases?supplierId&gradeId&containerType&from&to&includeCancelled&page&size` | Paginated list (`page` starts at 0, `size` from 1 to 200) |
| GET | `/purchases/{id}` | Details with every weighing |
| PUT | `/purchases/{id}` | Correct (keeps the number). Same body as POST |
| POST | `/purchases/{id}/cancel` | Cancel: `{ reason }` |
| GET | `/purchases/{id}/receipt?format=pdf` | Printable receipt with every weighing (`pdf`, `xlsx` or `json`) |

**Register purchase screen.** One block per active grade (first and factory grades). Each block has its own price and
weighings; each weighing has its kilograms, container count and container type (box or crate).

```jsonc
// POST /purchases
{
  "supplierId": "…",
  "productId": null,               // optional: null = default product (Maracuyá)
  "dateTime": null,                // optional, Lima time: null = now when registering, unchanged when correcting
  "notes": "Chacra de arriba",
  "lines": [
    { "gradeId": "<first grade>",
      "pricePerKg": null,          // null = uses the price in force on the date of the purchase
      "weighings": [
        { "kilograms": 100.0, "containerCount": 5, "containerType": "CRATE" },
        { "kilograms": 98.5,  "containerCount": 5, "containerType": "CRATE" },
        { "kilograms": 61.5,  "containerCount": 3, "containerType": "BOX" } ] },
    { "gradeId": "<factory grade>", "pricePerKg": 0.65,
      "weighings": [ { "kilograms": 200, "containerCount": 10, "containerType": "CRATE" } ] }
  ]
}
```

* A block with `weighings: []` is ignored (for example, a day without factory fruit). Do not send the empty rows of the screen.
* The server numbers the weighings (1, 2, 3… in the order received).
* Neither a typed price nor a price in force → 422 `PRICE_REQUIRED`.
* Deactivated supplier → 422 `INACTIVE_SUPPLIER`.
* Future `dateTime` → 422 `FUTURE_DATE`.
* If the factory fruit of the purchase has already been sold: `editable: false`, and correcting or cancelling → 422 `LOT_ALREADY_SOLD`.

```jsonc
// Purchase (response). Per grade: kilograms × pricePerKg = subtotal; the sum of the subtotals = totalAmount
{
  "id": "…", "number": 1, "dateTime": "2026-12-04T10:01:53",
  "supplier": { "id": "…", "name": "Rosa Quispe", "document": null },
  "productId": "…",
  "lines": [
    { "id": "<lineId = lot id>", "gradeId": "…", "grade": "Primera", "factoryDestination": false,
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

## 5. Sales to buyers

| Method | Path | Description |
|---|---|---|
| POST | `/sales` | Register. **201** → `Sale` |
| GET | `/sales?customerId&gradeId&from&to&includeCancelled&page&size` | Paginated list |
| GET / PUT | `/sales/{id}` | Details / correct |
| POST | `/sales/{id}/cancel` | Cancel: `{ reason }` |

```jsonc
// Without weighings: total weight typed directly
{ "customerId": "…", "gradeId": "<first grade>", "pricePerKg": 2.10, "kilograms": 200, "dateTime": null, "notes": null }

// With "register weighings separately" checked: the kilograms are the sum of the weighings
{ "customerId": "…", "gradeId": "<first grade>", "pricePerKg": 2.10,
  "weighings": [ { "kilograms": 150, "containerCount": 7, "containerType": "CRATE" },
                 { "kilograms": 50,  "containerCount": 2, "containerType": "BOX" } ] }
```

* The price **is always typed** (the buyer sets it).
* Selling more than the available stock → 422 `INSUFFICIENT_STOCK`.
* A grade with `factoryDestination: true` cannot be sold here → 422 `GRADE_FACTORY_ONLY`.
* `dateTime` is optional and follows the same rules as in purchases. This also applies to `/factory/sales` (register and
  correct) and `POST /factory/sales/comparison`.

## 6. Factory (factory fruit and shrinkage)

| Method | Path | Description |
|---|---|---|
| GET | `/factory/pending?productId&gradeId` | **Pending factory fruit**: lots stored and not sold yet, with total kilograms and days |
| POST | `/factory/sales/comparison` | Calculates the comparison **without saving** (same body as registering) |
| POST | `/factory/sales` | Register a factory sale. **201** → `Sale` |
| GET | `/factory/sales?customerId&gradeId&from&to&…` | Paginated list |
| GET / PUT | `/factory/sales/{id}` | Details / correct |
| POST | `/factory/sales/{id}/cancel` | Cancel: `{ reason }`. Its lots become pending again |

A **lot** is the factory-grade line of a purchase (`lines[].id` with `factoryDestination: true`) or the carry-over of an
earlier factory sale.

```jsonc
// POST /factory/sales  (customerId is the id of a FACTORY)
{ "customerId": "<factory>", "gradeId": "<factory grade>", "pricePerKg": 0.90, "kilograms": 188,
  "lots": ["<purchaseLineId>", "…"], "carriedOverKilograms": 0 }
// or, to sell everything that is pending:
{ "customerId": "<factory>", "gradeId": "<factory grade>", "pricePerKg": 0.90, "kilograms": 188, "settleAllPending": true }

// GET /factory/pending
{ "lots": [ { "purchaseLineId": "…", "purchaseId": "…", "purchaseNumber": 1, "purchaseDate": "2026-11-30T08:00:00",
              "supplier": { "id": "…", "name": "Rosa Quispe", "document": null },
              "gradeId": "…", "grade": "Fábrica", "kilograms": 200.0, "pricePerKg": 0.65, "cost": 130.0,
              "daysInStock": 4, "carryOver": false } ],
  "totalKilograms": 200.0, "totalCost": 130.0, "firstPickup": "2026-11-30T08:00:00", "daysSinceFirstPickup": 4 }

// POST /factory/sales/comparison   (result = saleAmount − lotCost)
{ "storedKilograms": 200.0, "soldKilograms": 188.0, "carriedOverKilograms": 0, "shrinkageKilograms": 12.0,
  "shrinkagePercentage": 6.0, "lotCost": 130.0, "saleAmount": 169.2, "result": 39.2,
  "averageDaysInStock": 4.1, "daysSinceFirstPickup": 4, "lotCount": 1 }
```

**Carry-over for the next delivery.** `carriedOverKilograms` (optional) is the fruit of the settled lots that stays in
storage for the next delivery:

* Shrinkage = stored − sold − carried over. The cost of the carry-over is excluded from `lotCost`.
* The carry-over appears in `/factory/pending` as a lot with `carryOver: true`. It has no purchase or supplier of its own:
  `purchaseLineId` and `purchaseId` are the id of the sale it comes from, `purchaseNumber` is the number of that sale and
  `purchaseDate` is its oldest pickup. A later sale settles it like any other lot.
* It must be less than the stored kilograms of the lots → 422 `CARRY_OVER_TOO_LARGE`.
* Once another sale has settled the carry-over, the original sale has `editable: false`, and correcting or cancelling it
  → 422 `CARRY_OVER_ALREADY_SOLD`.

```jsonc
// Sale (response, the same for /sales and /factory/sales). kilograms × pricePerKg = totalAmount
{ "id": "…", "number": 3, "dateTime": "2026-12-05T10:00:00", "destination": "FACTORY",
  "customer": { "id": "…", "name": "Jugos del Norte SAC", "document": null },
  "productId": "…", "gradeId": "…", "grade": "Fábrica",
  "pricePerKg": 0.9, "kilograms": 188.0, "totalAmount": 169.2, "weighings": [],
  "lots": [ { "purchaseLineId": "…", "purchaseId": "…", "purchaseNumber": 1, "purchaseDate": "…", "kilograms": 200.0,
              "carryOver": false } ],
  "lotKilograms": 200.0, "carriedOverKilograms": 0, "editable": true,
  "shrinkageKilograms": 12.0, "shrinkagePercentage": 6.0,
  "averageDaysInStock": 4.1, "daysSinceFirstPickup": 4,
  "notes": null, "status": "REGISTERED", "cancelledAt": null, "cancellationReason": null }
```

## 7. Inventory and manual shrinkage

| Method | Path | Description |
|---|---|---|
| GET | `/inventory` | Stock per grade: `purchased`, `sold`, `settledToFactory`, `manualShrinkage`, `available` |
| POST | `/inventory/shrinkage` | `{ gradeId, kilograms, reason }` (damaged or discarded fruit…) **201** |
| GET | `/inventory/shrinkage?from&to` | List, newest first |
| POST | `/inventory/shrinkage/{id}/cancel` | Cancel |

```jsonc
// GET /inventory
[ { "gradeId": "…", "productId": "…", "product": "Maracuyá", "grade": "Primera", "factoryDestination": false,
    "purchased": 260.0, "sold": 200.0, "settledToFactory": 0, "manualShrinkage": 0, "available": 60.0 } ]

// Shrinkage
{ "id": "…", "gradeId": "…", "grade": "Primera", "dateTime": "…", "kilograms": 5.0, "reason": "Fruta malograda", "status": "REGISTERED" }
```

## 8. Dashboard

`GET /dashboard` returns everything in a single request:

```jsonc
{
  "generatedAt": "…", "productId": "…", "product": "Maracuyá",
  "dailyPrices": [ { "gradeId": "…", "grade": "Primera", "factoryDestination": false,
      "currentPrice": 1.5, "effectiveFrom": "2026-12-04", "previousPrice": 1.2,
      "changePercentage": 25.0, "trend": "UP",
      "history": [ { "effectiveFrom": "2026-12-01", "pricePerKg": 1.2 }, { "effectiveFrom": "2026-12-04", "pricePerKg": 1.5 } ] } ],
  "today": { "purchases": 1, "purchasedKilograms": 460, "purchaseAmount": 520, "sales": 2, "soldKilograms": 200,
             "salesAmount": 420, "factoryKilograms": 188, "factoryAmount": 169.2, "shrinkageKilograms": 12, "result": 69.2 },
  "month": { "…": "same fields as today" },
  "inventory": [ { "…": "same as GET /inventory" } ],
  "pendingFactoryFruit": { "…": "same as GET /factory/pending" },
  "lastPurchase": { "…": "Purchase" }, "lastSale": { "…": "Sale" },
  "last30Days": [ { "date": "2026-11-05", "purchasedKilograms": 0, "soldKilograms": 0, "purchaseAmount": 0, "salesAmount": 0 } ],
  "topSuppliersOfMonth": [ { "id": "…", "name": "Rosa Quispe", "purchases": 1, "kilograms": 460, "amount": 520 } ],
  "counters": { "activeSuppliers": 1, "activeBuyers": 1, "activeFactories": 1 }
}
```

`result = salesAmount + factoryAmount − purchaseAmount`. `history` has up to 12 points for the sparkline.
`lastPurchase` and `lastSale` can be `null`.

## 9. Reports

`GET /reports/{type}?from=YYYY-MM-DD&to=YYYY-MM-DD&format=json|pdf|xlsx` (400 days at most, `RANGE_TOO_LONG`).

| `type` | Extra filters | Content |
|---|---|---|
| `FARMER_SETTLEMENT` | `supplierId` **required** | Every purchase with all its weighings, the calculation per grade (kg × price = amount) and the total to pay |
| `PURCHASES` | `supplierId`, `gradeId`, `containerType` | Details per line and summary per farmer |
| `SALES` | `buyerId`, `gradeId` | Details and summary per buyer |
| `FACTORY_SHRINKAGE` | `buyerId` (factory), `gradeId` | Stored vs sold, shrinkage, % and days; manual shrinkage records |
| `RANKING` | — | Top farmers (kg, soles, % first grade), buyers and factories |
| `SUMMARY` | — | Week by week: purchases, sales, factory, shrinkage and result |

With `format=json`, the response is a `ReportDocument` that the frontend renders generically (the same content as the PDF
and Excel files; its text is in Spanish):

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

Column `type`: `TEXT`, `INTEGER`, `KG`, `SOLES`, `PRICE`, `PERCENTAGE`, `DAYS`, `DATE`, `DATE_TIME`.
Indicator `tone`: `PRIMARY`, `POSITIVE`, `NEGATIVE`, `NEUTRAL`, `ACCENT`.

With `pdf` or `xlsx`, the response is the file itself with `Content-Disposition: attachment; filename="agropesa-…"` (exposed
through CORS). Download it with `HttpClient` and `responseType: 'blob'`, because it requires the token. Any other format →
422 `INVALID_FORMAT`.

## 10. Administration of the platform

Only for the platform administrator (`user.role` = `PLATFORM_ADMIN`), whose account comes from the server settings
`PLATFORM_ADMIN_EMAIL` and `PLATFORM_ADMIN_PASSWORD`. It signs in with the same `/auth/login`, but its session has
`company: null`. Any other user gets 403 `ACCESS_DENIED` here, and this administrator gets 403
`PLATFORM_ADMIN_ONLY_ADMIN` on the endpoints of the companies.

| Method | Path | Description |
|---|---|---|
| GET | `/admin/summary` | Counters |
| GET | `/admin/companies?status&q&page&size` | `Page<AdminCompany>`, newest first (`size` from 1 to 200). `q` searches by name, RUC, phone, or the name or email of a user |
| GET | `/admin/companies/{id}` | `AdminCompany` |
| POST | `/admin/companies/{id}/approve` | From `PENDING` or `REJECTED` to `ACTIVE`. No body |
| POST | `/admin/companies/{id}/reject` | From `PENDING` to `REJECTED`: `{ reason }`. **The user sees the reason** when signing in |
| POST | `/admin/companies/{id}/suspend` | From `ACTIVE` to `SUSPENDED`: `{ reason }`. The reason is internal |
| POST | `/admin/companies/{id}/reactivate` | From `SUSPENDED` to `ACTIVE`. No body |
| GET | `/admin/companies/{id}/users` | `AdminUser[]`, oldest first |
| POST | `/admin/companies/{id}/users` | `{ name, email }`. **201** → `TemporaryPassword` |
| POST | `/admin/users/{id}/deactivate` | → `AdminUser` |
| POST | `/admin/users/{id}/activate` | → `AdminUser` |
| POST | `/admin/users/{id}/reset-password` | → `TemporaryPassword` |

The four status changes return the updated `AdminCompany`. `reason` is required, up to 300 characters.

```jsonc
// GET /admin/summary (users does not count the platform administrator)
{ "pendingCompanies": 2, "activeCompanies": 14, "suspendedCompanies": 1, "users": 19 }

// AdminCompany. The contact is the first user; lastLoginAt is the last sign-in of any of its users
{ "id": "…", "name": "Acopio Pérez", "ruc": "10467793549", "phone": "987654321", "address": "Chulucanas",
  "profileComplete": true, "contactName": "Juan Pérez", "contactEmail": "juan@correo.pe", "usersCount": 1,
  "lastLoginAt": "2026-12-24T08:15:00", "createdAt": "2026-12-23T18:02:11",
  "status": "ACTIVE", "statusReason": null, "statusChangedAt": "2026-12-23T19:00:00", "approvedAt": "2026-12-23T19:00:00" }

// AdminUser
{ "id": "…", "companyId": "…", "name": "Juan Pérez", "email": "juan@correo.pe", "active": true,
  "mustChangePassword": false, "googleLinked": false, "createdAt": "…", "lastLoginAt": null }

// TemporaryPassword: shown only this time, it cannot be read again
{ "user": { "…": "AdminUser" }, "temporaryPassword": "Kfw7-pXm4-Rtb9" }
```

* A change that the current status does not allow → 422 `INVALID_STATUS_TRANSITION`.
* `lastLoginAt`, `ruc`, `phone`, `statusChangedAt` and `approvedAt` can be `null` (the last two in companies created before version 1.1.0).
* The administrator cannot deactivate its own account → 422 `CANNOT_DEACTIVATE_SELF`.
* Unknown company or user → 404 `COMPANY_NOT_FOUND`, `USER_NOT_FOUND`.
