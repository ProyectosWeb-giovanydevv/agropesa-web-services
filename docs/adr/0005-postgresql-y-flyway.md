# 0005. PostgreSQL con tablas creadas por Hibernate, H2 solo para tests

- Estado: Aceptada
- Fecha: 2026-12-04

## Contexto

Los datos son relacionales (compras con líneas y pesajes, ventas con lotes) y los montos deben ser exactos. Se necesita un motor gratuito, confiable y fácil de alojar. Se quiere que la base se cree sola, en la PC y al desplegar (Render, VPS), sin scripts aparte.

## Decisión

- **PostgreSQL 17** en desarrollo (perfil `dev`) y en producción (perfil `prod`).
- **Hibernate** crea el esquema a partir de las entidades JPA con `spring.jpa.hibernate.ddl-auto=update`: la primera vez crea todas las tablas y en los siguientes arranques solo agrega lo que falte, sin borrar datos.
- Restricciones únicas (RUC, correo, número de compra y de venta por empresa) e índices se declaran en `@Table` de cada entidad.
- **H2 en modo PostgreSQL** solo en los tests, con `create-drop`.
- Configuración en `application.properties`, `application-dev.properties` y `application-prod.properties`; credenciales por variables de entorno.
- El CI corre los tests contra H2 y contra PostgreSQL real.

## Alternativas consideradas

- **Flyway o Liquibase**: versionan cada cambio con scripts SQL y permiten renombrar o borrar columnas con control. Se descartó por ahora para que el esquema salga directamente de las entidades. Si más adelante hay cambios de esquema delicados con datos reales, se puede adoptar Flyway partiendo del esquema actual (`baselineOnMigrate`).
- **MongoDB**: los datos no son documentos sueltos, son relaciones con totales que deben cuadrar.

## Consecuencias

- No hay archivos SQL que mantener; la entidad JPA es la única fuente del esquema.
- `update` no borra ni renombra columnas: un renombre deja la columna vieja, que se quita a mano.
- Nunca usar `create` o `create-drop` fuera de los tests.
- Hay que programar respaldos (`pg_dump`).
