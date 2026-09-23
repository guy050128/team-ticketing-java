# 工单协作后端收尾计划

目标：保留当前单机低内存部署，把已有认证、团队和工单 API 补成可演示的完整业务闭环。

## 阶段一：核心流程与边界

- [x] 工单支持截止时间、详情和字段编辑；状态迁移规则集中维护，重复状态更新不写入审计。
- [x] 确认团队成员权限、分页输入和并发冲突响应。
- [x] 团队成员可查询同团队成员列表。
- [x] 本机构建通过，并在 ECS 上验证注册、项目、工单与审计链路。

涉及 `ticket/Ticket.java`、`ticket/TicketController.java`、`ticket/TicketRepository.java` 和权限接口。

## 阶段二：通知与统计

- [x] 使用 Flyway V2 创建站内通知表及项目截止时间索引。
- [x] 指派和状态更新写入接收者通知，提供收件箱和已读接口。
- [x] 提供按状态、优先级和逾期数汇总的项目统计接口。
- [x] 用业务规则单元测试覆盖状态迁移和通知接收者选择。

涉及 `db/migration/V2__notifications_and_due_index.sql`、`notification/`、`ticket/TicketRepository.java` 和统计接口。

## 阶段三：交付

- [x] 编写接口请求示例、状态规则及阶段开发记录。
- [x] 在本机打包 JAR，备份 ECS 数据库，再更新现有容器。
- [x] 检查健康端点、核心 API、容器内存和现有站点状态。

约束：ECS 只有 1.6GB 内存；沿用 MySQL 与现有 Compose，不增加 Redis 或消息队列；API 保持监听 `127.0.0.1:18080`。
