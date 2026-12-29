#!/usr/bin/env bash
# Prepares a fresh Ubuntu 22.04/24.04 EC2 instance for SmartSchool ERP (Docker, Nginx, Certbot, firewall).
# Usage: sudo ./install-ubuntu.sh school.example.com admin@example.com
set -euo pipefail

DOMAIN="${1:?Usage: install-ubuntu.sh <domain> <email>}"
EMAIL="${2:?Usage: install-ubuntu.sh <domain> <email>}"
APP_DIR=/opt/smartschool

apt-get update
apt-get -y upgrade
apt-get install -y ca-certificates curl gnupg ufw nginx certbot python3-certbot-nginx unattended-upgrades

# Docker Engine + Compose plugin (official repository)
install -m 0755 -d /etc/apt/keyrings
curl -fsSL https://download.docker.com/linux/ubuntu/gpg | gpg --dearmor -o /etc/apt/keyrings/docker.gpg
chmod a+r /etc/apt/keyrings/docker.gpg
echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.gpg] https://download.docker.com/linux/ubuntu $(. /etc/os-release && echo "$VERSION_CODENAME") stable" \
  > /etc/apt/sources.list.d/docker.list
apt-get update
apt-get install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
systemctl enable --now docker

# Firewall: SSH + HTTP/HTTPS only. MySQL (3306) and the app port (8080) stay closed.
ufw allow OpenSSH
ufw allow 'Nginx Full'
ufw --force enable

# Application directory
mkdir -p "$APP_DIR" /var/backups/smartschool
chmod 750 "$APP_DIR" /var/backups/smartschool

# Nginx
cp "$(dirname "$0")/../nginx/rate-limit.conf" /etc/nginx/conf.d/rate-limit.conf
cp "$(dirname "$0")/../nginx/smartschool-proxy.conf" /etc/nginx/snippets/smartschool-proxy.conf
sed "s/school.example.com/${DOMAIN}/g" "$(dirname "$0")/../nginx/smartschool.conf" > /etc/nginx/sites-available/smartschool
# Start with HTTP only so certbot can validate, then certbot rewrites the TLS paths.
mkdir -p /var/www/certbot
ln -sf /etc/nginx/sites-available/smartschool /etc/nginx/sites-enabled/smartschool
rm -f /etc/nginx/sites-enabled/default
if [ ! -f "/etc/letsencrypt/live/${DOMAIN}/fullchain.pem" ]; then
  # Temporary self-contained HTTP server block for the first certificate
  cat > /etc/nginx/sites-enabled/smartschool <<NGINX
server { listen 80; server_name ${DOMAIN}; location /.well-known/acme-challenge/ { root /var/www/certbot; } location / { return 200 'ok'; } }
NGINX
  nginx -t && systemctl reload nginx
  certbot certonly --webroot -w /var/www/certbot -d "$DOMAIN" --email "$EMAIL" --agree-tos --non-interactive
  ln -sf /etc/nginx/sites-available/smartschool /etc/nginx/sites-enabled/smartschool
fi
nginx -t && systemctl reload nginx

# systemd unit for the compose stack
cp "$(dirname "$0")/../systemd/smartschool.service" /etc/systemd/system/smartschool.service
systemctl daemon-reload
systemctl enable smartschool.service

echo "Done. Copy docker-compose.yml, Dockerfile, pom.xml, certificates/, src/ and .env to $APP_DIR, then: systemctl start smartschool"
