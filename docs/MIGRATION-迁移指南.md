# 招生宣传系统 - 部署迁移指南

> 适用对象：将本项目（微信小程序前后端 + 数据库）从当前服务器迁移到甲方的云服务器或本地服务器。
> 本文档基于仓库实际代码与当前服务器真实环境编写，所有路径、端口、命令均与现网一致。

---

## 0. 当前环境快照（迁移前必须对得上）

| 项目 | 当前实测值 |
|---|---|
| OS | Ubuntu 24.04 x86_64 |
| 后端框架 | Spring Boot 3.2.0（`backend/pom.xml` parent） |
| JDK | OpenJDK 17.0.19（`pom.xml` `<java.version>17</java.version>`） |
| 构建工具 | Maven 3.8.7 |
| 打包产物 | `backend/target/miniprogram-1.0.0-SNAPSHOT.jar`（内嵌 Tomcat） |
| 运行端口 | `8090`（`backend/src/main/resources/application.yml` → `server.port`） |
| 服务启动方式 | `nohup java -Xmx512m -jar target/miniprogram-1.0.0-SNAPSHOT.jar > app.log 2>&1 &`（工作目录 `backend/`，**无 systemd，无 docker**） |
| 反向代理 | Nginx，站点 `hynu.site`（含 `www`），80→443 强制跳转，443→`127.0.0.1:8090` |
| SSL 证书 | `/etc/nginx/ssl/hynu.site_bundle.pem` + `/etc/nginx/ssl/hynu.site.key` |
| 数据库 | **MariaDB 10.11.14**（不是 MySQL），库名 `miniprogram`，用户 `miniprogram@localhost` |
| 数据库字符集 | 库默认 `utf8mb4 / utf8mb4_unicode_ci`，服务器级 `utf8mb4 / utf8mb4_general_ci`；`InnoDB` |
| 数据库表数量 | 35 张（`schema.sql` 全量建表 + `backend/src/main/resources/db/` 下 19 个增量迁移脚本累计而来） |
| 数据库连接串 | `jdbc:mysql://localhost:3306/miniprogram?...&serverTimezone=Asia/Shanghai&useSSL=false` |
| 上传文件存储 | 本地磁盘 `{user.dir}/uploads/`（`UploadController` 写入，`SecurityConfig` 映射 `/uploads/**`）；当前工作目录为 `backend/`，即指 `backend/uploads/` |
| 日志 | `backend/app.log`（nohup 输出）+ `backend/logs/backend-*.log` |
| 前端 | uni-app + Vue 3 + Pinia（`package.json`），构建产物 `dist/build/mp-weixin` |
| 前端 API 地址 | `src/config/env.js` 内 `BASE_URL = 'https://hynu.site'`（**写死**） |
| 小程序 AppID | `wxa1ddf4f487f71ff8`（`application.yml` 的 `wechat.miniapp-appid` 与 `scripts/upload-mp.js`） |
| 敏感环境变量 | 见 `backend/.env`：`DB_PASSWORD` / `JWT_SECRET` / `WX_MINIAAPP_SECRET` / `SENTRY_DSN`（**不提交仓库**，`.gitignore` 已排除） |
| 公网依赖 | 微信接口 `https://api.weixin.qq.com`（登录/换手机号/模板消息，见 `AuthService.java`） |

> ⚠️ 本文档中所有密码、密钥仅用占位符 `<...>` 表示，真实值见服务器 `backend/.env`，迁移时应在目标环境**重新生成或迁移时单独传递**，切勿写入仓库。

---

## 1. 迁移决策（基于本项目低并发、演示为主的实际情况）

### 1.1 数据库要不要换？
**结论：不用换，继续用 MariaDB 或换 MySQL 8.0 均可，推荐保持 MariaDB 不动。**
- 现状就是 MariaDB 10.11 + InnoDB + utf8mb4，与 Spring Boot 3.2 默认 `mysql-connector-j` 驱动完全兼容（官方驱动支持 MariaDB 协议）。
- 若甲方强制要求 MySQL：`mysqldump` 导出 → MySQL 8.0 `mysql` 导入即可，建表语句、字符集、InnoDB 均兼容，无需改代码。
- 不建议换 PostgreSQL 等：会改动 `schema.sql`、现有 SQL 方言（`backend/src/main/resources/db/*.sql`、Mapper 里的 `@Select` 原生 SQL），成本高、收益为零。

