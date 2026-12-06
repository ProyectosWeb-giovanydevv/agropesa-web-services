# 0004. Integración entre módulos con puertos, ACL y eventos

- Estado: Aceptada
- Fecha: 2026-12-04

## Contexto

Ventas necesita el stock de inventario y los lotes de compras; compras necesita saber si un lote ya se vendió; reportes lee de todos. Si cada módulo usa las clases de los otros, el monolito se vuelve una bola de barro.

## Decisión

- El módulo que necesita algo define un **puerto** en su capa de aplicación con sus propios tipos (por ejemplo `SalePorts.Stock`, `PurchasePorts.Suppliers`, `SettledLots` en el dominio de compras).
- Un **adaptador ACL** en su infraestructura implementa el puerto llamando a la API pública del otro módulo y traduce los datos (`SalesAcl`, `PurchasesAcl`, `InventoryAcl`).
- `catalog` y `partners` exponen un **Open Host Service** (`CatalogQueries`, `PartnerService.info`).
- Para reacciones que no deben acoplar, se usa un **evento de dominio** (`CompanyRegistered` → el catálogo crea la fruta y sus calidades).
- Servicios externos también van detrás de una ACL (`GoogleIdentityAcl`).

## Consecuencias

- Cambiar el modelo interno de un módulo solo afecta a sus adaptadores.
- Las llamadas son en el mismo proceso y la misma transacción: no hay consistencia eventual que manejar.
