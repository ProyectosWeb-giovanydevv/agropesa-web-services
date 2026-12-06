# 0012. Dinero y kilos como objetos de valor con BigDecimal

- Estado: Aceptada
- Fecha: 2026-12-04

## Contexto

Un error de redondeo en la liquidación de un agricultor es dinero real. Con `double`, `0.1 + 0.2` no es `0.3`.

## Decisión

- `Kilograms` (2 decimales, nunca negativo, con un máximo razonable), `Money` (soles, 2 decimales, `HALF_UP`) y `PricePerKg` (4 decimales) son objetos de valor inmutables sobre `BigDecimal`.
- `PricePerKg.por(Kilograms)` devuelve `Money`: la multiplicación está en un solo lugar.

## Consecuencias

- Los totales cuadran entre pantalla, PDF y Excel.
- Las reglas (no negativos) se validan una sola vez, al crear el valor.
