#!/bin/bash
# Runs once, the first time MySQL starts with an empty data volume.
# Creates one schema and one application user per service (database-per-service).
set -e
for svc in auth wallet market order portfolio ipo notification integration; do
  mysql -uroot -p"$MYSQL_ROOT_PASSWORD" <<SQL
CREATE DATABASE IF NOT EXISTS mx_${svc} CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER IF NOT EXISTS 'mx_${svc}_app'@'%' IDENTIFIED BY '${APP_DB_PASSWORD}';
GRANT ALL PRIVILEGES ON mx_${svc}.* TO 'mx_${svc}_app'@'%';
SQL
  echo "Created schema mx_${svc} and user mx_${svc}_app"
done
mysql -uroot -p"$MYSQL_ROOT_PASSWORD" -e "FLUSH PRIVILEGES;"
