# UML diagrams (PlantUML)

| File | What it shows |
|---|---|
| [01-modulos.puml](01-modulos.puml) | Modules of the monolith and their dependencies |
| [02-capas.puml](02-capas.puml) | Clean Architecture layers inside a module |
| [03-dominio-compras.puml](03-dominio-compras.puml) | Purchase aggregate, lines per grade and weighings |
| [04-dominio-ventas.puml](04-dominio-ventas.puml) | Sale aggregate, settled lots, shrinkage and carry-over |
| [05-dominio-cuentas-socios-catalogo.puml](05-dominio-cuentas-socios-catalogo.puml) | Company, account, partners, catalog and manual shrinkage |
| [06-secuencia-registrar-compra.puml](06-secuencia-registrar-compra.puml) | Registering a purchase from end to end |
| [07-secuencia-venta-fabrica.puml](07-secuencia-venta-fabrica.puml) | Factory sale and shrinkage calculation |
| [08-secuencia-login-google.puml](08-secuencia-login-google.puml) | Google sign-in |
| [09-estados.puml](09-estados.puml) | States of a purchase, a factory fruit lot and a partner |
| [10-modelo-datos.puml](10-modelo-datos.puml) | Database tables and relationships |

## How to view them

- **VS Code**: *PlantUML* extension (jebbs.plantuml), then `Alt+D` on the file.
- **IntelliJ IDEA**: *PlantUML Integration* plugin.
- **Online**: paste the content into https://www.plantuml.com/plantuml.
- **Generate PNG or SVG** (requires Java):

```bash
java -jar plantuml.jar -tsvg docs/uml/*.puml
```
