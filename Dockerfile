# syntax=docker/dockerfile:1.7
# ---------- Stage 1: build with Maven and JDK 25 ----------
FROM eclipse-temurin:25-jdk AS build
WORKDIR /app
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline
COPY src/ src/
RUN ./mvnw -B -q package -DskipTests \
    && java -Djarmode=tools -jar target/agropesa-api-1.1.0.jar extract --layers --launcher --destination target/extracted

# ---------- Stage 2: small image with the JRE only ----------
FROM eclipse-temurin:25-jre
RUN apt-get update && apt-get install -y --no-install-recommends curl && apt-get clean \
    && groupadd --system app && useradd --system --gid app --home-dir /app app
WORKDIR /app
# Separate layers: dependencies rarely change, so Docker reuses them between versions.
COPY --from=build --chown=app:app /app/target/extracted/dependencies/ ./
COPY --from=build --chown=app:app /app/target/extracted/spring-boot-loader/ ./
COPY --from=build --chown=app:app /app/target/extracted/snapshot-dependencies/ ./
COPY --from=build --chown=app:app /app/target/extracted/application/ ./
USER app
ENV SPRING_PROFILES_ACTIVE=prod \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError -Duser.timezone=America/Lima"
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
  CMD curl -fsS http://localhost:8080/actuator/health/readiness > /dev/null || exit 1
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
