# Architecture Summary

## Overview: Split Architecture
Our architecture isolates the **Business Logic** from the **Cryptographic Core** to achieve a Zero Trust model leveraging IBM's Confidential Computing.

- **OCP Layer (OpenShift Container Platform)**: Hosts the Java Spring Boot application. It handles REST APIs, authentication, business rules, and communicates with the database (PostgreSQL).
- **HPVS Layer (Hyper Protect Virtual Servers)**: A highly secure, isolated environment running on IBM LinuxOne (s390x). It hosts the **Grep11 (gRPC EP11)** server and the physical Hardware Security Module (HSM).

## Benefits of Confidential Computing
1.  **Memory Isolation**: The HPVS instance is memory-encrypted at the hardware level. Cloud administrators (or OCP admins) cannot dump the memory to retrieve keys.
2.  **No Direct HSM Access**: Unlike standard "Device Plugin" models where the container gets raw access to version `/dev/z90crypt`, our OCP containers ONLY speak **gRPC**. They never touch the kernel crypto drivers directly.
3.  **Attestation**: The HPVS image is signed and verified at boot time.

## The Firewall Role of HPVS
In this architecture, the HPVS instance acts as a **Cryptographic Firewall**:
- **Inbound**: It only accepts encrypted gRPC traffic on a specific port (12358).
- **Control**: Even if the OCP layer is compromised (e.g., shell injection), the attacker only gets access to the *client credentials* to ask the HSM to sign things. They **cannot** extract the private keys because the keys are wrapped by the HSM Master Key (which never leaves the HSM card) and the `grep11` server enforces `CKA_EXTRACTABLE=false`.
- **Isolation**: The private keys exist in transient memory only within the HPVS enclave during the brief moment of use, protected by Secure Execution.

## Technology Stack
- **Language**: Java 17 (Eclipse Temurin / Semeru)
- **Framework**: Spring Boot 3.x
- **Communication**: gRPC (Google Remote Procedure Call) with Protobuf
- **Database**: PostgreSQL 15 (Metadata only; no private key material)
- **Hardware**: IBM LinuxOne (s390x)
- **HSM Interface**: IBM Enterprise PKCS#11 (EP11) over gRPC (Grep11)

## Data Flow
1.  **Key Generation**: App requests key gen -> gRPC -> HPVS -> HSM generates key -> Returns **Wrapped Key Blob** (encrypted key) -> App stores Blob in Postgres.
2.  **Signing**: App retrieves Blob from Postgres -> gRPC (sends Blob + Data) -> HPVS -> HSM unwraps Blob with Master Key, Signs Data, destroys transient key -> Returns Signature.