### 1.2 服务器怎么选？
**结论：低并发 + 演示多，2核4G 起步即可。**
- 现网后端堆内存仅 `-Xmx512m`，MySQL/MariaDB 同机。
- 推荐配置：**2 核 4 GB（起步）/ 4 核 8 GB（余量）**，Ubuntu 24.04。
- 带宽：演示 + 微信小程序流量极小，5 Mbps 足够；图片上传单张限 2MB。
- **硬性条件（最重要）**：微信小程序只能通过**公网 + HTTPS 域名**访问。
  - 云服务器：阿里云/腾讯云轻量 2 核 4G，绑定公网 IP + 域名 + 免费 SSL 证书，最省事。
  - 本地服务器：**必须要有公网 IP + 域名 + 证书**（或能对外提供 HTTPS 反代）。**纯内网本地机小程序连不上，不可行**，需先与甲方确认。

### 1.3 数据库：服务器开容器还是外租？
**结论：低并发演示场景不要外租云数据库，单机（原生安装或 Docker 均可），但要持久化 + 定时备份。**

| 方案 | 说明 | 是否推荐 |
|---|---|---|
| 服务器 Docker 起动 MariaDB | 部署一致、易复现；**必须挂数据卷**（`-v`），容器重建不丢数据 | 推荐（若甲方机已用 Docker） |
| 服务器原生安装 MariaDB | 最省资源、管理直观，与现网一致 | 推荐（最简迁移，差异最小） |
| 外租云数据库（RDS / 云数据库 MariaDB） | 托管备份/高可用，但要付费、有网络延迟 | 不推荐（低并发演示不值得），除非甲方已采购或合规要求 |

本指南第 4、5 章分别给出「原生安装」和「Docker」两套完整步骤。

---

## 2. 需要迁移的内容总清单（逐项核对）

| # | 内容 | 存放位置（当前服务器） | 迁移动作 |
|---|---|---|---|
| 1 | 后端源码 | `/home/xiaoyuyu/work/zhaosheng`（git 仓库） | 从 GitHub `xy` 分支拉取，或打包 jar 内联 |
| 2 | 后端运行 jar | `backend/target/miniprogram-1.0.0-SNAPSHOT.jar` | 重新构建（推荐，保证代码一致）或直接搬运 |
| 3 | 数据库结构与数据 | MariaDB 库 `miniprogram`（35 表） | `mysqldump` 导出 + 目标库导入（见 §5） |
| 4 | 上传的图片/附件 | `backend/uploads/`（当前 0 个文件，路径逻辑在 `UploadController.java`） | 若已产生文件需一并 `tar` 带走；目录结构务必保留 |
| 5 | 前端源码 | 仓库 `src/`（uni-app） | 从 GitHub `xy` 分支拉取 |
| 6 | 前端 API 域名 | `src/config/env.js` → `BASE_URL` | **必须改**为新域名并重新构建 |
| 7 | 小程序代码包 | `dist/build/mp-weixin`（构建产物） | `npm run build:mp-weixin` 后 `scripts/upload-mp.js` 上传 |
| 8 | 小程序后台配置 | 微信公众平台（mp.weixin.qq.com） | 业务域名 + request 合法域名改为新域名 |
| 9 | Nginx 配置 | `/etc/nginx/sites-available/hynu.site` | 改 `server_name` 与证书路径（见 §6） |
| 10 | SSL 证书 | `/etc/nginx/ssl/hynu.site_bundle.pem`、`.key` | 新域名需重新签发；续期或复用 |
| 11 | 环境变量/密钥 | `backend/.env` | 迁移后不改代码，仅在新环境配置（见 §5.3） |
| 12 | 微信 AppID/AppSecret | `application.yml` + 微信后台 | 若沿用同一小程序主体则**不变**；否则 `application.yml` 的 `wechat.miniapp-appid` 与 `scripts/upload-mp.js` 的 `APPID` 都要改 |
| 13 | 出网能力 | 服务器防火墙/安全组 | 必须放行 HTTPS 出站到 `api.weixin.qq.com`（聊天、登录必需） |

---

