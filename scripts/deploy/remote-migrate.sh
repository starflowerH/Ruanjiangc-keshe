#!/usr/bin/env bash
set -euo pipefail

cd /home/xiaoyuyu/work/zhaosheng/backend
set -a
. ./.env
set +a

mysql_cmd=(mysql -u miniprogram -p"${DB_PASSWORD}" miniprogram)

has_contact_column="$(${mysql_cmd[@]} -Nse "SHOW COLUMNS FROM promo_team" | awk '$1 == "captain_contact_phone" { print 1 }')"
if [[ -z "${has_contact_column}" ]]; then
  "${mysql_cmd[@]}" < src/main/resources/db/captain_contact.sql
fi

"${mysql_cmd[@]}" < src/main/resources/db/forum_comment_like.sql
"${mysql_cmd[@]}" < src/main/resources/db/report_comment_target.sql

${mysql_cmd[@]} -Nse "SHOW TABLES" | grep -qx 'forum_comment_like'
${mysql_cmd[@]} -Nse "DESCRIBE promo_team" | awk '$1 == "captain_contact_phone" { found = 1 } END { exit !found }'
${mysql_cmd[@]} -Nse "DESCRIBE forum_report" | awk '$1 == "target_type" { found = 1 } END { exit !found }'

echo "DATABASE_MIGRATION_OK"
