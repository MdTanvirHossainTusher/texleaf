# ── Stage 1: Build ──────────────────────────────────────────────────────────
FROM gradle:8.14.4-jdk21 AS build
WORKDIR /workspace
COPY settings.gradle build.gradle ./
COPY src ./src
RUN gradle clean bootJar --no-daemon

# ── Stage 2: Runtime ─────────────────────────────────────────────────────────
FROM eclipse-temurin:21-jre-alpine AS runtime
WORKDIR /app

RUN apk add --no-cache curl ca-certificates && \
    addgroup -S appgroup && adduser -S appuser -G appgroup

# Tectonic LaTeX engine (static musl binary) + writable data dirs
COPY tools/tectonic /app/tools/tectonic
RUN chmod +x /app/tools/tectonic && \
    mkdir -p /data/projects /data/cache && \
    chown -R appuser:appgroup /data

COPY --from=build /workspace/build/libs/*.jar app.jar

USER appuser

ENV JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0" \
    APP_STORAGE_ROOT=/data/projects \
    LATEX_ENGINE=/app/tools/tectonic \
    XDG_CACHE_HOME=/data/cache

EXPOSE 8080

ENTRYPOINT ["sh", "-c", "java ${JAVA_OPTS} -jar /app/app.jar"]
