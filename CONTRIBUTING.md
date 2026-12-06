# Cómo contribuir

Gracias por querer mejorar AgroPesa. Estas reglas mantienen el proyecto ordenado.

## Preparar el entorno

1. Instala JDK 25 (o usa Docker).
2. Clona el repositorio y corre `./mvnw verify`. Debe terminar en `BUILD SUCCESS`.
3. Crea la base `agropesa` en tu PostgreSQL local y levanta la API con el perfil `dev` (ver el README, sección IntelliJ IDEA) o con `docker compose up -d --build`.

## Ramas

- `main` siempre está lista para desplegar.
- Trabaja en una rama corta desde `main`: `feat/registro-adelantos`, `fix/merma-negativa`, `docs/adr-reportes`.
- Abre un pull request hacia `main`. El CI debe pasar antes de unir.

## Commits

Usamos [Conventional Commits](https://www.conventionalcommits.org/es/v1.0.0/):

```
feat(purchases): permitir pesas en jabas de 25 kg
fix(ventas): no contar ventas anuladas en el stock
docs(adr): registrar decisión sobre reportes
test(fabrica): cubrir merma con varios lotes
refactor(shared): extraer redondeo de Dinero
```

Tipos: `feat`, `fix`, `docs`, `test`, `refactor`, `perf`, `build`, `ci`, `chore`. El alcance es el módulo (`accounts`, `partners`, `catalog`, `purchases`, `sales`, `inventory`, `reports`, `shared`).

## Reglas de arquitectura

- Cada módulo tiene `domain`, `application` e `infrastructure`. El dominio no importa Spring, JPA ni nada de otro módulo.
- Un módulo no usa clases internas de otro: lo consulta por un puerto en su capa de aplicación y un adaptador ACL en su infraestructura.
- Las reglas de negocio viven en los agregados y objetos de valor, no en los controladores.
- Nada se borra de compras ni ventas: se anula con motivo.
- Montos con `Dinero` o `PrecioPorKilo` y pesos con `Kilos`, nunca `double`.
- Las fechas se obtienen del `Clock` inyectado (hora de Perú), nunca de `LocalDateTime.now()` directo.

## Base de datos

- Las tablas las crea Hibernate desde las entidades JPA (`ddl-auto=update`). Un cambio de tabla se hace en la entidad `*Jpa`.
- `update` agrega tablas y columnas, pero no borra ni renombra columnas: si renombras un campo, la columna vieja queda y hay que quitarla a mano en la base.
- Nunca uses `create` o `create-drop` en dev ni prod: borran los datos.
- Escribe SQL compatible con PostgreSQL y con H2 en modo PostgreSQL (los tests usan H2); el CI prueba ambos.
- La configuración va en `application.properties` (común), `application-dev.properties` y `application-prod.properties`. Nada secreto se escribe en esos archivos: va en variables de entorno.

## Tests

- Regla de negocio nueva: test unitario del agregado o del objeto de valor.
- Endpoint nuevo o cambiado: cubrirlo en `FullApiFlowTest` o en un test de API nuevo.
- `./mvnw verify` debe pasar en local antes del pull request.

## API y documentación

- Si cambia la API, actualiza `docs/API.md`, regenera `docs/openapi.json` (con la app corriendo: `curl localhost:8080/v3/api-docs > docs/openapi.json`) y anota el cambio en `CHANGELOG.md` bajo **Sin publicar**.
- Si tomas una decisión de arquitectura, agrega un ADR en `docs/adr` copiando la plantilla.

## Publicar una versión

1. Mueve lo de **Sin publicar** a una versión nueva en `CHANGELOG.md` y actualiza `<version>` en `pom.xml`.
2. Crea el tag: `git tag v1.1.0 && git push origin v1.1.0`.
3. GitHub Actions publica la imagen `ghcr.io/<usuario>/<repo>:1.1.0`.

## Idioma

- **Código en inglés**: clases, paquetes, variables, métodos, comentarios, Javadoc, rutas y campos de la API, tablas, columnas, variables de entorno y claves de configuración.
- **Lo que ve el usuario en español**: mensajes de error (`detail`), títulos y columnas de reportes, PDF y Excel.
- Ver [ADR 0013](docs/adr/0013-codigo-en-ingles-interfaz-en-espanol.md).
