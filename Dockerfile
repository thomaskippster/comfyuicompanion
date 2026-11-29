# Build Stage
FROM maven:3.9.6-eclipse-temurin-21 AS builder
WORKDIR /app
COPY pom.xml .
# Download dependencies first to cache them
RUN mvn dependency:go-offline

COPY src ./src
# Compile the application skipping tests to speed up the build
RUN mvn clean package -DskipTests

# Run Stage
FROM eclipse-temurin:21-jre-jammy
WORKDIR /app

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && useradd -u 1001 -m -s /bin/bash appuser \
    && chown -R appuser:appuser /app

# Copy the built jar from the builder stage
COPY --from=builder --chown=appuser:appuser /app/target/comfyuicompanion.jar app.jar

USER appuser

# Set volume for external models mapping (so we don't copy huge models into the image)
VOLUME /models

EXPOSE 12345

# curl is installed above. Every route, including /api/v1/health, requires the bearer
# token, so an anonymous probe answers 401. 401 or 200 means the process is up.
HEALTHCHECK --interval=30s --timeout=10s --start-period=20s --retries=3 \
    CMD sh -c 'code=$(curl -s -o /dev/null -w "%{http_code}" http://127.0.0.1:12345/api/v1/health || true); [ "$code" = "200" ] || [ "$code" = "401" ]'

# exec replaces the shell so java is PID 1 and receives SIGTERM.
# Default bind is loopback. Do not set COMPANION_SERVER_HOST=0.0.0.0.
ENTRYPOINT ["sh", "-c", "exec java -Djava.awt.headless=true -Dcompanion.server.host=${COMPANION_SERVER_HOST:-127.0.0.1} -jar app.jar"]
