#!/bin/sh
set -eu
mysql --user=root --password="$MYSQL_ROOT_PASSWORD" <<'SQL'
REVOKE ALL PRIVILEGES ON `cloudshop_demo`.* FROM 'cloudshop_app'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE ON `cloudshop_demo`.* TO 'cloudshop_app'@'%';
SQL
