# 0004. Module integration through ports, ACLs and events

- Status: Accepted
- Date: 2026-12-04

## Context

Sales needs the stock from inventory and the lots from purchases; purchases needs to know whether a lot has already been sold; reports reads from every module. If each module uses the classes of the others, the monolith becomes a big ball of mud.

## Decision

- The module that needs something defines a **port** with its own types (for example `SalePorts.Stock` and `PurchasePorts.Suppliers` in the application layer, or `SettledLots` in the purchases domain).
- An **ACL adapter** in its infrastructure implements the port by calling the public API of the other module and translating the data (`SalesAcl`, `PurchasesAcl`, `InventoryAcl`).
- `catalog` and `partners` expose an **Open Host Service** (`CatalogQueries`, `PartnerService.info`).
- Reactions that must not create coupling use a **domain event** (`CompanyRegistered` → the catalog creates the fruit and its grades).
- External services also sit behind an ACL (`GoogleIdentityAcl`).

## Consequences

- Changing the internal model of a module only affects its adapters.
- Calls run in the same process and the same transaction, so there is no eventual consistency to handle.
