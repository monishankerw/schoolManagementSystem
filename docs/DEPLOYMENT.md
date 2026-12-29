# Deploying SmartSchool ERP on AWS EC2

This guide deploys the application with Docker Compose (app + MySQL 8) behind Nginx with a free Let's Encrypt
certificate on an Ubuntu EC2 instance. An alternative using Amazon RDS for MySQL is described at the end.

## 1. Architecture

```
Internet ──443──▶ Nginx (TLS, rate limit) ──127.0.0.1:8080──▶ Spring Boot app (Docker)
                                                              │ internal Docker network
                                                              ▼
                                                           MySQL 8 (Docker volume, never exposed)
```

* Only ports 22, 80 and 443 are open. MySQL and port 8080 are not reachable from the internet.
* All secrets live in `/opt/smartschool/.env` (`chmod 600`), never in Git.

## 2. Create the EC2 instance

1. Launch **Ubuntu Server 24.04 LTS**, instance type **t3.small** (2 GB RAM; minimum for app + MySQL).
   For more than ~800 students or heavy reporting use **t3.medium**.
2. Storage: 30 GB gp3, encrypted.
3. Security group (inbound):

   | Port | Source | Purpose |
   |------|--------|---------|
   | 22 | Your office IP only (x.x.x.x/32) | SSH |
   | 80 | 0.0.0.0/0, ::/0 | HTTP → HTTPS redirect, certificate validation |
   | 443 | 0.0.0.0/0, ::/0 | HTTPS |

   Do **not** open 3306 or 8080.
4. Allocate an **Elastic IP** and associate it with the instance.
5. In your DNS provider (or Route 53) create an `A` record `school.example.com → <Elastic IP>`.
6. Attach an IAM role with `CloudWatchAgentServerPolicy` (and `s3:PutObject` on your backup bucket if you
   want off-site backups).

## 3. Prepare the server

```bash
ssh -i key.pem ubuntu@school.example.com
sudo mkdir -p /opt/smartschool && sudo chown ubuntu /opt/smartschool
# from your machine: copy the project
scp -i key.pem -r pom.xml Dockerfile docker-compose.yml .env.example src deploy ubuntu@school.example.com:/opt/smartschool/
# on the server:
cd /opt/smartschool
sudo ./deploy/scripts/install-ubuntu.sh school.example.com you@example.com
```

The script installs Docker, Nginx, Certbot and UFW, issues the certificate, installs the Nginx site and the
`smartschool` systemd unit.

## 4. Configure secrets

```bash
cd /opt/smartschool
cp .env.example .env
chmod 600 .env
nano .env        # set DB_PASSWORD, MYSQL_ROOT_PASSWORD, APP_ADMIN_PASSWORD, JWT_SECRET, COOKIE_SECURE=true
```

Generate strong values with `openssl rand -base64 24` (and `openssl rand -base64 48` for `JWT_SECRET`).
Keep `JWT_SECRET` stable: changing it signs everyone out of the API. All instances behind a load balancer must
share the same value. Set `SPRING_PROFILES_ACTIVE=prod` in production: it refuses to start
while a required setting is missing (the `demo` and `dev` profiles load sample data).

## 5. Start

```bash
sudo systemctl start smartschool
sudo docker compose ps
sudo docker compose logs -f app      # wait for "Started SchoolApplication"
curl -fs http://127.0.0.1:8080/actuator/health
```

Open `https://school.example.com`, sign in as the bootstrap admin, **change the password** (profile menu), then
fill in Settings → School profile and academic year. Flyway creates and upgrades the schema automatically.

### Email
Set `APP_BASE_URL=https://school.example.com` and the credentials of one provider in `.env` (see
[EMAIL.md](EMAIL.md)), restart, then choose the provider under Administration → Email → Settings and send a test.
Outbound SMTP: AWS blocks port 25 on EC2 by default; the app uses port **587**, which is open. For Amazon SES use the
same region as the instance and request production access. Run the email worker on every instance (claims are
atomic) or set `MAIL_WORKER_ENABLED=false` on all but one.

