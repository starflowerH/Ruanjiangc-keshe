#!/usr/bin/env bash
set -euo pipefail
cd /home/xiaoyuyu/work/zhaosheng/backend
set -a
. ./.env
set +a
mysql -h 127.0.0.1 -u miniprogram -p"$DB_PASSWORD" miniprogram <<'SQL'
CREATE TABLE IF NOT EXISTS forum_comment_like (
  id INT NOT NULL AUTO_INCREMENT,
  comment_id INT NOT NULL,
  user_id INT NOT NULL,
  user_type VARCHAR(20) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_comment_liker (comment_id, user_id, user_type),
  KEY idx_comment_like_comment (comment_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
SQL
echo COMMENT_LIKE_TABLE_OK
