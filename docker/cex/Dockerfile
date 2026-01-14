# CEX (LinuxONE/EP11) - RHEL/UBI tabanlı runtime
ARG RUNTIME_IMAGE=registry.access.redhat.com/ubi9/openjdk-17-runtime:latest

# ==== Builder: Maven ile jar üretimi ====
FROM maven:3.9.9-eclipse-temurin-17 AS builder

WORKDIR /workspace

# Bağımlılık cache için önce pom.xml
COPY pom.xml ./
RUN mvn -q -e -DskipTests dependency:go-offline

# Kaynakları kopyala ve paketle
COPY src ./src
RUN mvn -q -DskipTests package

# ==== Runtime: UBI OpenJDK 17 ====
FROM ${RUNTIME_IMAGE}

WORKDIR /app

# Uygulama JAR'ını kopyala
COPY --from=builder /workspace/target/*.jar /app/app.jar

# Uygulama portu
EXPOSE 8080

# PKCS#11 modülleri için gerekli Java bayrakları
ENTRYPOINT ["java", "--add-exports=jdk.crypto.cryptoki/sun.security.pkcs11=ALL-UNNAMED", "--add-modules=jdk.crypto.cryptoki", "-jar", "/app/app.jar"]
