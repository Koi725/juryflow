# Deployment

How to run JuryFlow on one Linux server with Docker, behind nginx with TLS. The files are in [`deploy/`](../deploy):

| File | Purpose |
|---|---|
| `deploy/docker-compose.prod.yml` | PostgreSQL + API server. The database has no published port; the server listens on `127.0.0.1` only. |
| `deploy/.env.prod.example` | Every setting, with notes. Copy to `deploy/.env.prod`. |
| `deploy/nginx/juryflow.conf.example` | nginx site: HTTPS, upload limit, `X-Forwarded-For`. |
| `scripts/db-dump.sh`, `scripts/db-restore.sh` | Backups, final delivery, restore. |

The development stack (`docker-compose.yml`, `.env`) is separate and unchanged in purpose. Do not use it in production: it publishes the database port.

## Requirements

- A Linux server with about 2 GB RAM and 10 GB disk (the stack is limited to roughly 1.2 GB: server 768 MB, database 384 MB).
- Docker Engine with the Compose plugin (`docker compose version`).
- nginx and certbot on the host (`apt install nginx certbot python3-certbot-nginx`).
- A DNS name for the API, for example `api.juryflow.example.org`, pointing at the server. Ports 80 and 443 open; nothing else.

## First deployment

```bash
git clone <repository-url> /opt/juryflow && cd /opt/juryflow

cp deploy/.env.prod.example deploy/.env.prod
chmod 600 deploy/.env.prod
$EDITOR deploy/.env.prod       # see the checklist below
```

Fill in at least:

- `POSTGRES_PASSWORD`: a long random value (`openssl rand -base64 32`).
- `ADMIN_USERNAME`, `ADMIN_PASSWORD` (8+ characters), `ADMIN_EMAIL`, `ADMIN_FULL_NAME`: the first administrator.
- `CORS_ALLOWED_ORIGINS`: only needed for browser-based clients; the JavaFX desktop client sends no `Origin` and is not affected.
- `TRUSTED_PROXIES`: see "Find the proxy address" below.

Start it:

```bash
docker compose -f deploy/docker-compose.prod.yml --env-file deploy/.env.prod up -d --build
docker compose -f deploy/docker-compose.prod.yml --env-file deploy/.env.prod ps
curl -s http://127.0.0.1:8080/api/health        # {"status":"UP","database":"UP","version":"1.2.0"}
```

Flyway creates the schema on the first start. All containers restart automatically after a reboot (`restart: unless-stopped`).

To avoid typing the two flags every time:

```bash
export COMPOSE_FILE=deploy/docker-compose.prod.yml COMPOSE_ENV_FILES=deploy/.env.prod
docker compose ps
```

## nginx and TLS

```bash
sudo cp deploy/nginx/juryflow.conf.example /etc/nginx/sites-available/juryflow
sudo sed -i 's/api.juryflow.example.org/api.your-domain.org/g' /etc/nginx/sites-available/juryflow
sudo ln -s /etc/nginx/sites-available/juryflow /etc/nginx/sites-enabled/juryflow
```

The example refers to certificate files that do not exist yet, so nginx would refuse to load it. Get the certificate first:

```bash
sudo certbot certonly --webroot -w /var/www/html -d api.your-domain.org
sudo nginx -t && sudo systemctl reload nginx
curl -s https://api.your-domain.org/api/health
```

(If nginx cannot start because of the missing files, temporarily comment out the whole `listen 443` server block, reload, run certbot, and put the block back.) Certbot installs a timer that renews the certificate; check it with `sudo certbot renew --dry-run`.

Things the site already does:

- Sends `X-Forwarded-For` as the real peer address (`$remote_addr`), replacing anything the client sent.
- `client_max_body_size 27m`: the server limit is `DELIVERABLE_MAX_SIZE` (25 MB) plus multipart overhead (request limit 26 MB). If you change `DELIVERABLE_MAX_SIZE`, change this line too, or nginx answers `413` before the API can.
- Serves only `/api/`; everything else is `404`. The web client is static and is hosted separately.

### Find the proxy address

The API rate-limits failed logins per client address. Behind nginx every request arrives from nginx, so the API must read `X-Forwarded-For`, and it does that only for peers listed in `TRUSTED_PROXIES`.

The container does not see `127.0.0.1` as the peer: a connection to the published port arrives from the Docker bridge gateway. Find it:

```bash
docker network inspect "$(docker compose ps -q server | xargs docker inspect -f '{{range $k,$v := .NetworkSettings.Networks}}{{$k}}{{end}}')" \
  -f '{{range .IPAM.Config}}{{.Subnet}} {{.Gateway}}{{end}}'
```

Put that subnet (for example `172.18.0.0/16`) into `TRUSTED_PROXIES` and restart the server. The example value `172.16.0.0/12` covers all default Docker subnets and is safe, because that port is bound to `127.0.0.1`: only processes on the host can reach it. Never list public address ranges.

