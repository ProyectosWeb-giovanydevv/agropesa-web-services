# 0013. Código en inglés, interfaz en español

- Estado: Aceptada
- Fecha: 2026-12-04

## Contexto

La versión 1.0.0 tenía el código en español (`Compra`, `kilosTotales`, `/api/v1/compras`). El dueño del proyecto quiere
un código profesional que cualquier programador pueda leer y que use el vocabulario estándar de las librerías y de la
industria. Los usuarios del sistema, en cambio, son de un acopio en Perú y todo lo que leen debe estar en español.

## Decisión

- Todo el código va en inglés: paquete `pe.agropesa`, clases, métodos, variables, comentarios y Javadoc, rutas y
  campos JSON de la API, códigos de error, tablas y columnas, variables de entorno y claves de `application*.properties`.
- Todo lo que ve el usuario sigue en español: el `detail` de los errores, los textos de los reportes en JSON, PDF y
  Excel, y la interfaz del frontend.
- Vocabulario acordado con el frontend: `purchase`, `sale`, `grade` (calidad), `weighing` (pesa), `kilograms`,
  `pricePerKg`, `containerType` `BOX`/`CRATE` (caja/jaba), `factoryDestination` (pasa), `lot` (lote),
  `shrinkage` (merma), `cancel`/`CANCELLED` (anular), `supplier`/`buyer`/`factory`.

## Alternativas consideradas

- **Mantener el español**: más cercano al negocio, pero mezcla idiomas con Spring y Java y es menos legible para otros
  programadores.
- **Internacionalizar ya (i18n)**: se deja para más adelante; los textos al usuario están concentrados en las
  excepciones de dominio y en `ReportService`, lo que facilita moverlos a `messages.properties` cuando haga falta.

## Consecuencias

- La v1.1.0 cambia todas las rutas y campos de la API (ver la tabla del final de `docs/API.md`). El frontend se adapta
  una sola vez.
- Las tablas se llaman distinto que en la 1.0.0: una base creada con la 1.0.0 no se migra; se empieza con una base nueva.
