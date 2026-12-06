# 0010. Datos separados por empresa desde la versión 1

- Estado: Aceptada
- Fecha: 2026-12-04

## Contexto

Hoy hay un solo negocio, pero el sistema podría ofrecerse a otros acopiadores.

## Decisión

Todas las tablas de negocio tienen `company_id`. La empresa se toma siempre del claim `companyId` del token (`UsuarioActual`), nunca de un parámetro del cliente.

## Consecuencias

- Agregar otra empresa no requiere migrar datos.
- Cada consulta filtra por empresa; los tests verifican el aislamiento.