## 6. HTTPS renewal

Certbot installs a systemd timer. Verify with `sudo certbot renew --dry-run`. Add a reload hook:

```bash
echo -e '#!/bin/sh\nsystemctl reload nginx' | sudo tee /etc/letsencrypt/renewal-hooks/deploy/reload-nginx.sh
sudo chmod +x /etc/letsencrypt/renewal-hooks/deploy/reload-nginx.sh
```

## 7. Backups

```bash
sudo crontab -e
# daily at 01:30, keep 14 days, upload to S3 (optional)
30 1 * * * S3_BUCKET=s3://my-school-backups/smartschool /opt/smartschool/deploy/scripts/backup-mysql.sh >> /var/log/smartschool-backup.log 2>&1
```

Create the S3 bucket with *Block all public access*, default encryption and a lifecycle rule (e.g. move to
Glacier after 30 days, delete after 365). Restore with `deploy/scripts/restore-mysql.sh <file>`.
Also enable **EBS snapshots** with Amazon Data Lifecycle Manager (daily, 7 retained).

## 8. Monitoring with CloudWatch

```bash
wget https://amazoncloudwatch-agent.s3.amazonaws.com/ubuntu/amd64/latest/amazon-cloudwatch-agent.deb
sudo dpkg -i amazon-cloudwatch-agent.deb
sudo /opt/aws/amazon-cloudwatch-agent/bin/amazon-cloudwatch-agent-config-wizard
```

Collect memory/disk metrics and the logs `/var/log/nginx/*.log` and `/var/log/smartschool-backup.log`.
Docker app logs: configure the `awslogs` log driver for the `app` service or ship `docker compose logs`.
Recommended alarms: CPU > 80% for 10 min, memory > 85%, disk > 80%, `StatusCheckFailed`, and a Route 53 health
check on `https://school.example.com/actuator/health`.

## 9. CI/CD with GitHub Actions

`.github/workflows/ci-cd.yml` runs `mvn verify` on every push/PR and, on `main`, copies the sources to the server
and rebuilds the container. Configure repository secrets `EC2_HOST`, `EC2_USER`, `EC2_SSH_KEY` and a
`production` environment with required reviewers. Allow SSH from GitHub runners only if acceptable for you; a safer
alternative is AWS Systems Manager Run Command or self-hosted runners.

## 10. Alternative: Amazon RDS for MySQL

1. Create RDS MySQL 8 (db.t4g.micro, 20 GB gp3, encryption on, automated backups 7 days, **Public access: No**),
   in the same VPC. Its security group allows 3306 **only from the EC2 security group**.
2. Remove the `db` service from `docker-compose.yml` (or run the WAR with `deploy/systemd/smartschool-jar.service`).
3. Set `DB_URL=jdbc:mysql://<rds-endpoint>:3306/school_management?sslMode=REQUIRED&serverTimezone=Asia/Kolkata`.

## 10a. Render (or another container host) with a hosted MySQL

1. Create a **Web Service** from the repository; Render builds the `Dockerfile`. Health check path: `/actuator/health/readiness`.
2. Set the environment: `SPRING_PROFILES_ACTIVE=prod`, `DB_URL=jdbc:mysql://<host>:<port>/<db>?sslMode=VERIFY_IDENTITY`,
   `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `APP_BASE_URL=https://<your address>`, `APP_SUPER_ADMIN_PASSWORD`,
   `FORWARD_HEADERS_STRATEGY=framework`, and the mail settings from [EMAIL.md](EMAIL.md).
3. Aiven's certificate (`certificates/aiven-truststore.p12`) is part of the image, so nothing more is needed for that database.
   For another database with its own certificate authority, import its CA into a PKCS12 truststore, add it as a secret file and set
   `DB_TRUSTSTORE_URL=file:/etc/secrets/truststore.p12` and `TRUSTSTORE_PASSWORD`.

