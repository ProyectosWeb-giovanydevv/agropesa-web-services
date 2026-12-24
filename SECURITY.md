# Security Policy

## Supported versions

| Version | Supported |
|---|---|
| 1.1.x | Yes |
| 1.0.x | No |

## Reporting a vulnerability

Do not open a public issue. Contact the maintainer through a private message on GitHub (or use *Security → Report a vulnerability* in the repository) and include:

- what you found and how to reproduce it,
- which data or features are affected.

You will receive a response within 7 days.

## Deployment best practices

- Change `JWT_SECRET` (at least 32 random characters) and `DB_PASSWORD`, and never commit the `.env` file.
- Use a strong and unique `PLATFORM_ADMIN_PASSWORD`: that account manages every company.
- Serve the API over HTTPS only, and restrict `CORS_ALLOWED_ORIGINS` to the frontend domain.
- Keep `SWAGGER_ENABLED=false` in production.
- Do not expose the PostgreSQL port to the internet.
- Schedule daily database backups and test restoring them.
