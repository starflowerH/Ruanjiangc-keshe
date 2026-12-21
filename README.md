# 高校招生宣传小程序（前端 + 后端全栈源码与项目文档）

[![Vue 3](https://img.shields.io/badge/Vue-3.4-4FC08D?logo=vuedotjs&logoColor=white)](https://vuejs.org/)
[![uni-app](https://img.shields.io/badge/uni--app-3.0-2B9939)](https://uniapp.dcloud.net.cn/)
[![Java](https://img.shields.io/badge/Java-17-ED8B00?logo=openjdk&logoColor=white)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2.0-6DB33F?logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![MyBatis-Plus](https://img.shields.io/badge/MyBatis--Plus-3.5.5-2F74C0)](https://baomidou.com/)
[![MySQL](https://img.shields.io/badge/MySQL-8.0-4479A1?logo=mysql&logoColor=white)](https://www.mysql.com/)

面向高校招生宣传与高三考生升学咨询场景的四角色微信小程序系统，包含 **uni-app + Vue 3 微信小程序前端**、**Spring Boot 3.2 + MyBatis-Plus + MySQL 8.0 后端服务**，以及完整的部署迁移指南、功能说明书、原型页与评审文档。

---

## 目录结构

```text
.
├── src/                                  # 微信小程序前端源码（uni-app + Vue 3）
│   ├── api/                              # 按业务模块封装的接口请求
│   ├── components/                       # 公共组件与原型组件（高校/高中搜索、卡片、导航等）
│   ├── config/env.js                     # 接口 BASE_URL 环境配置
│   ├── custom-tab-bar/                   # 自定义底部导航栏
│   ├── pages/
│   │   ├── index/                        # 启动页与角色入口
│   │   ├── common/                       # 通用页面（登录、高校详情、问答详情、个人资料、处罚记录等）
│   │   ├── student/                      # 高中生端（高校列表、问答广场、提问、通知、个人中心）
│   │   ├── volunteer/                    # 大学生志愿者端（报名、队伍协作、队长通讯录、答疑、论坛审核）
│   │   ├── teacher/                      # 大学老师端（工作台、宣传资料维护、队伍管理）
│   │   └── admin/                        # 管理员端（运营看板、审核管理、教师授权、列表管理）
│   ├── static/                           # 小程序内置图标、品牌校徽与角色视觉资源
│   ├── store/                            # Pinia 状态管理
│   └── utils/                            # 请求参数清洗、格式化、导航与异常上报工具
├── static/                               # 根目录静态资源
├── backend/                              # Java 后端服务源码
│   ├── pom.xml                           # Maven 依赖配置（Java 17 + Spring Boot 3.2.0）
│   ├── seed_data.sql                     # 演示超管及高校/高中基础种子数据
│   └── src/
│       ├── main/java/com/demo/miniprogram/
│       │   ├── common/                   # 统一响应 Result、全局异常处理与上传目录常量
│       │   ├── config/                   # SecurityConfig、JwtAuthFilter、MyBatisPlusConfig 等配置
│       │   ├── controller/               # 四角色业务控制器与健康检查接口（/api/health）
│       │   ├── dto/                      # 请求参数校验 DTO
│       │   ├── entity/                   # 数据库实体映射
│       │   ├── mapper/                   # MyBatis-Plus Mapper 接口
│       │   ├── security/                 # 权限注解与切面、XSS 过滤、限流拦截、密码校验
│       │   ├── service/                  # 核心业务逻辑（组队、风控、问答、教师分权等）
│       │   ├── util/                     # JWT 工具等辅助类
│       │   └── vo/                       # 视图返回对象
│       ├── main/resources/
│       │   ├── application.yml           # 应用配置（敏感凭据均通过环境变量注入）
│       │   ├── schema.sql                # 核心数据库表结构
│       │   ├── db/                       # 增量数据库变更脚本（20 个）
│       │   └── static/logo/              # 高校校徽静态图标资源
│       └── test/                         # 后端 JUnit 测试类（12 个）
├── tests/                                # 前端规则与契约检查脚本（14 个）
├── docs/                                 # 项目文档与资料归档
│   ├── MIGRATION-迁移指南.md              # 数据库/后端/前端完整部署与迁移指南
│   ├── manuals/                          # 业务全流程、介绍文档、全端使用指南、需求与汇报报告
│   ├── reviews/                          # 变更日志、线程重构说明与多轮代码评审报告
│   └── superpowers/                      # 模块设计规格与开发实施计划
├── prototype/                            # 前端高保真 HTML 原型页
├── scripts/                              # 图标生成、数据整理、小程序上传与服务器部署脚本（deploy/）
├── package.json                          # 前端依赖与构建脚本
├── vite.config.js                        # Vite 构建配置
└── project.config.json                   # 微信小程序工程配置
```

---

## 技术栈与运行环境

- **前端**：Vue 3 (`^3.4.21`)、uni-app (`3.0.0`)、Pinia (`^2.1.7`)、Vite (`^5.2.8`)、Sass（需 Node.js >= 16）
- **后端**：Java 17、Spring Boot 3.2.0、Spring Security、Spring AOP、MyBatis-Plus 3.5.5、JWT (`jjwt 0.12.3`)、Hutool 5.8.24、Knife4j 4.4.0（需 JDK 17、Maven 3.8+）
- **数据库**：MySQL 8.0（表结构见 [`backend/src/main/resources/schema.sql`](backend/src/main/resources/schema.sql) 与 [`backend/src/main/resources/db/`](backend/src/main/resources/db/)）

---

## 四角色核心功能

1. **高中生端**：免登录浏览广东高校名录（按最近年份最低录取位次升序排列）与历年分数线；支持从标准高中名册搜索绑定生源校、向同校回访学长一对一私密提问、在公开问答广场按高校/分类检索发帖、评论与举报。
2. **大学生志愿者端**：高校动态自定义表单报名与防重留痕；自由创建/凭邀请码加入或配合教师自动组队，支持队长移交与退队闭环；答疑中心回复提问；支持受授权参与本校论坛审核与院校宣传图文维护。
3. **大学老师端**：基于“报名审核 / 组队管理 / 宣传资料 / 论坛治理”四项实时动态权限管理本校志愿者与宣传队伍，支持取消资格与 2 天窗口期撤销恢复，并与授权志愿者协同维护高校宣传图文与图库。
4. **管理员端**：统筹审核大学生报名、组队及论坛举报申诉（含 6 级递进阶梯禁言与申诉原处理人回避机制），动态配置高校教师账号启停与四项权限开关，控制全局论坛发帖先审后发开关，查看生效业务统计看板。

---

## 本地启动说明

### 1. 初始化数据库

创建 MySQL 8.0 数据库（默认库名 `miniprogram`，字符集 `utf8mb4`），依次导入：

1. [`backend/src/main/resources/schema.sql`](backend/src/main/resources/schema.sql)（核心建表脚本）
2. [`backend/src/main/resources/db/`](backend/src/main/resources/db/) 下的 20 个增量 SQL 脚本
3. [`backend/seed_data.sql`](backend/seed_data.sql)（可选基础名册与默认测试超管账号）

### 2. 启动后端服务（`backend/`）

后端默认监听 **`8090`** 端口，敏感凭据与上传目录在 [`backend/src/main/resources/application.yml`](backend/src/main/resources/application.yml) 和 `UploadConstants` 中通过环境变量注入，启动前请先设置：

| 环境变量 | 说明 | 默认回退 / 示例 |
| :--- | :--- | :--- |
| `DB_HOST` / `DB_PORT` / `DB_NAME` | MySQL 连接地址、端口、库名 | `localhost` / `3306` / `miniprogram` |
| `DB_USER` / `DB_PASSWORD` | 数据库账号与密码 | `miniprogram` / 必填 |
| `JWT_SECRET` | JWT 签名密钥（建议 ≥ 256 位随机串） | 必填 |
| `WX_MINIAAPP_SECRET` | 微信小程序 AppSecret | 必填 |
| `UPLOAD_DIR` | 图片上传本地绝对存储路径（静态映射至 `/uploads/**`） | 本地开发建议设为 `./uploads` 绝对路径 |
| `SENTRY_DSN` | 错误监控 DSN（可选） | 留空即可 |

进入 `backend/` 目录运行：

```bash
cd backend
mvn spring-boot:run
```

启动后可访问：
- 健康检查：`http://localhost:8090/api/health`
- Swagger / Knife4j 接口文档：`http://localhost:8090/swagger-ui.html`

### 3. 启动前端小程序

1. 在根目录安装依赖：

```bash
npm install
```

2. 修改 [`src/config/env.js`](src/config/env.js) 中的 `BASE_URL` 为你的后端地址（如本地联调 `http://localhost:8090` 或已备案 HTTPS 域名）。
3. 编译微信小程序代码包，并在**微信开发者工具**中导入生成目录（开发模式为 `dist/dev/mp-weixin`，生产构建为 `dist/build/mp-weixin`）：

```bash
# 开发模式（监听变更自动编译）
npm run dev:mp-weixin

# 生产构建
npm run build:mp-weixin
```

---

## 自动化测试

- **后端测试**：进入 `backend/` 执行 `mvn test`（包含 `backend/src/test/` 下 **12** 个 JUnit 测试类）。
- **前端规则与契约测试**：在根目录执行以下命令（包含 `tests/` 下 **14** 个检查脚本、共 **95** 项断言）：

```bash
node --test tests/*.mjs tests/*.cjs
```

---

## 项目文档与资料索引

| 路径 | 说明 |
| :--- | :--- |
| [`docs/MIGRATION-迁移指南.md`](docs/MIGRATION-迁移指南.md) | 服务器环境、数据库迁移、Nginx 与前后端部署完整指南 |
| [`docs/manuals/`](docs/manuals/) | 业务全流程、项目介绍文档、全端使用者操作指南、需求说明与演示汇报报告 |
| [`docs/大学生端功能说明书.docx`](docs/大学生端功能说明书.docx) | 大学生端功能详细说明文档（含 HTML 与移动端预览页） |
| [`docs/reviews/`](docs/reviews/) | 变更记录、并发线程重构文档与多轮代码评审报告 |
| [`docs/superpowers/`](docs/superpowers/) | 核心模块设计规格书与分阶段实施计划 |
| [`prototype/`](prototype/) | 前端高保真 HTML 交互原型 |
| [`scripts/deploy/`](scripts/deploy/) | 服务器重启、健康检查与数据库迁移脚本 |
