# Nacos 配置中心（可选）

本目录提供各服务在 Nacos 配置中心的**示例配置**，用于演示动态配置能力。
不导入这些配置时，服务会回退到 `application.yml` 里的本地默认值（`spring.config.import` 使用 `optional:` 前缀），因此**本地开发不强制依赖配置中心**。

## dataId 约定

| dataId | group | 对应服务 | 示例文件 |
| --- | --- | --- | --- |
| `credit-gateway.yml` | `DEFAULT_GROUP` | 网关 | [`credit-gateway.yml`](credit-gateway.yml) |
| `credit-auth.yml` | `DEFAULT_GROUP` | 认证 | [`credit-auth.yml`](credit-auth.yml) |
| `credit-user.yml` | `DEFAULT_GROUP` | 用户 | [`credit-user.yml`](credit-user.yml) |
| `credit-competition.yml` | `DEFAULT_GROUP` | 竞赛 | [`credit-competition.yml`](credit-competition.yml) |
| `credit-apply.yml` | `DEFAULT_GROUP` | 申领 | [`credit-apply.yml`](credit-apply.yml) |
| `credit-community.yml` | `DEFAULT_GROUP` | 社区 | [`credit-community.yml`](credit-community.yml) |

约定：dataId = `${spring.application.name}.yml`，group = `DEFAULT_GROUP`，格式为 YAML。

## 导入方式

### 方式一：一键脚本（本地 Nacos 未开启鉴权时）

```bash
# Nacos 地址默认为 http://127.0.0.1:8848，可用 NACOS_ADDR 覆盖
sh deploy/nacos/publish-config.sh
```

脚本会依次调用 Nacos OpenAPI `POST /nacos/v1/cs/configs` 发布本目录下所有 `*.yml`。

### 方式二：Nacos 控制台手工创建

1. 打开 `http://localhost:8848/nacos`（默认账号 `nacos` / `nacos`）
2. 进入「配置管理 → 配置列表 → 新建配置」
3. Data ID 填 `credit-gateway.yml`，Group 填 `DEFAULT_GROUP`，格式选 `YAML`，粘贴对应文件内容并发布

## 可动态生效的配置

服务启动后，修改 Nacos 中的配置并**发布**，部分配置无需重启即可生效（`refresh=true`）：

| 服务 | 配置项 | 说明 |
| --- | --- | --- |
| `credit-gateway` | `security.login-rate-limit.max-per-minute` | 登录接口单 IP 每分钟最大请求数（`LoginRateLimitFilter` 标注 `@RefreshScope`） |
| `credit-gateway` | `security.login-rate-limit.enabled` | 是否启用登录限流 |
| 网关路由 | `spring.cloud.gateway.routes` | 路由规则，配合 `RefreshScope` 可热变更（示例配置未包含，按需添加） |

修改后验证：在 Nacos 把 `credit-gateway.yml` 里的 `max-per-minute` 从 20 改为 2，连续请求 `/auth/login` 第 3 次即返回 429，再改回 20 后恢复。

## 优先级说明

- Spring Cloud 配置顺序：**Nacos 配置中心 > 本地 `application.yml` > 服务默认值**
- 环境变量（如 `JWT_SECRET`）仍是最高优先级的注入入口；**不要把生产密钥直接写进 Nacos 示例文件并提交到仓库**
- 配置项名与本地 `application.yml` 一致，只写需要覆盖的键即可

## 常见问题

- **Windows 下启动日志出现 `YAMLException: java.nio.charset.MalformedInputException`**：Nacos 客户端解析配置时按 JVM 默认编码把字符串转字节，中文 Windows 上默认是 GBK，配置中含中文注释就会解析失败。解决方式：启动参数加 `-Dfile.encoding=UTF-8`（`Dockerfile` 已内置，本地 IDE 可在 VM options 中配置）。

- **启动日志出现 `config[dataId=credit-gateway.yml, group=DEFAULT_GROUP] is empty`**：说明 Nacos 上还没发布该配置，服务使用本地默认配置继续启动，属正常现象。
- **Nacos 开启鉴权后**：需在 `application.yml` 的 `spring.cloud.nacos.config` 下补充 `username` / `password`，或通过环境变量注入，切勿提交真实凭据。
