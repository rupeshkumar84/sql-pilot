#!/usr/bin/env bash
# Runs once when the Codespace is created: database, login password, build.
set -euo pipefail
cd "$(dirname "$0")/.."

sudo apt-get update -qq
sudo apt-get install -y -qq mysql-client >/dev/null

export MYSQL_PWD=codespace-only-root
until mysqladmin -h127.0.0.1 -uroot ping --silent; do sleep 2; done
# inside the container network the client is not "localhost", so the accounts are opened to any host;
# the MySQL port itself is never exposed outside the Codespace
cat database/01_create_database.sql database/02_schema.sql database/03_seed_data.sql \
  | sed "s/'localhost'/'%'/g" | mysql -h127.0.0.1 -uroot --default-character-set=utf8mb4

if [ ! -f backend/.env ]; then
  cp backend/.env.example backend/.env
  # a random web login for every Codespace, never the demo password
  sed -i "s/^APP_PASSWORD=.*/APP_PASSWORD=$(openssl rand -hex 8)/" backend/.env
fi

(cd backend && mvn -q -DskipTests package)
(cd frontend && npm ci --no-audit --no-fund)
