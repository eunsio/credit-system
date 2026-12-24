# 安全策略

## 支持范围

| 版本 | 是否接收安全修复 |
| --- | --- |
| 1.x（当前 main） | ✅ |

## 报告漏洞

请**不要**通过公开 Issue 报告安全问题。请任选其一：

1. 在 GitHub 仓库页面使用 **Security → Report a vulnerability**（Private vulnerability reporting，直达链接：<https://github.com/in12s/credit-system/security/advisories/new>）；
2. 通过仓库所属项目维护者公开的联系方式反馈（见 README 中的项目信息）。

报告时请尽量包含：

- 受影响的模块、接口、版本或 commit；
- 复现步骤（最小化 PoC）；
- 影响范围与可能的利用方式；
- 如有可能，给出修复建议。

## 响应约定

- 收到报告后 **3 个工作日** 内确认；
- **7 个工作日** 内给出初步评估与处理计划；
- 修复发布后，在 `CHANGELOG.md` 中记录（不披露细节直至修复发布）。

## 已知的安全设计要求

部署与运维必须遵守以下约定，否则可能引入风险：

| 项 | 要求 |
| --- | --- |
| `JWT_SECRET` | 必须通过环境变量注入，≥ 32 字节；**禁止**使用示例值或提交到仓库 |
| 默认口令 | `init.sql` 中的 `123456` 仅用于本地演示；上线前必须修改管理员口令并清理演示账号 |
| 数据库账号 | 生产环境使用最小权限账号，禁止使用 `root` 默认口令 |
| 上传目录 | `FILE_UPLOAD_DIR` 指向独立卷，禁止与程序目录混放、禁止被 Nginx 直接列目录 |
| 网关暴露面 | `spring.cloud.gateway.discovery.locator.enabled=false` 必须保持关闭，仅暴露显式声明路由 |
| 身份头 | 业务服务只信任网关覆盖式写入的 `X-User-Id`/`X-Username`/`X-Role`；**业务服务端口不可直接对外暴露** |
| 图片访问 | `/uploads/**` 仅对 `GET` 放行（随机 UUID 文件名视为能力 URL），若部署环境不可接受，请改为带签名/代理下载 |

## 已知待加强项（非漏洞，属演进方向）

- 网关登录限流与登录失败计数当前基于单机内存，多实例部署需迁移到 Redis；
- 短信验证码服务尚未接入，手机号绑定仅保存号码；
- 审计日志仅覆盖申领关键动作（提交 / 审批 / 删除 / 撤回，见 `sys_audit_log`），尚未覆盖登录等全量操作，且暂无归档与保留策略；
- 链路追踪目前为轻量 traceId（MDC + `X-Trace-Id` 透传），尚未接入 OpenTelemetry / SkyWalking 等 APM；
- Prometheus 指标仅暴露 `/actuator/prometheus`，仓库未内置抓取与告警配置（可在部署环境自行接入）。
