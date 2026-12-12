# own-auth 引入后正向测试报告

- **报告编号**: TR-OWN-AUTH-FWD-20261212
- **被测系统**: own-app / internal/service(引入 `com.striveonger.common:own-auth:0.1.3`)
- **测试类型**: 正向测试(Happy Path,端到端 HTTP 实测)
- **执行人**: Mr.Lee(AI 辅助执行)
- **执行时间**: 2026-12-12 10:32 ~ 10:35 (+08:00)
- **结论**: **通过** —— 12 项正向断言全部通过,无产品缺陷

---

## 1. 测试环境

| 项 | 值 |
|---|---|
| 应用 | own-app,Spring Boot,`mvn spring-boot:run` 本机启动 |
| 地址/端口 | http://localhost:18081(context-path `/`) |
| 外部配置 | `internal/configs/app-config.yaml`(`@config.folder.path@` 注入) |
| 数据库 | MySQL 127.0.0.1:3306 / own_app(Liquibase `drop-first: true`,dev 上下文,启动即重建并灌入种子数据) |
| 缓存 | Redis 127.0.0.1:6379(Sa-Token 会话 + Redisson) |
| 鉴权组件 | own-auth 0.1.3:Sa-Token(uuid token、`Authorization` header)+ AuthFilter + RBAC(`own.auth.rbac.enabled: true`) |
| 白名单 | `/api/v1/vlog/**`、`/api/v1/audio/**`、`/actuator/**`、`/api/user/login`、`/api/user/register`(内置放行) |

种子账号:`storage001`(角色 `storage`,已授权资源 `app-storage → /api/v1/storage/**`)。
> 注:因 Liquibase drop-first,本次对 `storage001` 口令哈希做了测试性重置(算法 `MD5(MD5(pwd)+MD5("Mr.Lee"))`,与 `UserAutoConfiguration#passwordEncoder` 一致),下次启动自动还原。

## 2. 测试范围

覆盖 own-auth 引入后的全部正向链路:

1. 白名单放行(游客访问)
2. 注册 → 登录 → Token 签发(Sa-Token)
3. 登录态获取用户信息
4. 修改用户资料并回读
5. RBAC 授权用户访问受保护资源(写/读/全量)
6. 登出

## 3. 用例与结果

| # | 用例 | 接口 | 断言 | 实际结果 | 结论 |
|---|------|------|------|----------|------|
| F1 | 白名单游客浏览 vlog | `GET /api/v1/vlog/list?userId=1000001`(无 token) | 200 且 `message=Success` | 200,返回 10 条推荐 ID | ✅ PASS |
| F2 | 新用户注册 | `POST /api/user/register`(username=fp_pos_1212) | `message=用户注册成功` | `{"state":200,...,"用户注册成功"}` | ✅ PASS |
| F3 | 注册用户登录 | `POST /api/user/login` | `message=登录成功` 且返回 uuid token | token=`9e72bfae-89a1-…`(与 `token-style: uuid` 一致) | ✅ PASS |
| F4 | 获取当前用户信息 | `GET /api/user/info` + `Authorization` | `username=fp_pos_1212`,含 id/email/ext | 返回完整 UserInfoVo | ✅ PASS |
| F5 | 修改用户资料 | `POST /api/user/update`(nickname=正向测试员) | `message=更新用户信息成功` | 200 更新成功 | ✅ PASS |
| F5+ | 资料回读验证 | `GET /api/user/info` | `nickname=正向测试员` | 已生效 | ✅ PASS |
| F3b | 授权用户登录 | `POST /api/user/login`(storage001) | `登录成功` + token | 200 | ✅ PASS |
| F4b | 授权用户信息 | `GET /api/user/info` | `username=storage001` | 200 | ✅ PASS |
| F6 | RBAC 授权接口写入 | `POST /api/v1/storage/fp_key2`(body `{"value":"hello-auth","description":"正向用例"}`) | 200 Success | 200 | ✅ PASS |
| F6+ | RBAC 授权接口读取 | `GET /api/v1/storage/fp_key2` | `value=hello-auth` 且时间戳一致 | 读回完全一致 | ✅ PASS |
| F6++ | RBAC 授权接口全量 | `GET /api/v1/storage/all` | 列表包含 fp_key | 200,含新键 | ✅ PASS |
| F7 | 登出 | `GET /api/user/logout` | `message=登出成功` | 200 | ✅ PASS |

**统计:12 / 12 通过,通过率 100%。**

### 补充验证(非正向失败项)

- 新注册用户 `fp_pos_1212`(无角色)访问 `/api/v1/storage/**` → `403 FORBIDDEN`。与 own-auth 判定链(白名单 → 未登录401 → 开关关闭放行 → 超管放行 → 未登记放行 → 有权放行 → 否则403,F-10)一致,**属设计预期行为**,证明 RBAC 已正确接管 `/api/v1/storage/**`(该 URI 已在 `t_resource` 登记)。

## 4. 执行过程中修正的测试脚本问题(非产品缺陷)

| 现象 | 定位 | 处置 |
|------|------|------|
| 首轮 `spring-boot:run` 启动失败,DataSource 未配置 | dev profile 的 `config.folder.path=./internal/configs` 为相对路径,插件以模块目录为工作目录解析不到外部配置 | 以绝对路径 `-Dconfig.folder.path=<repo>/internal/configs` 启动 |
| F5 断言误判 FAIL | 实际成功文案为「更新用户信息成功」而非 `Success` | 修正断言,回读验证通过 |
| F6 读回 `value:null` | 请求体字段名应为 `value`(KvStorage 实体字段),误用 `v` | 修正报文后通过 |

## 5. 遗留与建议

1. **种子账号明文口令未入文档**:`storage001` / `normal001` 的哈希无法反推,建议把明文口令登记到 `docs/guide` 或 `test/README.md`,否则每次 drop-first 后都要手动重置。
2. **正向测试脚本未沉淀**:`test/pytest-case` 下尚无 own-auth 相关用例文件,建议将本轮 curl 流程转成 pytest(`test-user-auth.py`)接入测试用例库。
3. **本轮仅覆盖正向**:401(无 token)、token 过期、重复注册、RBAC 403 等异常/边界项待做负向测试报告。

---
*附:执行日志 `/tmp/own-app-run2.log`;测试脚本 `/tmp/fp_auth_test.sh`、`/tmp/fp_auth_test2.sh`。*
