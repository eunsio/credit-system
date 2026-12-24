# 更新日志

本项目遵循 [Keep a Changelog](https://keepachangelog.com/zh-CN/1.1.0/) 与 [语义化版本](https://semver.org/lang/zh-CN/)。

## [Unreleased]

### Changed

- README 系统架构图改用 Mermaid `flowchart` 渲染（GitHub 原生支持），补充 OpenFeign 聚合、Redis 缓存降级、Nacos 配置中心与可观测性说明，替代原先在等宽字体下易错位的 ASCII 图。
- CI 增加 `tags: ['v*']` 触发：推送版本标签时同样执行后端测试、前端构建与镜像冒烟；main 分支保护新增 `Docker 镜像构建冒烟` 为必需检查（与原两项共 3 项）。
- 新增 `.dockerignore`，裁剪 `target/`、`node_modules/`、`logs/`、`uploads/`、`.git/` 等构建上下文。

### Removed

- 移除 3 个没有任何 SQL 语句的空 Mapper XML（`CreditApplyMapper.xml`、`CommunityPostMapper.xml`、`UserMapper.xml`），对应接口均只继承 MyBatis-Plus `BaseMapper`，无需 XML 映射。

## [1.1.0] - 2026-12-24

### Security

- JWT 密钥从代码中移除，改为 `security.jwt.secret` 环境变量注入；启动时校验长度（≥ 32 字节），补齐 `jti` / `iss` / `aud` 声明。
- 网关新增管理端 RBAC 规则（方法 + 路径前缀），非管理员访问管理接口返回 403；关闭 `discovery.locator`，仅暴露显式声明路由。
- 网关对 `X-User-Id` / `X-Username` / `X-Role` 采取覆盖式写入，客户端伪造身份头失效。
- 业务服务全面接入 `AuthGuard`，所有涉及身份与角色的判断改由服务端完成；修复申领、社区、比赛等接口的越权与参数篡改问题（IDOR）。
- 密码全链路 BCrypt：登录校验、修改密码、指导教师新增/改密、`init.sql` 种子数据均改为哈希存储。
- 登录失败 5 次锁定 5 分钟；禁用账号登录返回 403。
- 图片上传增加扩展名白名单与文件头魔数校验（JPEG/PNG/GIF/WEBP），限制 10MB，删除接口校验文件名与路径。
- 统一全局异常处理，不再向前端泄露堆栈；全局异常兜底返回 500 通用提示。

### Added

- **跨服务聚合改造**：`credit-apply` 统计不再跨库 `LEFT JOIN sys_user`，改为通过 OpenFeign 调用 `credit-user` 内部接口 `GET /user/internal/students`（返回学生简要信息，不含密码）在应用层聚合；用户服务不可用时降级为仅按申领表口径统计。网关拦截 `/user/internal/**`、`/auth/internal/**`，禁止外部访问（含管理员 Token）。
- **数据库治理**：`credit-apply` 接入 Flyway 9.22.3（`V1__baseline_schema.sql` 幂等建表 + `V2__audit_log.sql` 审计表），启用 `baseline-on-migrate` 兼容存量库；新增 `sys_audit_log` 表与 `AuditLogService`，提交/审批/删除/撤回申领自动写审计日志，新增管理员查询接口 `GET /apply/audit-logs`。
- **可观测性**：网关与各服务统一透传 `X-Trace-Id`（入口生成或沿用，响应回写，Feign 下游透传，日志 MDC 输出）；`credit-common` 内置 `logback-spring.xml`（文本/JSON 双格式，`docker` profile 输出 JSON 文件 `logs/{服务}.json.log`）；各服务引入 `micrometer-registry-prometheus`，暴露 `GET /actuator/prometheus` 并带 `application` 标签；网关新增 `ActuatorGuardWebFilter` 保护自身监控端点（仅 ADMIN，健康探针放行）。
- **配置中心**：5 个业务服务引入 `spring-cloud-starter-alibaba-nacos-config`，声明 `spring.config.import: optional:nacos:<服务名>.yml?refresh=true`；网关 `LoginRateLimitFilter` 标注 `@RefreshScope`，限流阈值可在 Nacos 修改后热生效；`deploy/nacos/` 提供 6 个服务示例配置、`publish-config.sh` 一键发布脚本与使用说明。
- **统计缓存**：`credit-apply` 仪表盘与学年汇总接入 Redis 缓存（Spring Cache + `RedisCacheManager`，TTL 60s，空学年归一为 `all` 键），提交/审批/删除/撤回后主动清空 `applyStats` 缓存；缓存读写异常时由 `CacheErrorHandler` 降级直查数据库。`docker-compose.yml` 增加 Redis 7 服务。
- **版本升级**：Spring Boot 3.2.5 → 3.2.12、Spring Cloud 2023.0.1 → 2023.0.6、Spring Cloud Alibaba 2023.0.1.0 → 2023.0.1.3；全量构建、175 个单测、JaCoCo 门槛与本地冒烟均通过。
- 可观测性与健康检查：6 个后端服务接入 `spring-boot-starter-actuator`，仅暴露 `health` / `info`（`show-details: never`）并开启 liveness / readiness 探针；网关白名单放行 `/actuator/health/**`，`credit-auth` 安全配置同步放行；`docker-compose.yml` 为全部 Java 服务增加基于 `/actuator/health` 的 healthcheck，`credit-web` 等待网关健康后启动。
- 网关登录限流：新增 `LoginRateLimitFilter`（按 `X-Real-IP` → `X-Forwarded-For` → 对端地址识别客户端，固定 60s 窗口，默认 20 次/分钟），超限返回 429 并带 `Retry-After: 60`；可通过 `LOGIN_RATE_LIMIT_MAX_PER_MINUTE` / `LOGIN_RATE_LIMIT_ENABLED` 调整。
- JaCoCo 覆盖率门槛：根 POM 配置 `jacoco-maven-plugin 0.8.12`，`mvn verify` 强制校验行覆盖 ≥ 60%、分支覆盖 ≥ 50%（统计口径排除 entity/dto/vo/config/mapper 及内部类）；CI 上传各模块覆盖率报告。
- 后端单测补全（64 → 175 个用例）：新增 `UserControllerTest`（17）、`FileControllerTest`（8）、`CompetitionControllerTest`（10）、`CommunityControllerTest`（14）、`StatServiceImplTest`（4）、`CreditApplyQueryAndCleanTest`（11）、`LoginRateLimitFilterTest`（7）；网关鉴权测试补充健康探针白名单用例。
- 新增测试：traceId 过滤器（common 4 例 / gateway 3 例）、Feign traceId 透传（apply 2 例）、网关 Actuator 端点防护（5 例）、Nacos 配置接入回归（2 例）、统计缓存失效器（3 例）与缓存行为集成测试（4 例）、审计日志服务/接口（6 例）、用户服务学生简要信息（2 例）。
- 前端覆盖率门槛：Vitest 配置 `thresholds`（Statements/Lines ≥ 80%、Branches ≥ 75%、Functions ≥ 50%）；新增 `userApi.test.js`（9 个用例）补齐 `api/user.js` 参数约定测试，前端用例 57 → 69。
- 前端接口前缀可配置：`request.js` 的 `baseURL` 改为 `import.meta.env.VITE_API_BASE || '/api'`，`.env.example` 增加 `VITE_API_BASE` 说明。
- CI 新增 `Docker 镜像构建冒烟` job：构建 `credit-gateway` 后端镜像与 `credit-web` 前端镜像（不推送，启用 GHA 缓存）；前端 job 改跑 `npm run test:coverage`；新增并发分组自动取消过期运行。

- 认证服务新增 `GET /auth/me`，以数据库为准返回当前登录用户并校验禁用状态；前端路由守卫改为异步向服务端确认角色后再放行受限页面，篡改 `localStorage.userInfo` 无法越权进入管理页面。
- 演示数据证明图片：新增 `deploy/demo-uploads/` 40 张占位 PNG（按奖项名称生成），`init.sql` 中的外链全部改为 `/uploads/*.png`；`docker-compose` 下 `credit-user` 启动时自动补齐到共享上传卷。
- `credit-auth` 新增 `AuthServiceTest`（9 个用例）：登录成功/失败/禁用/锁定、`/auth/me` 脱敏与异常分支。
- `credit-common` 自动配置：JWT、MyBatis-Plus 分页插件（`PaginationInnerInterceptor`）、Web MVC 拦截器与全局异常处理器，通过 `AutoConfiguration.imports` 注册。
- 学分规则 `CreditRules`：0.5 步长、0 < 分值 ≤ 10，服务端校验并可给出建议分值。
- 申领审批状态机：`待审核→批准/驳回`、`已驳回→批准（复核）`，其余迁移拒绝；审批人取自登录态。
- 统计聚合接口 `GET /apply/stat/students`：一次返回全部学生学年学分汇总，替代前端逐人查询。
- 部署与运维：`Dockerfile`、`Dockerfile.web`、`docker-compose.yml`、`deploy/nginx/nginx.conf`、`.env.example`。
- 仓库治理：`README.md`、`CONTRIBUTING.md`、`SECURITY.md`、`CODE_OF_CONDUCT.md`、`LICENSE`（MIT）、CI 工作流、Dependabot。
- 前端工程化：ESLint 9 flat config + `eslint-plugin-vue`（`npm run lint`）；Vitest + jsdom + `@vue/test-utils` 单元测试（`npm run test` / `test:coverage`），52 个用例覆盖请求拦截器、用户 Store、apply API 参数约定、安全中心、路由守卫，以及 `ApplyManage`（服务端分页/审批状态机/驳回必填/复核通过）与 `CompetitionList`（状态标签/筛选/新增编辑删除）两个核心页面。
- 仓库收尾：删除误提交的 0 字节文件 `credit-app-tmp`；README 徽章与 Issue 模板中的旧组织链接统一为 `in12s/credit-system`；新增 `.gitattributes` 固定行尾（`*.sh` 强制 LF、图片/归档为二进制）；`deploy/nacos/publish-config.sh` 补充可执行位；`SECURITY.md` 的「已知待加强项」按第三部分现状更新，`CONTRIBUTING.md` 的开发环境与提交前检查对齐当前工具链（Node 22、Redis、lint/test:coverage）。

### Fixed

- 分页不生效：补全 MyBatis-Plus 分页插件，并在服务端限制 `size ≤ 100`。
- 统计接口 `totalApprovedCredits` 使用 `Long` 接收 `SUM(decimal)` 导致小数截断，改为 `BigDecimal`。
- 前端 `stores/user.js` 登录把整个响应对象写入 token 的缺陷。
- 前端请求拦截器将登录接口的 401 误判为登录过期并强制跳转，现单独区分。
- 前端审批列表"假分页"（前端切片）：改为服务端分页并按状态过滤。
- 前端学生数据列表与仪表盘逐学生请求产生的 N+1，改为单次聚合查询。
- 前端修改密码调用签名与后端不一致（query 参数 → JSON body）。
- 前端 ECharts 全量引入导致路由 chunk 超过 1MB，改为按需引入并拆分 vendor 分包。
- favicon 指向不存在的 `/vite.svg`，改为提供 `public/favicon.svg`。
- 移除安全中心里使用固定验证码 `888888` 的伪校验。

### Changed

- `Dockerfile` 的 `JAVA_OPTS` 显式加入 `-Dfile.encoding=UTF-8`，避免 Nacos 配置含中文时在非 UTF-8 默认编码环境解析失败。
- `docker-compose.yml` 新增 `redis` 服务并让 `credit-apply` 依赖其健康检查。
- 全部 `application.yml` 改为环境变量占位符（12-Factor），数据库、Nacos、JWT、CORS、上传目录均可外部注入。
- 网关 CORS 由通配来源改为 `allowedOriginPatterns` 显式白名单。
- 各服务补齐 `spring-boot-maven-plugin`，产物为可直接 `java -jar` 的可执行 jar。
- 申领表新增 `idx_status` 索引与 `uk_user_award_year` 唯一约束（同一学年不可重复申领同一奖项）。
- 移除仓库中未使用的 fastjson 依赖。

### Removed

- 仓库中的 `credit-defense/` 演示演练 HTML 资源（含第三方打包的 ECharts / highlight.js 副本，避免许可与仓库体积问题）。
- 硬编码 JWT 密钥的 `JwtUtils`。
- 认证服务的 GET `/auth/login` 调试接口。
- Security 页面的模拟验证码发送逻辑（短信服务尚未接入，改为仅保存手机号）。

## [1.0.0]

- 课程设计初版：Spring Cloud 微服务 + Vue 3 前端，实现学分申领、审批、统计、比赛信息与技术社区功能。

[Unreleased]: https://github.com/in12s/credit-system/compare/v1.1.0...HEAD
[1.1.0]: https://github.com/in12s/credit-system/compare/v1.0.0...v1.1.0
[1.0.0]: https://github.com/in12s/credit-system/releases/tag/v1.0.0
