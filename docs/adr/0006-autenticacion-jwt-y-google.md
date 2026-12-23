# 0006. Self-issued JWTs and Google sign-in

- Status: Accepted
- Date: 2026-12-04

## Context

The first version has a single administrator per company. Users must be able to sign in with email and password, and also with Google. The frontend is an Angular SPA.

## Decision

- The API issues its own **HS256 JWT** (12 hours) with the `sub` (account) and `companyId` claims, using the Spring Security Resource Server.
- Passwords hashed with **BCrypt** (cost 12).
- **Google**: the frontend obtains an ID token from Google Identity Services and sends it to `POST /api/v1/auth/google`. The API verifies it against Google's JWKS (signature, issuer, expiration, and audience = `GOOGLE_CLIENT_ID`) and issues its own JWT. If the client ID is not configured, it responds with `503 GOOGLE_NOT_CONFIGURED`.

## Alternatives considered

- **Keycloak or another identity provider**: more features, but one more service to maintain.
- **Cookie-based sessions**: a valid option, but a token makes it simpler to host the frontend and backend on different domains.

## Consequences

- The server is stateless; signing out means deleting the token on the client.
- Tokens cannot be revoked immediately; their short lifetime mitigates this. If there are several users in the future, refresh tokens and roles will be considered.
