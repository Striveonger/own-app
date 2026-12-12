# A转账给B事务实验 — 需求文档

## 1. 背景与目标

本项目（own-app）目前只有一张 `t_alloc` 表用于号段分配，缺少数据库事务操作的验证能力。本次需求旨在搭建一个简化版的转账实验环境，用于验证 Spring `@Transactional` 的事务一致性和并发控制能力。

**核心场景**：A 向 B 转账 N 元，要求 A 扣款和 B 入账两个操作在同一个事务中完成——要么同时成功，要么同时回滚。

## 2. 技术决策

| 决策项 | 结论 |
|---|---|
| 金额存储 | BIGINT，单位：**分**（避免浮点精度问题） |
| 主键策略 | BIGINT，走号段模式（own-leaf），不用 VARCHAR 或自增 |
| 事务范围 | 单服务本地事务（`@Transactional`），不涉及分布式事务 |
| 乐观锁 | `t_balance` 加 `version` 字段，用于并发冲突验证 |

## 3. 技术栈

| 层 | 选型 |
|---|---|
| 语言 / 框架 | Java 17 + Spring Boot 3.5.3 |
| ORM | MyBatis-Flex 1.9.3 |
| 数据库迁移 | Liquibase（JSON 格式 changelog） |
| 数据库 | MySQL 8.x |
| 事务管理 | Spring `@Transactional`（已由 own-db 启用） |
| ID 生成 | own-leaf 号段模式 |
| 基类 | `BaseEntity`（位于 `own-commons/own-db`，提供 createBy / updateBy / createTime / updateTime / deleted） |

## 4. 表结构设计

### 4.1 结论：只需要两张表

| 表名 | 用途 | 必要性 |
|---|---|---|
| `t_balance` | 余额表（同时充当账户表） | **必须** |
| `t_bill` | 账单表（转账记录） | **必须** |

不需要额外的 `t_account`（账户表）：实验场景简单，有余额记录即表示账户存在。

不需要 `t_transaction_log`（审计日志表）：`t_bill` 本身已记录每笔转账的完整信息。

### 4.2 t_balance（余额表）

| 字段 | 类型 | 约束 | 默认值 | 说明 |
|---|---|---|---|---|
| `id` | BIGINT | PK, NOT NULL | — | 主键（号段生成） |
| `account_id` | VARCHAR(64) | UNIQUE, NOT NULL | — | 账户ID（如 "A"、"B"） |
| `balance` | BIGINT | NOT NULL | 0 | 当前余额（单位：分） |
| `version` | INTEGER | NOT NULL | 0 | 乐观锁版本号 |
| `create_time` | TIMESTAMP | — | CURRENT_TIMESTAMP | 创建时间 |
| `update_time` | TIMESTAMP | — | CURRENT_TIMESTAMP | 更新时间 |
| `deleted` | SMALLINT | — | 0 | 逻辑删除(0否 1是) |

> `version` 字段用于并发转账验证：两个事务同时读取 A 的余额并扣款时，只有一个能通过版本号校验成功——演示乐观锁防超扣。

### 4.3 t_bill（账单表）

| 字段 | 类型 | 约束 | 默认值 | 说明 |
|---|---|---|---|---|
| `id` | BIGINT | PK, NOT NULL | — | 主键（号段生成） |
| `from_account` | VARCHAR(64) | NOT NULL | — | 付款方账户ID |
| `to_account` | VARCHAR(64) | NOT NULL | — | 收款方账户ID |
| `amount` | BIGINT | NOT NULL | — | 转账金额（单位：分） |
| `status` | SMALLINT | NOT NULL | 0 | 状态：0-处理中, 1-成功, 2-失败 |
| `remark` | VARCHAR(256) | — | — | 备注 |
| `create_time` | TIMESTAMP | — | CURRENT_TIMESTAMP | 创建时间 |
| `update_time` | TIMESTAMP | — | CURRENT_TIMESTAMP | 更新时间 |
| `deleted` | SMALLINT | — | 0 | 逻辑删除(0否 1是) |

> `status` 追踪转账生命周期：`0-处理中 → 1-成功` 或 `0-处理中 → 2-失败`，直观验证事务回滚时状态是否正确。

## 5. 事务实验场景

### 5.1 正常转账

```
1. 开启事务
2. 查询 A 余额 ≥ 转账金额（否则抛异常回滚）
3. A 余额扣减（version + 1）
4. B 余额增加（version + 1）
5. 插入 t_bill（status = 1-成功）
6. 提交事务
```

### 5.2 异常回滚

```
1. 开启事务
2. A 余额扣减成功
3. B 余额增加时抛异常（如：账户不存在）
4. 事务回滚 → A 余额恢复，账单不产生
```

### 5.3 并发冲突（乐观锁验证）

```
1. 线程1 读取 A（version=0, balance=10000 分）
2. 线程2 读取 A（version=0, balance=10000 分）
3. 线程1 扣减 5000 → UPDATE SET balance=5000, version=1 WHERE id=? AND version=0 → 成功
4. 线程2 扣减 8000 → UPDATE SET balance=2000, version=1 WHERE id=? AND version=0 → 失败（受影响行数=0）
```

## 6. 文件清单

### 6.1 Liquibase 迁移脚本（参考 changelog-alloc.json 格式）

| 文件 | 说明 |
|---|---|
| `schema/changelog-balance.json` | 创建 `t_balance` 表 |
| `schema/changelog-bill.json` | 创建 `t_bill` 表 |
| `data/changelog-balance.json` | 初始化余额数据 |
| `data/sql/changelog-balance.sql` | 余额初始化 SQL（A=100000分, B=50000分） |

> 同时需更新 `changelog-root.yaml`，加入新的 include 引用。
>
> **实际落地修正(2026-12-11)**：① 本项目的表文件改为聚合入口 `changelog-app.json`(schema 前 data 后),root 只留 3 段;② 未新增 `data/sql/changelog-balance.sql`,余额初始化直接用 `insert` + `sqlCheck` 幂等前置;③ **不再自带 `data/changelog-alloc.json` + `data/sql/`** —— `t_alloc` 建表与 `DEFAULT_SEQ` 号段种子已回灌到 own-leaf(随 `changelog/changelog-leaf.json` 一条 include 落库),本项目不再重复维护;④ 审计列 `create_by`/`update_by` 按 own-commons 口径取 `VARCHAR(50)` 且排在 `create_time` 前。

### 6.2 Java 代码（后续实现阶段）

| 文件 | 说明 |
|---|---|
| `entity/BalanceEntity.java` | extends BaseEntity, @Table("t_balance") |
| `entity/BillEntity.java` | extends BaseEntity, @Table("t_bill") |
| `mapper/BalanceMapper.java` | extends BaseMapper<BalanceEntity> |
| `mapper/BillMapper.java` | extends BaseMapper<BillEntity> |
| `service/TransferService.java` | @Transactional 转账逻辑 |
| `service/impl/TransferServiceImpl.java` | 转账实现 |

## 7. 验证方式

1. **正常转账测试**：A 扣款 + B 入账 + 账单生成，验证三者状态一致
2. **异常回滚测试**：模拟 B 账户不存在，验证 A 余额恢复、无脏数据
3. **并发测试**：多线程同时转账，验证乐观锁生效且余额无误