## 3. 迁移整体流程图

```
[准备新服务器] ──► [安装基础环境] ──► [迁移数据库] ──► [构建后端并配置环境变量] ──► [部署后端]
     ▲                                                                              │
     │                                                                              ▼
[微信后台校验域名] ◄── [上传小程序代码包] ◄── [构建前端(改BASE_URL)] ◄── [配置 Nginx + 证书]
     ▲
     │
[功能验收 + 切流量] ◄
```

建议顺序：**先环境、再数据库、再后端、再接口自测、最后前端与微信后台**。

---

## 4. 第 1 步：准备新服务器基础环境

以下命令在**新服务器**上执行。以 Ubuntu 24.04 为例。

### 4.1 安装 JDK 17（必须 17+，见 `pom.xml`）

```bash
sudo apt update && sudo apt install -y openjdk-17-jre-headless
java -version   # 期望 openjdk 17.x
```

> 只跑现成 jar 需要 JRE；若要现场重新构建再加 JDK 与 Maven：
> ```bash
> sudo apt install -y openjdk-17-jdk maven
> mvn -version   # 期望 Java 17.X
> ```

### 4.2 放行端口与出网

- 入站：`80`、`443`（Nginx）。`8090` **不要**对公网开放（后端只应被 Nginx 内网访问）。
  - 云服务器：在安全组（阿里云安全组/腾讯云防火墙）放行 80/443。
  - 本地服务器：`sudo ufw allow 80,443/tcp`。
- 出站：放行 HTTPS（443 出方向），保证能访问 `https://api.weixin.qq.com`。

```bash
curl -I --max-time 10 https://api.weixin.qq.com   # 必须能通
```

### 4.3 Nginx

```bash
sudo apt install -y nginx
sudo systemctl enable --now nginx
```

### 4.4 数据库（任选其一，见 4.4.1 / 4.4.2）

---

## 5. 第 2 步：数据库迁移（核心，务必按序）

> 库 `miniprogram` 共 **35 张表**，字符集 `utf8mb4/utf8mb4_unicode_ci`。
> 建表逻辑 = `backend/src/main/resources/schema.sql`（全量）+ `backend/src/main/resources/db/`（19 个增量脚本，仅升级用）。
> **新库建议直接用 [5.1 数据迁移] 方式搬全量数据，不要在新库上逐个跑增量脚本。**

### 5.1 在旧服务器导出数据（库结构 + 数据一次导全）

```bash
cd /home/xiaoyuyu/work/zhaosheng/backend
# 读取真实密码（不要明文写进命令历史）
source ./.env 2>/dev/null   # 或手动 export DB_PASSWORD=...
mysqldump -u miniprogram -p"$DB_PASSWORD" \
  --single-transaction --routines --triggers \
  --default-character-set=utf8mb4 \
  miniprogram > /root/miniprogram_dump.sql

# 校验导出文件（行数、大小、是否有 ERROR）
ls -lh /root/miniprogram_dump.sql
grep -c "CREATE TABLE" /root/miniprogram_dump.sql   # 期望约 35
```

> 说明：
> - `--single-transaction` 不锁表，现网可直接导，不影响运行中的小程序。
> - 字符集必须显式 `--default-character-set=utf8mb4`，与现库一致，避免中文乱码。
> - 若两个服务器之间走内网/对拷，导出后 `scp` 到目标机：
>   `scp /root/miniprogram_dump.sql user@新服务器IP:/root/`

### 5.2 在新服务器建库建用户并导入（原生 MariaDB 方式）

```bash
# 安装数据库（与现网一致，迁移差异最小，推荐）
# Debian/Ubuntu 自带即 MariaDB：
sudo apt install -y mariadb-server
sudo systemctl enable --now mariadb
mysql --version   # 期望 10.11 等

# 建库（必须 utf8mb4 + unicode_ci，与现库一致）
sudo mysql <<'EOF'
CREATE DATABASE IF NOT EXISTS miniprogram
  DEFAULT CHARACTER SET utf8mb4 DEFAULT COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'miniprogram'@'localhost' IDENTIFIED BY '<新密码>';
GRANT ALL PRIVILEGES ON miniprogram.* TO 'miniprogram'@'localhost';
FLUSH PRIVILEGES;
EOF
```