When the start fails with **Communications link failure**, read the last `Caused by` line in the log:

| Last cause | What to correct |
| --- | --- |
| `Path does not chain with any of the trust anchors` | The certificate is not configured: deploy the current version, or set `DB_TRUSTSTORE_URL` |
| `UnknownHostException` | The host name in `DB_URL` |
| `Connection refused` | `DB_URL` points to `localhost`, or to the wrong port |
| `Connect timed out` | The port is missing in `DB_URL`, or the database's IP allowlist does not include the server |

Pictures and documents are kept in the database, so no disk is needed and they survive every deployment.

## 10b. Upgrading to version V103 or later

The migration renames roles: the former platform *owner* becomes `SUPER_ADMIN` and a school's *administrator* becomes `OWNER`.
**Back up the database, stop every running copy of the old version, then start the new one.** An old copy would treat school
owners as platform owners. The code for the administrator's sign-in changes from `OWNER` to `PLATFORM`; bookmarks to
`/owner/schools` become `/admin/schools`. API clients have to use the new paths and role names.

## 11. Estimated monthly AWS cost (ap-south-1 Mumbai, on-demand, approximate)

| Item | Option | ~USD / month |
|------|--------|--------------|
| EC2 | t3.small (2 vCPU, 2 GB) | 15 |
| EC2 | t3.medium (2 vCPU, 4 GB) | 30 |
| EBS | 30 GB gp3 | 2.5 |
| Elastic IP | attached to running instance (public IPv4 charge) | 3.6 |
| EBS snapshots | ~10 GB incremental | 0.5 |
| S3 backups | < 5 GB | 0.2 |
| CloudWatch | basic agent metrics + 5 GB logs | 3–5 |
| Data transfer | first 100 GB/month out free | 0 |
| RDS (optional) | db.t4g.micro + 20 GB | 15–18 |
| **Total** | single instance with Docker MySQL | **≈ 25** |
| **Total** | EC2 + RDS | **≈ 40–45** |

Prices change; check the AWS Pricing Calculator. A 1-year Savings Plan cuts EC2 cost by ~30–40%.

## 12. Security checklist

* SSH: key-based only (`PasswordAuthentication no`), restricted source IP, or use SSM Session Manager.
* `unattended-upgrades` enabled (installed by the script).
* `JWT_SECRET` is at least 32 random bytes and never committed; rotate it if it may have leaked (all API tokens
  are then invalidated).
* Nginx throttles `/login`, `/register`, `/forgot-password` and `/api/auth/*`.
* SMTP credentials live only in `.env`; rotate the Gmail App Password / Brevo key / SES SMTP credentials if exposed.
* `.env` permissions 600; rotate passwords yearly and when staff leave.
* `COOKIE_SECURE=true` behind HTTPS; HSTS is set by Nginx.
* MySQL never published; RDS not publicly accessible.
* Backups encrypted and tested by restoring to a scratch instance every quarter.
* Review Admin → Audit logs regularly; disable accounts of staff who leave (Users & roles).

## Database speed

Page time is roughly *round trips to MySQL x network delay*. Check the delay first; it matters more than any setting:

- Run the app and MySQL in the **same cloud region**. About 1 ms per trip instead of 80 ms makes every page fast.
- Keep the driver settings in `application.properties` (`auto-commit=false`, `useLocalSessionState`,
  `readOnlyPropagatesToServer=false`, `rewriteBatchedStatements`, ...). They remove about four trips per transaction.
- Auto-commit is off: code that writes through `JdbcTemplate` must run inside `@Transactional`, or the write is lost.
- School profile, current year and branding are cached for 60 seconds. Changes made in the app show at once on that
  server and within a minute on others. A change made directly in MySQL also takes up to a minute to show.
- `PageQueryBudgetIT` opens every page and fails when one needs too many queries or transactions.
