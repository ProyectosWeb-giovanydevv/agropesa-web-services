# 0011. Java 25 y Spring Boot 4

- Estado: Aceptada
- Fecha: 2026-12-04

## Contexto

Proyecto nuevo y de portafolio, sin código heredado.

## Decisión

Usar **Java 25** (LTS) y **Spring Boot 4.1** (Spring Framework 7, Jakarta EE 11), con Maven Wrapper.

## Consecuencias

- Records, pattern matching y `switch` modernos en todo el código.
- Imágenes base `eclipse-temurin:25`.
- Algunas librerías cambiaron de paquete en Boot 4 (por ejemplo los starters de test de Web MVC); hay que revisar las notas de migración al actualizar.
