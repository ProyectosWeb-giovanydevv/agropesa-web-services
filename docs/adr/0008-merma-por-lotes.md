# 0008. La pasa se controla por lotes para medir la merma

- Estado: Aceptada
- Fecha: 2026-12-04

## Contexto

La pasa (fruta de segunda) se compra durante la semana y se vende a la fábrica los sábados, después de volver a pesarla. La diferencia es la merma. El negocio quiere saber cuánto se perdió y cuántos días estuvo guardada.

## Decisión

- Cada línea de compra de una calidad con `factoryDestination = true` es un **lote**.
- La venta a fábrica indica qué lotes liquida (o todos los pendientes) y los kilos de la nueva pesada.
- La merma se calcula en el agregado `Sale`: `kilograms de los lotes − kilograms vendidos`, su porcentaje y los días desde el primer recojo y en promedio.
- Lo que no pasa por fábrica se puede registrar como merma manual en inventario.

## Alternativas consideradas

- **Stock agregado sin lotes**: más simple, pero no permite saber de qué compras salió la merma ni cuántos días se guardó la fruta.

## Consecuencias

- El reporte de fábrica muestra merma por semana y por venta.
- Un lote solo puede venderse una vez.