> 若甲方坚持用 MySQL 8.0（不推荐但可行）：
> ```bash
> # 安装后同样执行上面的建库/建用户语句；mysql-connector-j 8.x 与 MySQL 8.0 是原生匹配
> # 注意 MySQL 8 默认 caching_sha2_password，驱动已支持（url 里已有 allowPublicKeyRetrieval=true）
> ```

导入：

```bash
mysql -u miniprogram -p'<新密码>' --default-character-set=utf8mb4 miniprogram < /root/miniprogram_dump.sql

# 校验
mysql -u miniprogram -p'<新密码>' miniprogram -e \
  "SELECT COUNT(*) AS tables FROM information_schema.TABLES WHERE TABLE_SCHEMA='miniprogram';"
# 期望输出 35；再抽查几条业务数据（university / high_school / volunteer 各 5 行）
```

### 5.3 路径二：用 Docker 起动数据库（如果甲方机已标准化用 Docker）

适合与后端一起用 `docker compose` 管理，数据挂命名卷。

```bash
cat > /opt/zhaosheng/docker-compose.yml <<'EOF'
services:
  db:
    image: mariadb:10.11
    container_name: zhaosheng-db
    restart: always
    environment:
      MARIADB_DATABASE: miniprogram
      MARIADB_USER: miniprogram
      MARIADB_PASSWORD: <新密码>
      MARIADB_ROOT_PASSWORD: <root新密码>
      MARIADB_CHARACTER_SET_SERVER: utf8mb4
      MARIADB_COLLATION_SERVER: utf8mb4_unicode_ci
    command: --character-set-server=utf8mb4 --collation-server=utf8mb4_unicode_ci
    volumes:
      - db_data:/var/lib/mysql
    ports:
      - "127.0.0.1:3306:3306"    # 只监听本机，勿暴露公网
volumes:
  db_data:
EOF
cd /opt/zhaosheng && docker compose up -d db
mysql -u miniprogram -p'<新密码>' --default-character-set=utf8mb4 miniprogram < /root/miniprogram_dump.sql
```

> 关键点：**数据必须落在命名卷 `db_data`**，否则容器重建数据即丢。
> 若跑 MySQL 镜像：`image: mysql:8.0` + `--character-set-server=utf8mb4 --collation-server=utf8mb4_unicode_ci`。

### 5.4 数据库迁移后的自检清单

- [ ] `information_schema.TABLES` 计数 = 35
- [ ] `university`（高校）/ `high_school`（高中名册）行数与旧库一致
- [ ] `volunteer`（志愿者报名）/ `forum_qa` 等业务表抽查关键行
- [ ] 中文无乱码（`mysql -e "SELECT name FROM university LIMIT 5"` 显示正常）
- [ ] 字符集 `utf8mb4/utf8mb4_unicode_ci` 与现库一致

---

## 6. 第 3 步：后端迁移

### 6.1 源码（git）方式拉取（推荐，保证与代码库一致）

```bash
# 新服务器部署目录
sudo mkdir -p /opt/zhaosheng && sudo chown $USER:$USER /opt/zhaosheng
cd /opt/zhaosheng
git clone git@github.com:qxiao1218-tech/zhaoshengxuanchuan.git .
git checkout xy
```

### 6.2 配置环境变量（不写进代码，与现网一致的做法）

现网密钥文件在 `backend/.env`，共 4 项（`application.yml` 通过 `spring.datasource.password=${DB_PASSWORD}` 等引用）：

```bash
cat > /opt/zhaosheng/backend/.env <<'EOF'
# 数据库密码：即第 5.2 步建用户时设置的《新密码》
DB_PASSWORD=<新密码>
# 签名密钥：生产重新生成，长度至少 32 字节（openssl rand -base64 48）
JWT_SECRET=<重新生成的强随机串>
# 微信小程序 AppSecret：从微信公众平台「开发→开发设置」复制
WX_MINIAAPP_SECRET=<微信后台复制>
# 事件监控 DSN（可选）：不启用则留空 SENTRY_DSN=
SENTRY_DSN=
EOF
```

