# 创新学分申领管理平台

基于 **Spring Cloud 微服务架构** 的高校创新学分申领与审核平台：学生在线申报竞赛/项目成果，管理员审批并统计，同时提供比赛信息发布与技术求助社区。

[![CI](https://github.com/in12s/credit-system/actions/workflows/ci.yml/badge.svg)](https://github.com/in12s/credit-system/actions/workflows/ci.yml)
[![Java](https://img.shields.io/badge/Java-17-orange.svg)](https://openjdk.org/projects/jdk/17/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2.12-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![Vue](https://img.shields.io/badge/Vue-3.5-42b883.svg)](https://vuejs.org/)
[![License](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

---

## 目录

- [功能概览](#功能概览)
- [系统架构](#系统架构)
- [技术栈](#技术栈)
- [模块说明](#模块说明)
- [快速开始](#快速开始)
- [默认账号](#默认账号)
- [配置说明](#配置说明)
- [接口文档](#接口文档)
- [项目截图](#项目截图)
- [目录结构](#目录结构)
- [测试与质量](#测试与质量)
- [贡献指南](#贡献指南)
- [安全策略](#安全策略)

---

## 功能概览

| 角色 | 能力 |
| --- | --- |
| 学生(STUDENT) | 提交创新学分申领（上传证明材料）、查看个人学分与历史申领、撤回待审核记录、浏览比赛信息、发布/回复技术求助 |
| 管理员(ADMIN) | 审批申领（批准/驳回，可核准分值）、管理申领记录、查看仪表盘统计、管理比赛信息、管理指导教师、查看学生学分数据、管理社区内容 |
| 指导教师(INSTRUCTOR) | 教师档案展示（登录后由管理员维护其信息） |

核心业务约定：

- **学分规则**由服务端统一校验：0.5 的整数倍、0 < 分值 ≤ 10（见 `CreditRules`）。
- **申领状态机**：`0 待审核 → 1 已批准 / 2 已驳回`，`2 已驳回 → 1 已批准`（复核）；其余迁移一律拒绝。
- **身份与角色完全由服务端判定**：客户端提交的 `userId`、`auditorId`、`role` 等字段一律忽略，取自 JWT 派生的登录上下文。
- 同一学生在**同一学年不可重复申领同一奖项**（数据库唯一约束 `uk_user_award_year`）。

---

## 系统架构

```mermaid
flowchart LR
    WEB["浏览器<br/>credit-web · Vue 3 SPA"]

    subgraph EDGE["入口层"]
        GW["credit-gateway :8080<br/>JWT 验签 · RBAC · 身份头注入 · CORS · 登录限流"]
    end

    subgraph SVC["业务服务（Nacos 注册发现 + 配置中心）"]
        AUTH["credit-auth :9000<br/>登录 / JWT 签发"]
        USER["credit-user :9001<br/>用户 / 文件 / 内部学生接口"]
        COMP["credit-competition :9002<br/>比赛信息"]
        APPLY["credit-apply :9003<br/>申领 / 审批 / 统计 / 审计"]
        COMM["credit-community :9004<br/>技术社区"]
    end

    MYSQL[("MySQL 8<br/>credit_system")]
    REDIS[("Redis 7<br/>统计缓存（可降级）")]
    NACOS["Nacos<br/>注册发现 + 配置中心"]

    WEB -->|"HTTP /api"| GW
    GW --> AUTH
    GW --> USER
    GW --> COMP
    GW --> APPLY
    GW --> COMM

    APPLY -.->|"OpenFeign<br/>/user/internal/students"| USER

    AUTH --> MYSQL
    USER --> MYSQL
    COMP --> MYSQL
    APPLY --> MYSQL
    COMM --> MYSQL
    APPLY --> REDIS

    GW -.-> NACOS
    SVC -.->|"拉取配置 / 注册实例"| NACOS
```

- `credit-common` 为共享库：JWT 签发/解析、登录上下文、统一返回体、全局异常、分页插件自动配置、学分规则、图片校验、traceId 过滤器与 Feign 透传。
- 各服务通过 Nacos 注册发现与配置中心（`optional:nacos:<服务名>.yml?refresh=true`，未发布时回退本地默认值），网关以 `lb://service-name` 显式路由（`discovery.locator.enabled=false`，禁止按服务名自动暴露）。
- `credit-apply` 只查询自身 `sys_credit_apply`，需要学生信息时通过 OpenFeign 调用 `credit-user` 内部接口聚合；用户服务不可用时自动降级为按申领表口径统计。
- 统计结果缓存于 Redis（TTL 60s，提交/审批/撤回/删除后主动失效），Redis 故障时由 `CacheErrorHandler` 降级直查数据库，不阻断业务。
- 可观测性：入口生成/沿用 `X-Trace-Id` 并经 MDC 写入各服务日志；各服务暴露 `/actuator/prometheus`（Micrometer），网关监控端点仅 ADMIN 可访问。

---

## 技术栈

| 层次 | 选型 |
| --- | --- |
| 后端框架 | Spring Boot 3.2.12、Spring Cloud 2023.0.6、Spring Cloud Alibaba 2023.0.1.3 |
| 网关/注册 | Spring Cloud Gateway、Nacos Discovery/Config（配置中心） |
| 持久层 | MyBatis-Plus 3.5.6（分页插件）、MySQL 8、Druid、Flyway 版本化迁移（`credit-apply` 执行） |
| 认证鉴权 | JWT（jjwt 0.12.5）+ 网关 RBAC、BCrypt |
| 缓存/观测 | Redis 7（Spring Cache + Lettuce）、Actuator + Micrometer Prometheus、traceId（MDC）+ JSON 日志 |
| 接口文档 | Knife4j 4.5.0（OpenAPI 3，`/doc.html`） |
| 前端 | Vue 3.5 + Vite 6 + Element Plus 2.8 + Pinia + Vue Router + ECharts 6 |
| 构建/部署 | Maven 3.9 多模块、Docker / docker-compose、Nginx |

---

## 模块说明

| 模块 | 端口 | 说明 |
| --- | --- | --- |
| `credit-common` | — | 公共库：安全上下文、异常、分页、校验、自动配置 |
| `credit-gateway` | 8080 | 统一入口，JWT 校验、管理端 RBAC、身份头覆盖式注入、CORS |
| `credit-auth` | 9000 | 登录、JWT 签发、失败限流、禁用账号拦截 |
| `credit-user` | 9001 | 用户资料、密码修改、指导教师管理、学生列表、图片上传 |
| `credit-competition` | 9002 | 比赛信息维护与查询 |
| `credit-apply` | 9003 | 学分申领、审批状态机、仪表盘统计、学生学分汇总 |
| `credit-community` | 9004 | 技术求助/公告帖子与回复 |
| `credit-web` | 5173(dev) | 前端单页应用 |

---

## 快速开始

### 前置条件

- JDK 17+、Maven 3.9+
- MySQL 8.0+
- Nacos 2.x（单机模式即可，默认 `127.0.0.1:8848`）
- Node.js 22+（前端，Vitest 3 / jsdom 31 需要）

### 1. 初始化数据库

```bash
mysql -uroot -p < deploy/sql/init.sql
```

> 脚本会创建 `credit_system` 库、6 张表并写入演示数据；所有演示账号的密码均为 `123456`，数据库中存放的是 **BCrypt 哈希**（`$2a$...`），不是明文。
>
> 演示申领记录的证明图片地址为 `/uploads/*.png`（`deploy/demo-uploads/` 内的占位图）。本地首次启动前执行一次：
> ```bash
> mkdir -p uploads && cp -n deploy/demo-uploads/*.png uploads/
> ```
> 使用 `docker compose` 时无需手动处理，`credit-user` 容器启动会自动补齐到共享上传卷。

### 2. 配置环境变量

```bash
cp .env.example .env
# 必填：JWT_SECRET（≥ 32 字节），生成方式：openssl rand -base64 48
```

各服务通过 `${ENV:default}` 读取配置，**未设置 `JWT_SECRET` 时服务启动会直接失败**，这是有意的安全设计（避免使用默认密钥启动）。

### 3. 启动 Nacos 与后端

```bash
# 启动 Nacos（单机）
sh nacos/bin/startup.sh -m standalone      # Windows: startup.cmd -m standalone

# 编译并打包（产出可执行 jar）
mvn -B clean package -DskipTests

# 按顺序启动（每个模块一个终端，或交给 IDE 运行 *Application）
java -jar credit-gateway/target/credit-gateway-1.0.0.jar
java -jar credit-auth/target/credit-auth-1.0.0.jar
java -jar credit-user/target/credit-user-1.0.0.jar
java -jar credit-competition/target/credit-competition-1.0.0.jar
java -jar credit-apply/target/credit-apply-1.0.0.jar
java -jar credit-community/target/credit-community-1.0.0.jar
```

> 更稳妥的顺序：先启动 Nacos → auth/user/competition/apply/community → gateway。
>
> 可选项（配置中心 / 统计缓存）：
> - **Nacos 配置中心**：执行 `sh deploy/nacos/publish-config.sh`（或按 `deploy/nacos/README.md` 在控制台手工发布）后，各服务启动时会从 Nacos 拉取 `credit-xxx.yml`；未发布时自动回退本地 `application.yml`（`optional:` 导入）。网关限流阈值修改发布后无需重启即可生效。Windows 下启动参数需带 `-Dfile.encoding=UTF-8`，否则含中文的 YAML 会解析失败。
> - **Redis 统计缓存**：`credit-apply` 需要本地 Redis（默认 `localhost:6379`，可用 `REDIS_HOST`/`REDIS_PORT` 覆盖）；Redis 未启动或故障时统计接口自动降级直查数据库，不影响使用。

### 4. 启动前端

```bash
cd credit-web
npm ci
npm run dev        # 开发模式，http://localhost:5173 ，/api 由 Vite 代理到 8080
npm run build      # 生产构建，产物在 credit-web/dist
```

### 5. 一键容器化（可选）

```bash
# 需先在 .env 中设置 JWT_SECRET
docker compose up -d --build
# 前端 http://localhost:80   网关 http://localhost:8080   接口文档 http://localhost:8080/doc.html
```

---

## 默认账号

| 用户名 | 密码 | 角色 |
| --- | --- | --- |
| `admin` | `123456` | ADMIN |
| `student01` … `student18` | `123456` | STUDENT |
| `teacher01` … `teacher06` | `123456` | INSTRUCTOR |

> ⚠️ 以上仅为本地演示数据。**部署到任何可达环境前，必须修改 `admin` 口令并删除演示数据。**

---

## 配置说明

| 环境变量 | 默认值 | 说明 |
| --- | --- | --- |
| `DB_HOST` / `DB_PORT` / `DB_NAME` | `localhost` / `3306` / `credit_system` | 数据库连接 |
| `DB_USERNAME` / `DB_PASSWORD` | `root` / `123456` | 数据库账号（示例值，务必覆盖） |
| `NACOS_ADDR` | `127.0.0.1:8848` | Nacos 地址 |
| `JWT_SECRET` | **无（必填）** | JWT HMAC 密钥，≥ 32 字节 |
| `JWT_EXPIRATION_SECONDS` | `86400` | Token 有效期（秒） |
| `JWT_ISSUER` / `JWT_AUDIENCE` | `credit-system` / `credit-web` | JWT `iss` / `aud` 校验值 |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173,http://localhost:80` | 网关允许的跨域来源 |
| `FILE_UPLOAD_DIR` | `uploads` | 证明图片保存目录（建议绝对路径） |
| `MYBATIS_LOG_IMPL` | `NoLoggingImpl` | SQL 日志实现（调试可换 `StdOutImpl`） |
| `LOGIN_RATE_LIMIT_MAX_PER_MINUTE` | `20` | 网关登录接口单 IP 每分钟最大请求数（0 或关闭开关可禁用） |
| `LOGIN_RATE_LIMIT_ENABLED` | `true` | 是否启用网关登录限流 |
| `REDIS_HOST` / `REDIS_PORT` | `localhost` / `6379` | `credit-apply` 统计缓存 Redis（不可用时自动降级直查数据库） |
| `REDIS_TIMEOUT` | `1000ms` | Redis 命令超时（缓存降级等待上限） |
| `FLYWAY_ENABLED` | `true` | 是否在 `credit-apply` 启动时执行 Flyway 迁移 |
| `VITE_API_BASE` | `/api` | 前端构建时接口前缀（同源 `/api` 由 Vite 代理 / Nginx 反代到网关） |

---

## 接口文档

启动任一服务后访问 Knife4j 文档：

- 网关聚合入口：`http://localhost:8080/doc.html`
- 单服务：`http://localhost:9000/doc.html`（port 按上表替换）

主要接口（均经网关 `/api` 前缀转发）：

| 方法 | 路径 | 权限 | 说明 |
| --- | --- | --- | --- |
| POST | `/auth/login` | 公开 | 登录换取 JWT |
| GET | `/auth/me` | 已登录 | 获取当前登录用户（服务端角色，供路由守卫校验） |
| POST | `/apply/submit` | STUDENT | 提交申领（服务器校验分值、状态强制待审核） |
| PUT | `/apply/audit` | ADMIN | 审批（批准/驳回，状态机约束） |
| GET | `/apply/all` | ADMIN | 分页查询全部申领（可按 status 过滤） |
| GET | `/apply/stat/dashboard` | ADMIN | 仪表盘统计 |
| GET | `/apply/stat/students` | ADMIN | 全部学生学年学分汇总（聚合，避免 N+1） |
| DELETE | `/apply/withdraw/{id}` | 本人/ADMIN | 撤回待审核记录 |
| POST | `/user/upload` | 已登录 | 上传证明图片（类型 + 魔数校验） |
| PUT | `/user/password` | 已登录 | 修改本人密码（需原密码） |
| GET | `/apply/audit-logs` | ADMIN | 分页查询业务审计日志（可按 `action` 过滤） |
| GET | `/user/internal/students` | 服务间 | 学生简要信息（仅内部直连，网关禁止外部访问） |

### 健康检查

6 个后端服务均接入 Spring Boot Actuator，仅暴露 `health` / `info`（`show-details: never`）：

- 存活/就绪探针：`GET /actuator/health`、`/actuator/health/liveness`、`/actuator/health/readiness`（网关白名单放行，无需 Token）
- 网关其他 `/actuator/**` 端点由 `ActuatorGuardWebFilter` 兜底：`/actuator/prometheus` 仅 ADMIN 可访问（匿名 401、非管理员 403），健康探针仍匿名放行；`docker-compose.yml` 中每个 Java 服务均基于 `/actuator/health` 配置 healthcheck，`credit-web` 等待网关健康后启动。
- **Prometheus 指标**：各服务暴露 `GET /actuator/prometheus`（Micrometer，带 `application` 标签），网关入口需 ADMIN Token 访问。
- **链路追踪**：入口生成/沿用 `X-Trace-Id` 并响应回写，网关 → Feign 下游透传，各服务日志带 `[traceId]`；`docker` profile 下输出 JSON 日志到 `logs/{服务}.json.log`（含 `traceId` 字段）。
- **审计日志**：提交/审批/删除/撤回申领写入 `sys_audit_log`（操作人、角色、动作、目标、IP、时间），写入失败不影响主业务。

完整列表见 `@Operation` 注解与 Knife4j 页面。

---

## 项目截图

截图基于本地运行实例（`deploy/sql/init.sql` 演示数据）实际拍摄，位于 `docs/screenshots/`：

| 登录界面 | 管理员仪表盘 |
| --- | --- |
| ![登录界面](docs/screenshots/1.png) | ![管理员仪表盘](docs/screenshots/2.png) |

| 审批管理 | 个人信息 |
| --- | --- |
| ![审批管理](docs/screenshots/3.png) | ![个人信息](docs/screenshots/4.png) |

| 我的获奖记录 | 提交学分申领 |
| --- | --- |
| ![我的获奖记录](docs/screenshots/5.png) | ![提交学分申领](docs/screenshots/6.png) |

| 比赛信息 | 技术社区 |
| --- | --- |
| ![比赛信息](docs/screenshots/7.png) | ![技术社区](docs/screenshots/8.png) |

---

## 目录结构

```
credit-system/
├── pom.xml                     # 父 POM：版本管理、编译与 repackage 配置
├── docker-compose.yml          # MySQL + Nacos + Redis + 6 服务 + 前端
├── Dockerfile / Dockerfile.web # 后端通用镜像 / 前端镜像
├── .dockerignore               # 裁剪 Docker 构建上下文（target/node_modules/logs 等）
├── .gitattributes              # 统一行尾（sh 强制 LF、图片按二进制）
├── .env.example                # 环境变量样例
├── deploy/
│   ├── nginx/nginx.conf        # 前端静态托管 + /api 反代
│   ├── nacos/                  # Nacos 配置中心示例配置与发布脚本（README + 6 个 yml）
│   ├── sql/init.sql            # 数据库初始化脚本
│   └── demo-uploads/           # 演示证明图片（占位 PNG，init.sql 引用）
├── docs/screenshots/           # README 截图（PNG）
├── credit-common/              # 共享库（JWT、上下文、异常、分页、校验）
├── credit-gateway/             # 网关：鉴权、RBAC、路由、CORS
├── credit-auth/                # 认证服务
├── credit-user/                # 用户与文件服务
├── credit-competition/         # 比赛信息服务
├── credit-apply/               # 申领与统计服务
├── credit-community/           # 社区服务
└── credit-web/                 # Vue 3 前端
```

---

## 测试与质量

```bash
mvn -B clean verify                        # 后端编译 + 单元测试 + JaCoCo 覆盖率门槛（共 175 个用例）
cd credit-web
npm run lint                               # ESLint 9 flat config + eslint-plugin-vue
npm run test                               # Vitest 单元测试（jsdom，69 个用例）
npm run test:coverage                      # 覆盖率报告 + 门槛（Statements/Lines ≥ 80%，Branches ≥ 75%，Functions ≥ 50%）
npm run build                              # 前端生产构建
```

后端测试分布（`target/surefire-reports`）：

| 模块 | 用例数 | 覆盖内容 |
| --- | --- | --- |
| credit-common | 27 | JWT 签发校验、学分规则、图片魔数、AuthGuard、全局异常处理、traceId 过滤器 |
| credit-gateway | 32 | 网关鉴权/RBAC/白名单、登录限流、traceId 透传、Actuator 端点防护、Nacos 配置接入 |
| credit-auth | 9 | 登录、失败限流、禁用拦截、`/auth/me` |
| credit-user | 27 | 资料/密码、指导教师管理、文件上传与路径穿越防护、学生简要信息 |
| credit-competition | 10 | 比赛 CRUD 权限与时间区间校验 |
| credit-apply | 56 | 申领提交、审批状态机、越权、统计服务（跨服务聚合/降级）、审计日志、缓存命中与失效、图片清理 |
| credit-community | 14 | 发帖/公告权限、作者与管理员删除/编辑权限、回复规则 |

JaCoCo 覆盖率门槛（`mvn verify` 强制执行）：统计口径为 Controller/Service 业务类（排除 entity/dto/vo/config/mapper 及内部类），各模块 **行 ≥ 60%、分支 ≥ 50%**，报告输出到 `credit-*/target/site/jacoco/index.html`。实际基线：行 63.5%~94.0%、分支 52.0%~82.1%（common 行 63.5%、gateway 93.3%、auth 89.8%、user 77.4%、competition 81.2%、apply 94.0%、community 77.3%）。

CI（GitHub Actions）在每次 push / PR 时执行：

- `后端构建与测试`：`mvn clean verify`（编译 + 测试 + JaCoCo 门槛），上传覆盖率报告
- `前端构建`：`lint` + `test:coverage` + `build`
- `Docker 镜像构建冒烟`：构建 `credit-gateway` 后端镜像与 `credit-web` 前端镜像（不推送）

见 `.github/workflows/ci.yml`。

安全要点已在代码层面落实：

- JWT 密钥外置、启动校验长度；Token 带 `jti`/`iss`/`aud`。
- 网关覆盖式写入 `X-User-Id`/`X-Username`/`X-Role`，客户端伪造身份头无效。
- 管理端接口双重校验：网关 RBAC + 业务服务 `AuthGuard`。
- 路由守卫向服务端 `/auth/me` 确认角色后再放行受限页面，篡改本地 `localStorage` 无效。
- 密码全链路 BCrypt；登录失败 5 次锁定 5 分钟；网关层对 `/auth/login` 按 IP 限流（默认 20 次/分钟，返回 429）。
- 图片上传白名单扩展名 + 文件头魔数校验，禁止路径穿越。
- 统一异常处理，不向前端泄露堆栈与内部信息。

---

## 贡献指南

欢迎提交 Issue 与 Pull Request，请先阅读 [CONTRIBUTING.md](CONTRIBUTING.md) 与 [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md)。

## 安全策略

如发现安全漏洞，请**不要**公开提交 Issue，按 [SECURITY.md](SECURITY.md) 的流程私下反馈。

## 许可证

本项目基于 [MIT License](LICENSE) 开源。
