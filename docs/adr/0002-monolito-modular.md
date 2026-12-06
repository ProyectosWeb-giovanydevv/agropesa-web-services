# 0002. Monolito modular en lugar de microservicios

- Estado: Aceptada
- Fecha: 2026-12-04

## Contexto

El sistema lo usa un negocio familiar de acopio con un administrador. El presupuesto de infraestructura es bajo (un VPS pequeño) y lo mantiene una sola persona. Aun así, el dominio tiene partes claramente distintas (compras, ventas, fábrica, precios, reportes) y se quiere crecer a más frutas.

## Decisión

Un **monolito modular**: un solo despliegue y una sola base de datos, con un paquete por contexto delimitado (`accounts`, `partners`, `catalog`, `purchases`, `sales`, `inventory`, `reports`) y un núcleo `shared`. Los módulos no se llaman por sus clases internas (ver ADR 0004).

## Alternativas consideradas

- **Microservicios**: aislamiento real, pero exige varios despliegues, red, consistencia eventual y observabilidad distribuida. Demasiado costo para el tamaño del negocio.
- **Monolito en capas sin módulos**: rápido al inicio, pero las reglas de compras, ventas y fábrica terminarían mezcladas.

## Consecuencias

- Una sola imagen Docker y transacciones locales simples.
- Los límites entre módulos son de código y hay que respetarlos por disciplina (revisión de PR). Si un módulo necesitara escalar aparte, ya tiene sus puertos definidos para extraerlo.
- Cada tabla pertenece a un solo módulo.
