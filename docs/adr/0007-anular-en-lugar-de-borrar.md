# 0007. Anular registros en lugar de borrarlos

- Estado: Aceptada
- Fecha: 2026-12-04

## Contexto

Las compras y ventas son la base para pagar a agricultores y cobrar a compradores. Borrar una compra rompe la numeración, la trazabilidad de la merma y los reportes ya entregados.

## Decisión

- Compras y ventas se **anulan** con motivo y fecha (`status = CANCELLED`); no se borran.
- Proveedores, compradores y fábricas se **dan de baja** y se pueden reactivar.
- Los reportes y el stock ignoran lo anulado.
- Una compra cuya pasa ya se vendió a fábrica no se puede corregir ni anular (`LOT_ALREADY_SOLD`); primero se anula la venta a fábrica.

## Consecuencias

- La numeración es correlativa y sin huecos.
- La base crece un poco más, sin impacto real para este volumen.
