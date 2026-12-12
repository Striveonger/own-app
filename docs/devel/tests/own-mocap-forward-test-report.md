# own-mocap 正向测试报告

- **报告编号**: TR-OWN-MOCAP-FWD-20261212
- **被测系统**: own-app / internal/service, 集成 `com.striveonger.common:own-mocap:0.1.3`
- **测试类型**: Spring Boot 随机端口 HTTP 集成测试
- **执行时间**: 2026-12-12 18:13–18:14 (+08:00)
- **结论**: **通过** —— 1 个集成测试通过；捕捉记录、管理员查询和 RBAC 拒绝均符合预期

## 测试环境

| 项 | 值 |
|---|---|
| Java / Spring Boot | Java 17 / Spring Boot 3.5.3 |
| 数据库 / 缓存 | 本机 MySQL、Redis |
| 测试命令 | `mvn -f internal/service/pom.xml -Dtest=MocapIntegrationTest test` |
| 数据安全 | 测试覆盖 `spring.liquibase.drop-first=false`，未清库 |

Liquibase 检查到当前数据库的 30 个 changeset 均已执行、没有待执行变更；测试同时断言 `create-table-mocap` changeset 与 `app-mocap` RBAC 资源已存在。本次验证使用已有数据库状态，未在空白 schema 上执行初始化演练。

## 用例与结果

| 用例 | 验证内容 | 实际结果 | 结论 |
|---|---|---|---|
| M1 启动自动装配 | mocap 异步消费服务、保留期清理任务启动；启动校验发现 1 个 `@Capture` 点 | 均正常启动 | ✅ PASS |
| M2 HTTP 写入与采集 | 超级管理员 `POST /api/v1/storage/{key}` | 业务响应 `state=200`；异步写入一条 `MemoryStorageController#save` 记录，`state=1` | ✅ PASS |
| M3 分页记录查询 | `GET /api/mocap/list?tag=MemoryStorageController&motion=save` | HTTP 200，读回成功记录 | ✅ PASS |
| M4 动作字典查询 | `GET /api/mocap/tags?keyword=MemoryStorageController` | HTTP 200，包含 `MemoryStorageController/save` | ✅ PASS |
| M5 非管理员 RBAC | `storage001` 查询 `/api/mocap/list` | own-auth 响应体 `state=403`，缺少 `app-mocap` 授权 | ✅ PASS |

M5 的 HTTP 状态仍为 200，这是 own-auth `Result` 响应封装的行为；拒绝状态通过响应体 `state=403` 表示。捕捉点未配置自定义 `CaptureTag`，因此 `args` / `result` 为空，不记录请求参数和值。

**统计: 1 / 1 集成测试通过。** 测试通过测试上下文中的 Sa-Token 管理员身份签发 token，再通过 HTTP 请求验证 RBAC 与接口；不覆盖管理员密码登录流程。

## 集成内容

- `own-mocap` 由 `own-bom:0.1.3` 管理版本；在外部配置中启用并扫描 mocap mapper。
- 主 Liquibase changelog 引入模块 changelog；RBAC 登记 `/api/mocap/**`，不向普通角色授予权限。
- 在记忆存储 HTTP 写入方法上添加 `@Capture`。
- own-mocap 0.1.3 的 `MocapController` bean 缺少 Spring MVC 控制器注解；新增轻量子类注册其继承的查询映射。

测试通过外部配置连接已有数据库，未执行数据清理。测试与本轮早期验证已在 `t_mocap` 留下捕捉审计记录；这些记录未删除。
