# C4 model (Structurizr DSL)

[workspace.dsl](workspace.dsl) describes AgroPesa at the levels of the [C4 model](https://c4model.com):

| View | What it shows |
|---|---|
| Context | Administrator, farmers, buyers, factory, Google Identity and GitHub |
| Containers | Web application (Angular), API (Spring Boot) and PostgreSQL |
| Components | The modules of the modular monolith and how they integrate (ACLs, ports, event) |
| Deployment | Frontend on Cloudflare Pages; Caddy (HTTPS), backend, database and backups with Docker Compose on a Google Cloud VM |

## How to view it

With Docker, from the backend root:

```bash
docker run -it --rm -p 8081:8080 -v "$PWD/docs/c4:/usr/local/structurizr" structurizr/lite
```

Open http://localhost:8081. You can also paste the file into https://structurizr.com/dsl.
