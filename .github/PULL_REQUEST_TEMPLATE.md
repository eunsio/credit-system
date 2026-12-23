## 变更说明

<!-- 这个 PR 做了什么，为什么这么做 -->

- 关联 Issue：Closes #<!-- 编号 -->

## 变更类型

- [ ] 缺陷修复（fix）
- [ ] 新功能（feat）
- [ ] 重构（refactor）
- [ ] 文档（docs）
- [ ] 构建 / CI / 依赖（chore）
- [ ] 安全加固（security）

## 影响范围

- 涉及模块：
- 是否涉及接口变更：
- 是否涉及数据库变更（已同步 `deploy/sql/init.sql`）：
- 是否新增环境变量（已同步 `.env.example` 与 README）：

## 验证方式

<!-- 列出你做了哪些验证：命令、接口调用、页面截图等 -->

- [ ] `mvn -B clean verify` 通过
- [ ] `cd credit-web && npm run build` 通过
- [ ] 涉及权限的改动已验证越权用例（普通用户访问管理接口被拒绝）

## 自检清单

- [ ] 身份与角色字段均取自服务端（`AuthGuard` / `LoginUserHolder`），未信任客户端入参
- [ ] 新增/修改的管理端接口已在网关 `ADMIN_RULES` 与业务层 `AuthGuard` 双处校验
- [ ] 未提交任何密钥、真实口令或 `.env` 文件
- [ ] 新增接口已补充 `@Operation` 与参数校验
- [ ] 文档已同步更新（README / CHANGELOG）
