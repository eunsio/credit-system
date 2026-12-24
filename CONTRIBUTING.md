# 贡献指南

感谢你愿意为 **创新学分申领管理平台** 做出贡献！无论是修 Bug、补测试、改进文档还是提新功能，都欢迎。

## 开始之前

1. 先搜索 [Issues](../../issues) 与 [Pull Requests](../../pulls)，避免重复工作；
2. 较大的改动（新功能、跨模块重构）请先开 Issue 讨论方案，达成一致后再动手；
3. 安全相关问题请勿公开提 Issue，见 [SECURITY.md](SECURITY.md)。

## 开发环境

- JDK 17、Maven 3.9+
- Node.js 22+、npm 10+（与 `credit-web/package.json` 的 `engines` 及 CI 保持一致）
- MySQL 8.0+、Nacos 2.x
- Redis 7（可选：`credit-apply` 统计缓存，未启动时自动降级直查数据库）

```bash
# 数据库
mysql -uroot -p < deploy/sql/init.sql
# 环境变量
cp .env.example .env   # 设置 JWT_SECRET
# 后端
mvn -B clean package -DskipTests
# 前端
cd credit-web && npm ci
```

## 分支与提交

- 从 `main` 切出功能分支：`feat/xxx`、`fix/xxx`、`docs/xxx`、`refactor/xxx`、`chore/xxx`；
- 提交信息遵循 [Conventional Commits](https://www.conventionalcommits.org/zh-hans/)：

```
feat(apply): 审批支持修正核准学分
fix(gateway): 修复 /uploads 静态资源 401
docs(readme): 补充 docker compose 部署说明
```

常见 scope：`gateway`、`auth`、`user`、`apply`、`competition`、`community`、`common`、`web`。

## 代码约定

### 后端（Java）

- 统一使用 `Result<T>` 返回体；业务错误抛 `BizException`，由全局异常处理器转换为 HTTP 状态码；
- **任何涉及身份的字段（userId / auditorId / role）必须由服务端从 `LoginUserHolder`/`AuthGuard` 获取**，禁止信任客户端入参；
- 管理端接口在网关规则与业务层 `AuthGuard` 双处校验，两层都要加；
- 新增接口需在 Controller 上补充 `@Operation` 与参数校验（`@Valid` + Bean Validation）；
- SQL 禁止拼接外部字符串，动态条件使用 MyBatis-Plus `LambdaQueryWrapper` 或 XML `<if>`；
- 涉及多表写操作需加 `@Transactional(rollbackFor = Exception.class)`；
- 新增配置项以 `${ENV:default}` 形式写入 `application.yml`，并在 `.env.example` 与 README 配置表中登记；
- 涉及数据库变更必须同步更新 `deploy/sql/init.sql`。

### 前端（Vue 3）

- 组合式 API + `<script setup>`，样式使用 `<style scoped>` 与 `global.css` 中的 CSS 变量；
- 接口调用统一放在 `src/api/*.js`，不要在组件中直接使用 axios；
- 新增页面需在 `src/router/index.js` 注册，并按需配置 `meta.roles`；
- 依赖体积：新增库前先评估影响，必要时加入 `vite.config.js` 的 `manualChunks`。

### 提交前检查

```bash
mvn -B clean verify
cd credit-web
npm run lint
npm run test:coverage
npm run build
```

PR 需通过 CI（见 `.github/workflows/ci.yml`），且不引入新的编译告警与越权风险。

## Pull Request

- 描述中说明：改了什么、为什么改、如何验证（附接口/页面截图更好）；
- 关联 Issue：`Closes #12`；
- 一次 PR 只做一件事，避免大而全；
- 涉及接口变更需同步更新 README 的接口表与前端调用方。

## 行为准则

参与本项目即表示你同意遵守 [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md)。
