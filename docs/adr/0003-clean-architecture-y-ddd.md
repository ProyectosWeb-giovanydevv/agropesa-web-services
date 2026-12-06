# 0003. Clean Architecture y DDD táctico por módulo

- Estado: Aceptada
- Fecha: 2026-12-04

## Contexto

Las reglas del negocio son el valor del sistema: kilos nunca negativos, la merma se calcula contra los lotes comprados, una compra con pasa vendida ya no se toca, el RUC debe ser válido. Si esas reglas viven en controladores o en entidades JPA, se duplican y se rompen.

## Decisión

Cada módulo tiene tres capas:

- `domain`: agregados (`Purchase`, `Sale`, `Partner`, `Company`…), entidades (`PurchaseLine`), objetos de valor (`Kilograms`, `Money`, `Ruc`, `Weighing`…), eventos y puertos de repositorio. Java puro.
- `application`: casos de uso, comandos, DTO y puertos hacia otros módulos.
- `infrastructure`: JPA (entidades separadas del dominio, patrón Data Mapper), REST y adaptadores.

Los agregados se crean con métodos de fábrica (`Purchase.registrar`) y se reconstruyen desde la base con `restore`, sin pasar por las validaciones de creación.

## Alternativas consideradas

- **Usar entidades JPA como modelo de dominio**: menos código, pero el dominio queda atado a Hibernate (constructores vacíos, setters, proxies).

## Consecuencias

- Las reglas se prueban con tests unitarios sin Spring (rápidos).
- Hay más clases (entidad JPA + mapeo) por agregado. Es el precio de un dominio limpio.