> - `JWT_SECRET` 修改后，**所有已签发 Token 全部失效**，用户需重新登录——可接受；若不想登出全部用户，可保持原 JWT_SECRET 迁移。
> - `WX_MINIAAPP_SECRET` 必须与小程序 AppID 一一对应。**只要小程序主体没换，AppID 与 Secret 都保持原值即可。**

### 6.3 构建并启动

```bash
cd /opt/zhaosheng/backend
# 重新打包（把源码编译成可执行 jar）
mvn -DskipTests package
ls -lh target/miniprogram-1.0.0-SNAPSHOT.jar

# 用 systemd 托管（比现网 nohup 更可靠，推荐）。先创建服务：
sudo tee /etc/systemd/system/zhaosheng-miniprogram.service > /dev/null <<'EOF'
[Unit]
Description=Zhaosheng Backend (Spring Boot)
After=network.target

[Service]
WorkingDirectory=/opt/zhaosheng/backend
EnvironmentFile=/opt/zhaosheng/backend/.env
ExecStart=/usr/bin/java -Xmx512m -Xms512m -jar /opt/zhaosheng/backend/target/miniprogram-1.0.0-SNAPSHOT.jar
ExecReload=/bin/kill -s HUP $MAINPID
Restart=always
RestartSec=5

[Install]
WantedBy=multi-user.target
EOF
sudo systemctl daemon-reload
sudo systemctl enable --now zhaosheng-miniprogram

# 检查
systemctl status zhaosheng-miniprogram --no-pager
journalctl -u zhaosheng-miniprogram -n 50 --no-pager
curl -s http://127.0.0.1:8090/   # 见 6.4
```

> - `WorkingDirectory` 必须设为 `backend/`，因为 `upload` 目录逻辑是 `{user.dir}/uploads`（`UploadController.java:64`）。
> - 若企业要求并机运行容器化，可参考 5.3 的 compose，把后端加一个 `app` 服务并 `-p 127.0.0.1:8090:8090`。
> - 精简部署（不想要 systemd）：沿用现网方式亦可，但要自行管理日志：
>   `cd /opt/zhaosheng/backend && nohup java -Xmx512m -jar target/miniprogram-1.0.0-SNAPSHOT.jar > app.log 2>&1 &`

### 6.4 后端接口自测（在 Nginx 配好之前先走本地）

```bash
# 健康探测（任意接口返回 JSON 即可；以下用未登录论坛列表）
curl -s "http://127.0.0.1:8090/api/qa/forum?page=1&size=3" | head -c 500
# 静态上传目录映射（SecurityConfig 放行 /uploads/**）
curl -sI "http://127.0.0.1:8090/uploads/" | head -3
# API 文档（Knife4j 已启用）
curl -sI "http://127.0.0.1:8090/swagger-ui.html" | head -3
```

---

## 7. 第 4 步：Nginx + 域名 + HTTPS

微信小程序**强制 HTTPS**，且域名必须在小程序后台配置。

### 7.1 申请/安装证书

- 新域名证书：阿里云/腾讯云/Let's Encrypt 均可，获取 `bundle.pem`（含中间链）与 `key`。
- 放置路径沿用现网习惯：`/etc/nginx/ssl/<域名>_bundle.pem`、`/etc/nginx/ssl/<域名>.key`，权限 `400`。

### 7.2 写入 Nginx 配置（对照现网 `/etc/nginx/sites-available/hynu.site` 改三处）

```nginx
server {
    listen 80;
    listen [::]:80;
    server_name <新域名> www.<新域名>;
    return 301 https://$server_name$request_uri;
}

server {
    listen 443 ssl;
    listen [::]:443 ssl;
    server_name <新域名> www.<新域名>;

    ssl_certificate     /etc/nginx/ssl/<新域名>_bundle.pem;
    ssl_certificate_key /etc/nginx/ssl/<新域名>.key;
    ssl_protocols TLSv1.2 TLSv1.3;
    ssl_ciphers ECDHE-RSA-AES128-GCM-SHA256:ECDHE-RSA-AES256-GCM-SHA384:ECDHE-RSA-AES128-SHA256:ECDHE-RSA-AES256-SHA384;
    ssl_prefer_server_ciphers off;
    ssl_session_cache shared:SSL:10m;
    ssl_session_timeout 10m;

    # ★ 新增：现网未配置但必要——后端允许上传 2MB 图片，Nginx 默认请求体上限 1MB 会导致上传失败
    client_max_body_size 3m;

    location / {
        proxy_pass http://127.0.0.1:8090;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_connect_timeout 300s;
        proxy_send_timeout 300s;
        proxy_read_timeout 300s;
    }
}
```

