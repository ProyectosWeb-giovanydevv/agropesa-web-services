# Diagramas UML (PlantUML)

| Archivo | Qué muestra |
|---|---|
| [01-modulos.puml](01-modulos.puml) | Módulos del monolito y cómo dependen entre sí |
| [02-capas.puml](02-capas.puml) | Capas de Clean Architecture dentro de un módulo |
| [03-dominio-compras.puml](03-dominio-compras.puml) | Agregado Compra, líneas por calidad y pesajes |
| [04-dominio-ventas.puml](04-dominio-ventas.puml) | Agregado Venta, lotes liquidados y merma |
| [05-dominio-cuentas-socios-catalogo.puml](05-dominio-cuentas-socios-catalogo.puml) | Empresa, cuenta, socios, catálogo y merma manual |
| [06-secuencia-registrar-compra.puml](06-secuencia-registrar-compra.puml) | Registro de una compra de punta a punta |
| [07-secuencia-venta-fabrica.puml](07-secuencia-venta-fabrica.puml) | Venta de la pasa a fábrica y cálculo de merma |
| [08-secuencia-login-google.puml](08-secuencia-login-google.puml) | Inicio de sesión con Google |
| [09-estados.puml](09-estados.puml) | Estados de compra, lote de pasa y socio |
| [10-modelo-datos.puml](10-modelo-datos.puml) | Tablas y relaciones de la base de datos |

## Cómo verlos

- **VS Code**: extensión *PlantUML* (jebbs.plantuml), luego `Alt+D` sobre el archivo.
- **IntelliJ IDEA**: plugin *PlantUML Integration*.
- **En línea**: pega el contenido en https://www.plantuml.com/plantuml.
- **Generar PNG o SVG** (requiere Java):

```bash
java -jar plantuml.jar -tsvg docs/uml/*.puml
```
