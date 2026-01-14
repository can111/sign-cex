## Database Optional Mode

The application can operate without a database. When `app.db.enabled=false` (or `APP_DB_ENABLED=false`), the service skips all DB interactions and signs directly via HSM.

### Enabling/Disabling

- Application property: `app.db.enabled` (default: true)
- Environment variable: `APP_DB_ENABLED` (default: true)

### Docker Compose (Profiles)

Tek bir compose dosyası ve profiller kullanılır:

- SoftHSM (DB açık): `--profile softhsm` ve env file `docker/env/softhsm.env`
- CEX: `--profile cex` ve `ENV_FILE=../env/cex.env`

Örnek:
```bash
# SoftHSM
docker compose -f docker/compose/compose.yaml --profile softhsm up -d

# CEX
ENV_FILE=../env/cex.env docker compose -f docker/compose/compose.yaml --profile cex up -d
```