```bash
cat > /etc/nginx/sites-available/<新域名> <<'EOF'
...上面配置...
EOF
sudo ln -sfn /etc/nginx/sites-available/<新域名> /etc/nginx/sites-enabled/<新域名>
sudo rm -f /etc/nginx/sites-enabled/hynu.site        # 旧站点下线（切流量时再删）
sudo nginx -t                                        # 语法校验
sudo systemctl reload nginx
```

> ⚠️ **注意 `client_max_body_size`**：现网 `hynu.site` 配置里没有这项（默认 1m），而 `application.yml` 的 `spring.servlet.multipart.max-file-size=2MB`。头像/资料图上传超过 1MB 经 Nginx 会被 413 拒绝——迁移到新环境时**务必补上 `3m`**，这是现网一个隐患，迁移时顺手修复。

### 7.3 出站验证 + 域名校验

```bash
curl -sI --max-time 10 "https://<新域名>/" | head -5     # 期望 200/301
curl -s "https://<新域名>/api/qa/forum?page=1&size=1" | head -c 300   # 走 HTTPS 反代到后端
```

---

## 8. 第 5 步：前端小程序迁移

前端不需要服务器部署（小程序代码包由微信托管），但**域名变更必须改前端配置并重新上传**。

### 8.1 修改 API 域名（唯一要改的代码）

`src/config/env.js`：

```js
// 迁移前
export const BASE_URL = 'https://hynu.site'
// 迁移后
export const BASE_URL = 'https://<新域名>'
```

> 该文件说明中注明不能使用 `import.meta.env`（会在小程序运行时崩溃，2026-08-12 线上事故根因），迁移时**只改这个常量**，不要动其它结构。

### 8.2 构建小程序代码包

```bash
cd <仓库根目录>
npm ci                      # 依 package-lock.json 安装稳定依赖
npm run build:mp-weixin     # 产出 dist/build/mp-weixin
ls -lh dist/build/mp-weixin | head
```

### 8.3 上传到微信（miniprogram-ci，项目内置脚本）

```bash
# 复用仓库根目录的上传密钥 private.wxa1ddf4f487f71ff8.key（已被 .gitignore 排除，需从旧环境带过来）
node scripts/upload-mp.js [密钥路径] <版本号> <本次说明> <robot编号>
node scripts/upload-mp.js ./private.wxa1ddf4f487f71ff8.key 1.1.0 "迁移到新域名" 1
```

> - AppID：脚本内置 `wxa1ddf4f487f71ff8`。**若小程序主体未变则密钥可复用**；若更换主体需在微信后台重新生成上传密钥。
> - 上传后在微信开发者工具/微信后台「版本管理」提审或设为体验版。

### 8.4 微信公众平台后台配置（mp.weixin.qq.com）

登录对应 AppID 的小程序后台，检查并修改（**都用新域名**）：

| 菜单 | 配置项 | 值 |
|---|---|---|
| 开发 → 开发管理 → 开发设置 → 服务器域名 | request 合法域名 | `https://<新域名>` |
| 同上 | uploadFile 合法域名 | `https://<新域名>`（用于图片上传） |
| 同上 | downloadFile 合法域名 | `https://<新域名>`（用于显示 /uploads 图片） |
| 开发 → 开发管理 → 开发设置 → 业务域名 | web-view 业务域名 | 仅当有 H5/网页引用时需要 |

> 微信小程序规则：**域名必须 HTTPS + 已在后台配为合法域名**，且域名不能用 IP、不能带端口。
> 改完约 5–10 分钟生效。**这一步漏了，小程序所有请求都会被拦截（常见坑）。**

---

## 9. 第 6 步：上传文件目录处理

