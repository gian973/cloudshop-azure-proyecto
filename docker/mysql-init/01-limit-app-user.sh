#!/bin/sh
# MySQL can source this file; keep shell options local to the initializer.
(
set -eu
mysql --user=root --password="$MYSQL_ROOT_PASSWORD" <<'SQL'
REVOKE ALL PRIVILEGES, GRANT OPTION FROM 'cloudshop_app'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE ON `cloudshop_demo`.* TO 'cloudshop_app'@'%';
SQL
)
