# Modelo C4 (Structurizr DSL)

[workspace.dsl](workspace.dsl) describe AgroPesa en los niveles del [modelo C4](https://c4model.com):

| Vista | Qué muestra |
|---|---|
| Contexto | Administrador, agricultores, compradores, fábrica, Google Identity y GitHub |
| Contenedores | Aplicación web (Angular), API (Spring Boot) y PostgreSQL |
| Componentes | Los módulos del monolito modular y cómo se integran (ACL, puertos, evento) |
| Despliegue | VPS con docker compose, proxy con HTTPS, backend y base de datos |

## Cómo verlo

Con Docker, desde la raíz del backend:

```bash
docker run -it --rm -p 8081:8080 -v "$PWD/docs/c4:/usr/local/structurizr" structurizr/lite
```

Abre http://localhost:8081. También puedes pegar el archivo en https://structurizr.com/dsl.

El archivo se validó con el parser oficial `structurizr-dsl`.