- 逻辑：`UploadController.uploadImage` 写入 `{user.dir}/uploads/`，`SecurityConfig` 把 `/uploads/**` 静态映射到同目录（`application.yml` 无显式 upload 路径，全部依赖 `user.dir`）。
- 现网 `backend/uploads/` 当前为空（0 文件），但**一旦正式使用就会产生头像、校徽等图片**。
- 迁移动作：
  1. 导出：`tar czf uploads.tar.gz -C /opt/zhaosheng/backend backend/uploads`（旧机对应 `backend/uploads`）。
  2. 导入：解压到新机 `WorkingDirectory`（`/opt/zhaosheng/backend`）下的 `uploads/`，保持相对路径相同。
  3. 数据一致性：`user_wechat.avatar_url` 等字段存的是相对路径 `/uploads/xxx.jpg`，前端 `BASE_URL + 路径` 拼接访问，**域名变了不用改库**，只保证目录搬到位 + Nginx 放行即可。
  4. 若担心本地盘常规运维（重建、多实例），正式期可改对象存储；本期迁移保持本地盘，配合每日备份。

---

## 10. 第 7 步：备份与回滚（上线前必配）

### 10.1 数据库每日备份（cron）

```bash
sudo tee /etc/systemd/system/zhaosheng-db-backup.service > /dev/null <<'EOF'
[Unit]
Description=Daily MariaDB backup
[Service]
Type=oneshot
ExecStart=/usr/local/bin/backup-zhaosheng-db.sh
EOF
# systemd timer 每日 03:00
sudo tee /etc/systemd/system/zhaosheng-db-backup.timer > /dev/null <<'EOF'
[Unit]
Description=Run DB backup daily 03:00
[Timer]
OnCalendar=*-*-* 03:00:00
Persistent=true
[Install]
WantedBy=timers.target
EOF
sudo systemctl daemon-reload && sudo systemctl enable --now zhaosheng-db-backup.timer
```

脚本 `/usr/local/bin/backup-zhaosheng-db.sh`：

```bash
#!/usr/bin/env bash
set -euo pipefail
BACKUP_DIR=/opt/backups/zhaosheng
mkdir -p "$BACKUP_DIR"
set -a; source /opt/zhaosheng/backend/.env; set +a
mysqldump -u miniprogram -p"$DB_PASSWORD" --single-transaction \
  --default-character-set=utf8mb4 miniprogram \
  > "$BACKUP_DIR/miniprogram_$(date +%Y%m%d_%H%M%S).sql"
# 连同上传目录一起备（有文件时才有意义）
tar czf "$BACKUP_DIR/uploads_$(date +%Y%m%d_%H%M%S).tar.gz" \
  -C /opt/zhaosheng/backend uploads 2>/dev/null || true
# 保留最近 14 份
ls -1t "$BACKUP_DIR"/*.sql 2>/dev/null | tail -n +15 | xargs -r rm -f
```

### 10.2 回滚方案

- 后端：保留上一份 jar（`mv target/miniprogram-1.0.0-SNAPSHOT.jar{,.old}`），systemd 用旧 jar 重启即回滚。
- 数据库：先导出当前生产库 → 再导回备份 `miniprogram_*.sql`（DML 回滚）。
- 前端/域名：微信后台随时可把 request 合法域名加回旧域名；体验版回滚到旧版本。

---

## 11. 上线验收清单（对照项目实际功能）

### 11.1 后端/数据库

- [ ] `systemctl status zhaosheng-miniprogram` active
- [ ] `curl https://<新域名>/api/qa/forum?page=1&size=3` 返回正常 JSON（走完整 HTTPS 链路）
- [ ] 数据库 35 表 + 关键业务数据抽查通过
- [ ] 中文显示无乱码
- [ ] Knife4j 文档可访问（`/swagger-ui.html`）

### 11.2 小程序全角色走查（核心流程，逐条过）

- [ ] **高中生**：登录 → 选高中 → 首页看大学列表 → 提问 → 我的提问
- [ ] **大学生（志愿者）**：登录 → 报名（含新字段：学号/性别/邮箱，电话与邮箱至少其一）→ 审核 → 组队（建队必填队长通讯方式）→ 答疑中心（总论坛/本校/我的帖子切页与审核状态）→ 我的
- [ ] **队长**：队长通讯录看其他队长（含联系方式）、改目标高中、改通讯方式
- [ ] **论坛**：发帖进审核 → 审核通过 → 评论/评论点赞 → 举报 → 处罚/申诉
- [ ] **老师/管理员**：登录、四项权限、统计看板（口径为已审核数据）、审核/撤销、退出登录
- [ ] **消息**：帖子评论/回复互动消息、未读数、全部已读
- [ ] **上传**：头像/宣传图上传成功且大于 1MB 的图片不被 413 拦截（验证 `client_max_body_size`）
- [ ] 机器上 `certbot renew` 或云厂商证书在有效期

