# Deployment guide: one Google Cloud VM

This guide runs the whole system on a single VM with Docker Compose:

```
Internet ──► Caddy (80/443, HTTPS) ──► frontend (Nginx) ──► backend (Spring Boot) ──► PostgreSQL
                                                                                         ▲
                                                                       backup (daily dump)
```

Only Caddy is reachable from the internet. The files are in [`deploy/`](../deploy).

**Commands in this guide run on the VM**, not on your PC, unless stated otherwise.

## 1. Prepare the VM in Google Cloud

You need an **e2-small** VM (2 GB of RAM) with **Ubuntu 24.04 LTS (x86/64)** and a **20 GB** boot disk. If you already created it, check these points.

1. **Allow web traffic.** Open *Compute Engine > VM instances*, select the VM, click **Edit**, and under *Networking > Firewalls* tick **Allow HTTP traffic** and **Allow HTTPS traffic**. Save.
2. **Reserve the IP address.** Otherwise it changes when the VM stops. Go to *VPC network > IP addresses*, find the external address used by the VM, open its menu and choose **Promote to static IP address**. Write this IP down.
3. **Check the disk size.** Google's default is 10 GB, which is too tight for building the images. If yours is smaller than 20 GB, go to *Compute Engine > Disks*, open the disk, click **Edit**, enter 20 and save. Then restart the VM: Ubuntu expands the file system on startup.

## 2. Connect by SSH

In *VM instances*, click the **SSH** button next to the VM. A terminal opens in the browser.

```bash
sudo apt update && sudo apt upgrade -y
df -h /        # the size should be about 20 GB
```

If the upgrade asks for a restart, run `sudo reboot` and connect again after a minute.

## 3. Add 2 GB of swap

The builds need more memory than the VM has. Swap uses the disk as extra memory.

```bash
sudo fallocate -l 2G /swapfile
sudo chmod 600 /swapfile
sudo mkswap /swapfile
sudo swapon /swapfile
echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab
free -h        # the Swap row should show 2.0Gi
```

## 4. Install Docker

