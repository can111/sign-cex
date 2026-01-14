# Local Testing Guide

## 1. Prerequisites
### Java 17
We rely on **SDKMAN** for managing Java versions.
```bash
# Install SDKMAN
curl -s "https://get.sdkman.io" | bash
source "$HOME/.sdkman/bin/sdkman-init.sh"

# Install Java 17 (Temurin)
sdk install java 17.0.9-temurin
sdk use java 17.0.9-temurin
```

### Docker & Docker Compose
Ensure Docker Desktop (Mac) or Docker Engine (Linux) is running.

## 2. Database Setup (PostgreSQL)
We use a Dockerized PostgreSQL instance for local development.

```bash
# Start Postgres
docker run --name cex-postgres \
  -e POSTGRES_USER=postgres \
  -e POSTGRES_PASSWORD=postgres \
  -e POSTGRES_DB=cex_db \
  -p 5432:5432 \
  -d postgres:15
```

## 3. Testing Logic Locally (SoftHSM Simulation)
Since physical HPVS/HSM hardware is not available on a MacBook, we use the `dev` profile which activates `SoftHSMService`. This uses a local software-based HSM to simulate key operations, allowing you to test the **API layer, Database persistence, and Key Metadata logic**.

### Setup SoftHSM (Mac)
```bash
brew install softhsm
mkdir -p /tmp/tokens
export SOFTHSM2_CONF=$(pwd)/config/softhsm2.conf
softhsm2-util --init-token --slot 0 --label "SimToken" --pin 1234 --so-pin 1234
```

### Run Application
```bash
# Point to your local libsofthsm2.so (paths vary by OS/Architecture)
export PKCS11_LIBRARY_PATH=/opt/homebrew/lib/softhsm/libsofthsm2.so

./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

## 4. Testing gRPC Calls (Split Architecture Simulation)
To test the actual gRPC calls used in the `cex` profile without real hardware, you have two options:

### Option A: IBM Z Crypto Emulator (Recommended for Integrators)
If you have access to the IBM Z Crypto Emulator container (`ibm-z-crypto-emulator`), run it locally:
```yaml
# docker-compose-emulator.yml
services:
  grep11-server:
    image: ibm-z-crypto-emulator:latest
    ports:
      - "12358:12358"
    environment:
      - MASTER_KEY=...
```
Then run the app with profile `cex`:
```bash
export CEX_HSM_HOST=localhost
export CEX_HSM_PORT=12358
./mvnw spring-boot:run -Dspring-boot.run.profiles=cex
```

### Option B: Unit Tests with Mock gRPC
We have implemented logic that abstracts the gRPC stub. Run unit tests to verify the interactions:
```bash
./mvnw test
```
*Note: The project compiles the gRPC stubs automatically.*

## 5. Full Stack Simulation (Docker Compose)
To run the full app stack (Database + App) locally using SoftHSM:

**`docker-compose-local.yml`**
```yaml
version: '3.8'
services:
  postgres:
    image: postgres:15
    environment:
      POSTGRES_DB: cex_db
      POSTGRES_PASSWORD: postgres
    ports:
      - "5432:5432"

  app:
    build: . # Uses default Dockerfile (multi-stage)
    environment:
      - SPRING_PROFILES_ACTIVE=dev
      - DB_URL=jdbc:postgresql://postgres:5432/cex_db
      - PKCS11_LIBRARY_PATH=/usr/lib/softhsm/libsofthsm2.so
      - PKCS11_PIN=1234
    ports:
      - "8080:8080"
    depends_on:
      - postgres
```
*Note: You may need to mount the SoftHSM directory or install SoftHSM in the container for the `dev` profile to work inside Docker.*