If `TRUSTED_PROXIES` is empty or wrong, nothing breaks, but all clients share one counter (the proxy's), so 20 failed logins from anyone lock out everybody for 15 minutes. Check it after deploying, against the server directly (this is what nginx does):

```bash
# 4 failures from "client" 203.0.113.1 are fine; with LOGIN_MAX_FAILURES_PER_ADDRESS=4 the 5th is blocked,
# while another client address through the same proxy is not. Use the default 20 in production: loop to 21.
for i in 1 2 3 4 5; do curl -s -o /dev/null -w '%{http_code} ' -X POST http://127.0.0.1:8080/api/auth/login \
  -H 'Content-Type: application/json' -H 'X-Forwarded-For: 203.0.113.1' -d "{\"username\":\"nobody$i\",\"password\":\"x\"}"; done; echo
```

Expected with the limit lowered to 4 for the test: `401 401 401 401 429`, and `401` for a request with `X-Forwarded-For: 203.0.113.2`. If the fifth request is `401`, the peer address is not in `TRUSTED_PROXIES` (the header is being ignored): fix the subnet and restart. Remember to restore the limit afterwards.

## First-run checklist

1. `curl https://api.your-domain.org/api/health` returns `UP`.
2. Log in as the bootstrap admin (`ADMIN_USERNAME` / `ADMIN_PASSWORD`). The admin is created **only when the users table is empty**, on the first start.
3. **Change the admin password** right away (`POST /api/me/password`, or the client's change-password screen). Then remove `ADMIN_PASSWORD` from `deploy/.env.prod` and restart the server: the variable is not needed again.
4. Create the other professors and mark who is an administrator. Do not share the admin account.
5. `CORS_ALLOWED_ORIGINS` is only relevant for browser-based clients (scheme and host, no path, no trailing slash). The JavaFX desktop client is not a browser and needs no entry.
6. `SPRING_PROFILES_ACTIVE` is **empty**. The `demo` profile creates users with a shared password and must never run on real data.
7. Make a first backup (below) and check that the file is not empty.
8. `docker compose ps` shows `db` and `server` as `healthy`. Reboot the server once and check that they come back.

## Updating to a new version

```bash
cd /opt/juryflow
./scripts/db-dump.sh      # with COMPOSE_FILE/ENV_FILE set as in "Backup" below: always back up first
git pull
docker compose -f deploy/docker-compose.prod.yml --env-file deploy/.env.prod up -d --build
docker compose -f deploy/docker-compose.prod.yml --env-file deploy/.env.prod logs --tail 50 server
curl -s http://127.0.0.1:8080/api/health        # "version" shows which release is running
```

Database migrations (Flyway) run when the new server starts; they only move forward. To go back to an older version, restore the backup made before the update **and** check out the older code.

New settings are listed in `deploy/.env.prod.example`; compare it with your `deploy/.env.prod` after each update. A missing optional setting uses its default.

The server restarts in a few seconds; logged-in users keep their login (tokens are in the database). Failed-login counters are in memory and reset.

## Backup and restore

The database is the only state: users, projects, deliverable files (stored in the database) and grades.

```bash
export COMPOSE_FILE=deploy/docker-compose.prod.yml ENV_FILE=deploy/.env.prod
./scripts/db-dump.sh
# Dump written: /home/deploy/juryflow-backups/juryflow-20260901T101500Z.sql (1234567 bytes)
```

- Files go to `~/juryflow-backups` by default (outside the repository); change it with `BACKUP_DIR`. The files are created readable only by you. They contain personal data and password hashes: do not email them or commit them.
- The dump is a plain SQL file made with `pg_dump --clean --if-exists`, so it can be restored over a database that already has data. This is also the file to hand over as the final delivery of the database.
- Automatic daily backup (keep 14 days):

  ```cron
  30 2 * * *  cd /opt/juryflow && COMPOSE_FILE=deploy/docker-compose.prod.yml ENV_FILE=deploy/.env.prod ./scripts/db-dump.sh && find "$HOME/juryflow-backups" -name 'juryflow-*.sql' -mtime +14 -delete
  ```

  Copy the directory off the server as well (another machine or object storage); a backup on the same disk does not survive losing the disk.

Restore:

```bash
./scripts/db-restore.sh ~/juryflow-backups/juryflow-20260901T101500Z.sql
```

The script shows the file and the database, then asks you to **type the database name**. It stops the server, replaces the data in one transaction (a broken dump changes nothing), and starts the server again. Make a fresh dump first if the current data might still be needed.

Restoring on a new server: do the first deployment (without creating anything else), run the restore, and the admin and all data come from the dump. The Flyway history is part of the dump, so the server does not migrate twice.

## Operations

- Logs: `docker compose logs -f server` (rotated: 5 files of 10 MB per container).
- Resources: `docker stats`. The server is capped at 768 MB (heap 65%), the database at 384 MB. Raise `mem_limit` in `deploy/docker-compose.prod.yml` if the server is killed (`docker inspect` shows `OOMKilled`). Change JVM flags with `JAVA_OPTS` in the env file.
- Disk: deliverables live in the database; a 25 MB file per student per milestone adds up. Watch `docker system df -v` and the volume size.
- Security: only ports 22, 80 and 443 should be reachable. Both containers drop all capabilities; the server's filesystem is read-only and it runs as a non-root user.
- Failed-login counters are kept in the memory of **one** server process. Do not run two server containers behind a load balancer without changing that.
- The server image is built on the server itself (`--build`, about 440 MB with the JRE and the application). Remove old images with `docker image prune`.

## Without Docker

Docker Compose (above) stays the way to run a production server. For a single computer, a demonstration or the Windows installer you can run the server JAR directly against a local PostgreSQL. You need Java 21 and PostgreSQL 15 or newer (16 is tested).

**1. Create the role and the database** (once; `psql` as the PostgreSQL superuser, on Windows the "SQL Shell (psql)" from the PostgreSQL installer):

```sql
CREATE ROLE juryflow LOGIN PASSWORD 'choose-a-password';
CREATE DATABASE juryflow OWNER juryflow;
```

Flyway creates the tables when the server starts; nothing else is needed in the database.

**2. Get the JAR.** From the source: `cd server && ./mvnw -B package -DskipTests` produces `server/target/juryflow-server.jar` (on Windows `mvnw.cmd`). The Windows installer contains the same file in `<install folder>\server\juryflow-server.jar`.

**3. Configure and start.** Copy `scripts/server.env.example` to `scripts/server.env`, edit it and run the script:

```bash
./scripts/start-server.sh            # macOS / Linux
scripts\start-server.bat             :: Windows (cmd or double-click)
curl -s http://127.0.0.1:8080/api/health     # {"status":"UP","database":"UP","version":"1.2.0"}
```

The scripts find Java through `JAVA_HOME` or `PATH`, read `server.env` next to them (`JURYFLOW_ENV_FILE` names another file; variables already set in the environment win) and run `java -jar juryflow-server.jar`. Pass the JAR path as the first argument if it is somewhere else. Stop the server with Ctrl+C.

| Variable | Default | Meaning |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/juryflow` | JDBC URL of the database |
| `DB_USER` / `DB_PASSWORD` | `juryflow` / empty | Database role |
| `SERVER_PORT` | `8080` | HTTP port |
| `SERVER_ADDRESS` | all interfaces | Set `127.0.0.1` to accept connections from this computer only |
| `ADMIN_USERNAME`, `ADMIN_PASSWORD`, `ADMIN_EMAIL`, `ADMIN_FULL_NAME` | empty | First administrator, created only when the database has no users |
| `SPRING_PROFILES_ACTIVE` | empty | `demo` seeds sample data and needs `DEMO_PASSWORD` |
| `DEMO_PASSWORD` | empty | Shared password of the demo accounts (8+ characters) |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:3000,app://juryflow` | Browser origins allowed to call the API (the JavaFX client is not a browser and does not need it) |
| `DELIVERABLE_MAX_SIZE`, `TOKEN_TTL` | `25MB`, `8h` | Upload limit, login lifetime |

Backups: `scripts/db-dump.sh` expects the Docker stack; with a local PostgreSQL use `pg_dump -U juryflow juryflow > juryflow.sql` and `psql -U juryflow juryflow < juryflow.sql` on an empty database.

## Windows installer (standalone app)

The installer (`JuryFlow-1.2.0.msi`, built by `client-fx/packaging/build-installer.ps1` or by the "Windows installer" workflow) installs the JavaFX client together with the server JAR and a Java runtime, so no Java is needed on the computer. The msi installs **per user** by default (`%LOCALAPPDATA%\JuryFlow`, no administrator prompt); `build-installer.ps1 -PerMachine` builds a Program Files variant. `msiexec /i JuryFlow-1.2.0.msi /qn` installs silently, `msiexec /x` removes it.

PostgreSQL is **not** bundled: install it (see "Without Docker", step 1) before the first start. The installed `juryflow.properties` (in the install folder) has `mode=local`: the app starts its own server on `127.0.0.1:8080`, waits for `/api/health` and stops the server when it closes. Set the database and the first administrator in that file (or put your own copy in a folder of your choice and start with `JURYFLOW_CONFIG` or `--config=<path>`); every key is explained in the file. To use a Docker or remote server instead, set `mode=remote` and `server.url`. The server log is `%APPDATA%\JuryFlow\logs\server.log`. More in `client-fx/packaging/README.md`.

## Release version

The release is the `<version>` in `server/pom.xml` (1.2.0). It is shown by `GET /api/health` (`version`) and is part of the build, so after an update `curl .../api/health` tells you which release is really running. Change it in `pom.xml` for the next release; there is no other place to edit.