These are the steps from the [official Docker documentation](https://docs.docker.com/engine/install/ubuntu/).

Add Docker's repository:

```bash
sudo apt install -y ca-certificates curl git
sudo install -m 0755 -d /etc/apt/keyrings
sudo curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
sudo chmod a+r /etc/apt/keyrings/docker.asc

sudo tee /etc/apt/sources.list.d/docker.sources <<EOF
Types: deb
URIs: https://download.docker.com/linux/ubuntu
Suites: $(. /etc/os-release && echo "${UBUNTU_CODENAME:-$VERSION_CODENAME}")
Components: stable
Architectures: $(dpkg --print-architecture)
Signed-By: /etc/apt/keyrings/docker.asc
EOF
```

Install Docker Engine and the Compose plugin:

```bash
sudo apt update
sudo apt install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
```

Allow your user to run Docker without `sudo` (this gives the user root-level privileges on the VM):

```bash
sudo usermod -aG docker $USER
```

**Close the SSH window and connect again** so the change takes effect. Then check it:

```bash
docker run --rm hello-world
docker compose version
```

## 5. Clone both repositories side by side

The folders must be named `backend` and `frontend`. The commands use the `develop` branch; replace it if you deploy from another one.

```bash
mkdir -p ~/agropesa && cd ~/agropesa
git clone -b develop https://github.com/ProyectosWeb-giovanydevv/agropesa-web-services.git backend
git clone -b develop https://github.com/ProyectosWeb-giovanydevv/agropesa-web-application.git frontend
```

Everything you deploy must be pushed to that branch first, including the `deploy` folder.

## 6. Configure the `.env` file

```bash
cd ~/agropesa/backend/deploy
cp .env.example .env
chmod 600 .env
openssl rand -hex 24       # copy the output: this is DB_PASSWORD
openssl rand -base64 48    # copy the output: this is JWT_SECRET
nano .env
```

| Variable | What to enter |
|---|---|
| `DOMAIN` | The public address, without `https://` (see below) |
| `DB_PASSWORD` | The first generated value |
| `JWT_SECRET` | The second generated value |
| `GOOGLE_CLIENT_ID` | Your Google client ID, or empty to disable Google sign-in (see [section 8](#8-google-sign-in-optional)) |

The other variables work as they are. In nano, save with `Ctrl+O`, `Enter`, and exit with `Ctrl+X`.

**Choosing `DOMAIN`:**

- **Without a domain:** write the static IP with dashes, followed by `.sslip.io`. For the IP `203.0.113.10`, use `203-0-113-10.sslip.io`. It is free and needs no registration.
- **With your own domain:** create an `A` record that points to the static IP, wait until it resolves, and use that name (for example `app.your-domain.pe`).

Set `DB_PASSWORD` before the first start. PostgreSQL stores it when the database is created, and changing `.env` later does not change it.

## 7. Start the system

The first time, build the images one at a time so the VM does not run out of memory. This can take a while on a small VM.

```bash
cd ~/agropesa/backend/deploy
docker compose -f docker-compose.prod.yml build backend
docker compose -f docker-compose.prod.yml build frontend
docker compose -f docker-compose.prod.yml up -d --build
```

Check the result:

```bash
docker compose -f docker-compose.prod.yml ps
```

`db`, `backend` and `frontend` should be `healthy`; `caddy` and `backup` should be `Up`. Open `https://DOMAIN` in the browser and create the administrator account.

### Logs

```bash
docker compose -f docker-compose.prod.yml logs -f backend    # Ctrl+C to exit
docker compose -f docker-compose.prod.yml logs --tail 50 caddy
```

### If something fails

| Symptom | What to check |
|---|---|
| The page does not open | HTTP and HTTPS are allowed in the VM (step 1), and `DOMAIN` matches the static IP |
| Certificate error | `logs caddy`. Port 80 must be open and `DOMAIN` must resolve to the VM |
| `backend` is `unhealthy` or restarts | `logs backend`. Usually a missing variable or a `DB_PASSWORD` changed after the first start |
| A build stops with `Killed` | Swap is missing (step 3) |
| `no space left on device` | `df -h /`, then `docker image prune -f` and `docker builder prune -f` |
| Error 502 | The backend is still starting. If it stays, run `docker compose -f docker-compose.prod.yml restart frontend` |

## 8. Google sign-in (optional)

1. In the Google Cloud console, open *APIs & Services > Credentials* and select the OAuth 2.0 client ID (type *Web application*).
2. Under **Authorized JavaScript origins**, add `https://DOMAIN` with your real address and no trailing slash. Save. If Google does not accept the `sslip.io` address, use your own domain.
3. Set the client ID in **both** places:
   - `GOOGLE_CLIENT_ID` in `deploy/.env` on the VM.
   - `googleClientId` in the frontend file `src/environments/environment.ts`. Change it on your PC, commit it and push it. The client ID is public, not a secret.
4. Update the system as described below.

## 9. Update to a new version

Push the changes from your PC, then on the VM:

```bash
cd ~/agropesa/backend && git pull
cd ~/agropesa/frontend && git pull
cd ~/agropesa/backend/deploy
docker compose -f docker-compose.prod.yml build backend
docker compose -f docker-compose.prod.yml build frontend
docker compose -f docker-compose.prod.yml up -d
docker compose -f docker-compose.prod.yml restart caddy backup
docker image prune -f
```

The site is unavailable for a short time while the backend restarts. The data is kept.

Restarting `caddy` and `backup` loads any change in `Caddyfile` or `backup.sh`. It also creates a new backup.

## 10. Backups

The `backup` service saves a compressed dump in `~/agropesa/backend/deploy/backups` when it starts and then every 24 hours. It deletes dumps older than 14 days.

```bash
cd ~/agropesa/backend/deploy
docker compose -f docker-compose.prod.yml logs --tail 20 backup
docker compose -f docker-compose.prod.yml exec backup ls -lh /backups
```

**Keep a copy outside the VM.** If the disk is lost, these backups are lost with it. To download one, make a copy that your user can read:

```bash
sudo install -m 600 -o $USER backups/agropesa-YYYYMMDD-HHMMSS.sql.gz ~/
```

Then use **Download file** in the SSH window and enter the file name.

### Restore a backup

> **Warning:** this replaces the entire current database. Anything recorded after the backup is lost.

Run the commands one by one and stop if any of them fails.

1. Create a backup of the current state and wait for the `Backup created` message (`Ctrl+C` to exit the log):

   ```bash
   cd ~/agropesa/backend/deploy
   docker compose -f docker-compose.prod.yml restart backup
   docker compose -f docker-compose.prod.yml logs -f --tail 5 backup
   ```

2. Choose the file to restore, and check that it is valid (no output means it is fine):

   ```bash
   docker compose -f docker-compose.prod.yml exec backup ls -lh /backups
   FILE=agropesa-YYYYMMDD-HHMMSS.sql.gz
   docker compose -f docker-compose.prod.yml exec backup gzip -t /backups/$FILE
   ```

3. Stop the API and recreate an empty database:

   ```bash
   docker compose -f docker-compose.prod.yml stop backend
   docker compose -f docker-compose.prod.yml exec db sh -c 'dropdb --force -U "$POSTGRES_USER" agropesa && createdb -U "$POSTGRES_USER" agropesa'
   ```

4. Load the backup and start the API:

   ```bash
   docker compose -f docker-compose.prod.yml exec -T backup gunzip -c /backups/$FILE | docker compose -f docker-compose.prod.yml exec -T db sh -c 'psql -q -v ON_ERROR_STOP=1 --single-transaction -U "$POSTGRES_USER" -d agropesa'
   docker compose -f docker-compose.prod.yml start backend
   docker compose -f docker-compose.prod.yml restart frontend
   ```

## Stop the system

```bash
docker compose -f docker-compose.prod.yml down
```

The data stays in the Docker volumes. **Never add `-v`**: that option deletes the database.
