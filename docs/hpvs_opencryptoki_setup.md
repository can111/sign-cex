# HPVS + Containerized openCryptoki/EP11 Setup Guide

## 1. Host (Server) Side Setup

1. **Check APQNs (Domain 7)**  
   ```bash
   lszcrypt .0007
   ```

2. **Create config & token store directories**  
   ```bash
   sudo mkdir -p /etc/opencryptoki
   sudo mkdir -p /var/lib/opencryptoki
   ```

3. **Copy configuration files to host**  
   - `/etc/opencryptoki/opencryptoki.conf`  
   - `/etc/opencryptoki/ep11tok.conf`

4. **Set permissions**  
   ```bash
   sudo chown -R root:root /etc/opencryptoki
   sudo chown -R root:root /var/lib/opencryptoki
   sudo chmod 755 /etc/opencryptoki
   sudo chmod 700 /var/lib/opencryptoki
   ```

---

## 2. Container Responsibilities

- Packages: `opencryptoki`, `opencryptoki-ep11tok`, `libep11`, `pkcsslotd`, `openjdk-17`  
- Run `pkcsslotd` inside container  
- Use host mounts for:
  - `/etc/opencryptoki` → **read-only**
  - `/var/lib/opencryptoki` → **read-write**
  - `/dev/z90crypt` → **device**

---

## 3. Example docker-compose.yml

```yaml
services:
  app:
    image: your/java-ep11-app:latest
    privileged: true          # for initial testing, restrict later
    devices:
      - "/dev/z90crypt:/dev/z90crypt"
    volumes:
      - "/etc/opencryptoki:/etc/opencryptoki:ro"
      - "/var/lib/opencryptoki:/var/lib/opencryptoki"
    environment:
      PKCS11_LIB: "/usr/lib/s390x-linux-gnu/opencryptoki/libopencryptoki.so"
    entrypoint: ["/entrypoint.sh"]
    command: ["java","-Dsun.security.pkcs11.config=/opt/app/pkcs11.cfg","-jar","/opt/app/app.jar"]

volumes:
  opencryptoki-store:
```

---

## 4. Container Entrypoint

```sh
#!/bin/sh
set -e

pkcsslotd &; sleep 1
ldd "$PKCS11_LIB" || exit 1
pkcs11-tool --module "$PKCS11_LIB" -L || true

exec "$@"
```

---

## 5. Initial Token Initialization (Run once inside container)

```bash
docker compose exec app bash

pkcsconf -t             # list slots
pkcsconf -I -c 4        # init token (SO PIN + label)
pkcsconf -P -c 4        # change SO PIN
pkcsconf -u -c 4        # init User PIN
pkcsconf -p -c 4        # change User PIN
pkcsconf -m -c 4        # list mechanisms
pkcs11-tool --module "$PKCS11_LIB" -L
```

---

## 6. Java Configuration

**`/opt/app/pkcs11.cfg`:**
```ini
name = ep11
library = /usr/lib/s390x-linux-gnu/opencryptoki/libopencryptoki.so
slot = 4
attributes = compatibility
# pinSource = env:PKCS11_PIN
```

**Run app:**
```bash
java -Dsun.security.pkcs11.config=/opt/app/pkcs11.cfg -jar /opt/app/app.jar
```

---

## 7. Health Check & Troubleshooting

- **No slots visible** → `pkcsslotd` not running or wrong PKCS11_LIB path.  
- **No mechanisms** → `libep11` not installed, APQN allow-list incorrect, or APQN not usable.  
- **PIN issues** → Check `/var/lib/opencryptoki` permissions, use secrets for PIN.  
- **Security hardening** → Drop `privileged`, mount config `:ro`, backup token store.

---

## 8. Summary

- Host only: APQN bind/associate, provide `/dev/z90crypt`, hold config & token store.  
- Container: `opencryptoki + ep11tok + libep11 + pkcsslotd + JDK`.  
- Mount host config + store into container.  
- Initialize token inside container.  
- Run Java app with PKCS#11 provider.
