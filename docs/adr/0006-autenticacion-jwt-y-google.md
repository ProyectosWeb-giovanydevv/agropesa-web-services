# 0006. JWT propio y login con Google

- Estado: Aceptada
- Fecha: 2026-12-04

## Contexto

La versión 1 tiene un solo administrador por empresa. Se pidió entrar con correo y contraseña y también con Google. El frontend es una SPA en Angular.

## Decisión

- La API emite su propio **JWT HS256** (12 horas) con los claims `sub` (cuenta) y `companyId`, usando el Resource Server de Spring Security.
- Contraseñas con **BCrypt** (costo 12).
- **Google**: el frontend obtiene un ID token con Google Identity Services y lo envía a `POST /api/auth/google`. La API lo verifica contra las JWKS de Google (firma, emisor y audiencia = `GOOGLE_CLIENT_ID`) y emite su propio JWT. Si el Client ID no está configurado, responde `503 GOOGLE_NOT_CONFIGURED`.

## Alternativas consideradas

- **Keycloak u otro proveedor**: más funciones pero otro servicio que mantener.
- **Sesiones con cookie**: válido, pero el token simplifica separar frontend y backend en dominios distintos.

## Consecuencias

- Sin estado en el servidor; cerrar sesión es borrar el token en el cliente.
- No hay revocación inmediata de tokens: la duración corta lo mitiga. Si en el futuro hay varios usuarios, se evaluará refresh tokens y roles.
