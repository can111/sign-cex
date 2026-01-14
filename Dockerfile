# Multi-stage build for CEX Signature Service
ARG RUNTIME_IMAGE=eclipse-temurin:17-jdk-jammy

# Build stage
FROM maven:3.9.9-eclipse-temurin-17 AS builder
WORKDIR /workspace

# Copy Maven configuration
COPY pom.xml ./
COPY .mvn ./.mvn
COPY mvnw ./

# Download dependencies
RUN mvn -q -e -DskipTests dependency:go-offline

# Copy source code and build
COPY src ./src
RUN mvn -q -DskipTests package

# Runtime stage
FROM ${RUNTIME_IMAGE}

# Set working directory
WORKDIR /app

# Create app user for security
RUN groupadd -r appuser && useradd -r -g appuser appuser

# Copy built JAR
COPY --from=builder /workspace/target/cex-signature-service-*.jar /app/app.jar

# Create logs directory
RUN mkdir -p /app/logs && chown appuser:appuser /app/logs

# CEX specific: Install curl for health checks
RUN apt-get update && apt-get install -y curl && rm -rf /var/lib/apt/lists/*

# Set environment defaults
ENV SPRING_PROFILES_ACTIVE=cex
ENV JAVA_OPTS="-XX:+UseG1GC -Xmx1g -Xms512m"

# Expose application port
EXPOSE 8080

# Switch to app user
USER appuser

# Health check
HEALTHCHECK --interval=30s --timeout=10s --retries=3 --start-period=60s \
  CMD curl -f http://localhost:8080/actuator/health || exit 1

# Start command with CEX-specific JVM parameters
CMD ["sh", "-c", "exec java \
  --add-exports=jdk.crypto.cryptoki/sun.security.pkcs11=ALL-UNNAMED \
  --add-modules=jdk.crypto.cryptoki \
  -Djava.security.debug=${JAVA_SECURITY_DEBUG:-} \
  -Djava.library.path=${JAVA_LIBRARY_PATH:-/usr/lib64:/usr/lib64/pkcs11} \
  -Dsun.security.pkcs11.allowSingleThreadedModules=true \
  -Dsun.security.pkcs11.disableKeyExtraction=true \
  $JAVA_OPTS \
  -jar /app/app.jar"]
