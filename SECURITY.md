# Política de seguridad

## Versiones con soporte

| Versión | Soporte |
|---|---|
| 1.0.x | Sí |

## Reportar una vulnerabilidad

No abras un issue público. Escribe al mantenedor por mensaje privado en GitHub (o usa *Security → Report a vulnerability* del repositorio) con:

- qué encontraste y cómo reproducirlo,
- qué datos o funciones afecta.

Recibirás respuesta en un plazo de 7 días.

## Buenas prácticas al desplegar

- Cambia `JWT_SECRET` (mínimo 32 caracteres aleatorios) y `DB_PASSWORD`; nunca subas el archivo `.env`.
- Sirve la API solo por HTTPS y limita `CORS_ALLOWED_ORIGINS` al dominio del frontend.
- Deja `SWAGGER_ENABLED=false` en producción.
- No expongas el puerto de PostgreSQL a internet.
- Programa respaldos diarios de la base de datos y prueba restaurarlos.
