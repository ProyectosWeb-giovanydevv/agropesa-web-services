# 0011. Java 25 and Spring Boot 4

- Status: Accepted
- Date: 2026-12-04

## Context

A new portfolio project with no legacy code.

## Decision

Use **Java 25** (LTS) and **Spring Boot 4.1** (Spring Framework 7, Jakarta EE 11), with the Maven Wrapper.

## Consequences

- Modern records, pattern matching and `switch` expressions throughout the code.
- `eclipse-temurin:25` base images.
- Some libraries changed packages in Boot 4 (for example the Web MVC test starters), so the migration notes must be reviewed when upgrading.