### 11.3 环境核对

- [ ] 微信后台 3 个合法域名已改为 `https://<新域名>` 且生效
- [ ] 后端能出网访问 `api.weixin.qq.com`（登录/绑手机号可用）
- [ ] `.env` 4 项变量齐备，`application.yml` 无明文密码
- [ ] 8090 未对公网开放（仅 Nginx→本机）

---

## 12. 已知风险与坑（迁移中高概率遇到）

| # | 风险/坑 | 位置 | 迁移注意事项 |
|---|---|---|---|
| 1 | **纯内网本地机无法被小程序访问** | 架构 | 必须公网 IP + HTTPS 域名，先与甲方确认再动手 |
| 2 | **Nginx 上传上限默认 1MB < 后端 2MB** | Nginx + `application.yml` | 补 `client_max_body_size 3m`（§7.2 已内置） |
| 3 | **前端 BASE_URL 写死** | `src/config/env.js` | 只改常量，勿动其它结构；重新 build |
| 4 | **微信后台域名未配** | mp.weixin.qq.com | 三个合法域名都必须改，否则请求被拦 |
| 5 | **8090 目前监听所有网卡**（现网 `ss -tlnp` 显示 `*:8090`） | 运行方式 | 新环境只让 Nginx 访问：绑定 127.0.0.1 或安全组不放行 8090 |
| 6 | **JWT_SECRET 变更导致全员重登** | `.env` | 可接受就换；不想换则原值迁移 |
| 7 | **upload 目录跟随 `user.dir`** | `UploadController.java:64`、`SecurityConfig.java:146` | systemd 的 `WorkingDirectory` 必须为 `backend/` |
| 8 | **增量迁移脚本带 `DROP TABLE`** | `schema.sql`、`db/*.sql` | 新库用 `mysqldump` 全量搬，**不要**逐个跑增量脚本 |
| 9 | **数据库是 MariaDB 非 MySQL** | 服务器 | 迁移可保持 MariaDB（零风险）；换 MySQL 8.0 也可，勿动代码 |
| 10 | **小程序主体更换** | `application.yml`、`scripts/upload-mp.js` | AppID/AppSecret/上传密钥都要换，注意微信后台新主体需重新认证 |
| 11 | **Sentry DSN 默认上报线上** | `.env`、`application.yml` | 新环境建议先置空，稳定后再接 |

---

## 13. 附录：迁移前一键导出脚本

在旧服务器执行，产出即可异地导入的 `tar` 包：

```bash
#!/usr/bin/env bash
set -euo pipefail
set -a; source /home/xiaoyuyu/work/zhaosheng/backend/.env; set +a
D=/tmp/zhaosheng-migration; mkdir -p "$D"
# 1) 数据库全量
mysqldump -u miniprogram -p"$DB_PASSWORD" --single-transaction \
  --routines --triggers --default-character-set=utf8mb4 miniprogram > "$D/miniprogram.sql"
# 2) 源码（从 xy 分支导出，排斥构建产物与密钥）
mkdir -p "$D/code"
git -C /home/xiaoyuyu/work/zhaosheng archive xy | tar -x -C "$D/code/"
# 3) 上传目录（当前 0 文件，若有则带上）
[ -d /home/xiaoyuyu/work/zhaosheng/backend/uploads ] && \
  tar czf "$D/uploads.tar.gz" -C /home/xiaoyuyu/work/zhaosheng/backend uploads || true
# 4) 打总包
cd /tmp && tar czf zhaosheng-migration-$(date +%Y%m%d).tar.gz -C /tmp zhaosheng-migration
echo "生成完成: /tmp/zhaosheng-migration-$(date +%Y%m%d).tar.gz"
```

> ⚠️ 包内含数据库明文数据与 `code/`（含 `.git` 之外代码无密钥，上传上传密钥**不入包**）。加密传输：`scp` 走 SSH 即可。