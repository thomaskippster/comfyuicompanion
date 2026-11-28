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

RUN useradd -u 1001 -m -s /bin/bash appuser && chown -R appuser:appuser /app

# Copy the built jar from the builder stage
COPY --from=builder --chown=appuser:appuser /app/target/comfyuicompanion.jar app.jar

USER appuser

# Set volume for external models mapping (so we don't copy huge models into the image)
VOLUME /models

EXPOSE 12345

# Shell form so COMPANION_SERVER_HOST can override the loopback bind for container publish.
ENTRYPOINT java -Djava.awt.headless=true -Dcompanion.server.host=${COMPANION_SERVER_HOST:-127.0.0.1} -jar app.jar
