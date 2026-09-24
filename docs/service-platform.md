# 工单客服管理系统实现说明

## 当前范围

本次在原团队协作工单项目旁边新增独立的客户服务工单域。原有团队、项目和协作工单接口继续保留。新增角色为 `CUSTOMER`、`SUPPORT`、`WORKER`、`ADMIN`；客户可自助注册，员工账号只能由管理员创建，员工工号由系统生成。

本地前端入口：`web/service-demo.html`（启动后访问 `http://localhost:8080/service-demo.html`）。客户、客服、工作人员和管理员都通过后端登录 API 身份验证；页面用 JWT 调用真实接口，工单、消息、流转记录、员工、模板、评价和通知保存在本机 MySQL。演示数据由 `local` 配置启动时幂等初始化。UI 不允许直接切换伪造角色。

## 已实现的后端功能

- 客户账号角色固定为 CUSTOMER；员工只能由管理员 API 创建；工号为 `KF`、`GZ` 或 `AD` 前缀加用户编号。
- 工单编号按上海时区日期加当日数据库流水生成，例如 `GD20260924000001`。唯一索引和 MySQL 原子流水更新避免并发重复。
- 工单支持客户提交、本人查询、受理、人工派单、工作人员开始处理、提交结果、客户确认交付、评价、取消及完整事件记录。
- 客服可以按客户账号查询历史工单。手机号辅助匹配会返回 `UNVERIFIED_CONTACT`，不将未验证手机号冒充为已确认身份。
- 客服打开工单可通过客户上下文接口一次获得精确账号匹配的历史工单和客户联系信息；支持按工单类别管理快捷回复模板。
- 派单建议按技能类别、技能等级、在手工单难度权重和同类历史处理速度排序。推荐只供参考，客服必须确认；不满足技能或在岗条件时，人工覆盖需写原因。
- 工作人员可以提交转派申请；客服审批后需选定新工作人员并写审批说明；派遣和转派路径分别保存。
- 工单聊天消息写入 MySQL。站内通知持久化，并通过已鉴权的 `/ws` STOMP 用户队列实时推送。
- 交付评价包括服务态度、处理速度、解决效果三个 1–5 分维度，每张工单最多一条评价。
- 邮件和短信的投递意图被记录为 `NOT_CONFIGURED`，管理员可通过 API 查看记录。没有邮箱、短信服务商凭据时系统不会声称已发送。

## 接口一览

所有 `/api/v1/service/**` 接口都需要 `Authorization: Bearer <JWT>`。

| 用途 | 方法与路径 | 角色 |
| --- | --- | --- |
| 客户创建账号 / 登录 | `POST /api/v1/auth/register`、`POST /api/v1/auth/login` | 公开入口；注册始终创建客户 |
| 服务类别 | `GET /api/v1/service/categories` | 登录用户 |
| 提交与查询工单 | `POST /api/v1/service/tickets`、`GET /api/v1/service/tickets` | 客户；列表按角色限数据范围 |
| 查看工单和时间线 | `GET /api/v1/service/tickets/{id}`、`GET /api/v1/service/tickets/{id}/events` | 工单参与者及客服/管理员 |
| 客户历史 | `GET /api/v1/service/customers/{customerId}/history`、`GET /api/v1/service/customers/search?email=...` 或 `?phone=...` | 客服、管理员 |
| 当前工单的客户上下文 | `GET /api/v1/service/tickets/{id}/customer-context` | 客服、管理员 |
| 管理员工、技能和类别 | `/api/v1/service/admin/employees`、`/employees/{id}/skills`、`/work-status`、`/categories` | 管理员创建配置；读类别可供员工使用 |
| 推荐人员与全部工作人员候选 | `GET /tickets/{id}/recommendations`、`GET /workers` | 客服、管理员 |
| 人员推荐和人工派单 | `POST /tickets/{id}/assign` | 客服、管理员 |
| 派遣历史和转派 | `/tickets/{id}/assignments`、`POST /tickets/{id}/transfer-requests`、`GET /transfer-requests`、`POST /transfer-requests/{id}/approve` 或 `/reject` | 工作人员申请；客服/管理员审批 |
| 处理与交付 | `POST /tickets/{id}/start`、`/resolve`、`/confirm-delivery`、`/cancel` | 工作人员或工单客户 |
| 聊天和评价 | `GET|POST /tickets/{id}/messages`、`POST /tickets/{id}/rating` | 工单参与者；评价仅客户 |
| 客服快捷回复 | `GET /api/v1/service/reply-templates`、`/admin/reply-templates` 的增改停用接口 | 客服读取；管理员管理 |
| 通知 | `GET /api/v1/service/notifications`、`POST /notifications/{id}/read` | 当前用户 |
| 运营统计 / 外部通道日志 | `GET /api/v1/service/admin/metrics`、`GET /api/v1/service/admin/external-deliveries` | 管理员 |

## 管理员首次启动

在 `.env` 配置 `BOOTSTRAP_ADMIN_EMAIL` 和不少于 12 字节的 `BOOTSTRAP_ADMIN_PASSWORD`，再启动后端。系统幂等地创建管理员和 `AD` 工号；不会通过公开注册接口授予管理员权限。上线后请把引导密码替换为个人强密码并妥善保存。创建客服与工作人员需使用管理员身份调用 `POST /api/v1/service/admin/employees`。

升级后，已有用户需要重新登录以取得包含 `role` 声明的新 JWT。员工创建请求示例：

```json
{
  "email": "worker@example.com",
  "password": "replace-with-a-unique-password",
  "displayName": "陈远",
  "phone": "13800000000",
  "type": "WORKER"
}
```

新员工创建后，再通过 `PUT /api/v1/service/admin/employees/{employeeId}/skills` 写入类别和 1–5 级技能，例如 `[ { "categoryId": 1, "level": 4 } ]`。管理员密码和用户密码只通过环境变量或受保护的认证请求传入，不要提交到 Git。

客户提交工单时从 `GET /api/v1/service/categories` 读取类别 ID：

```json
{
  "title": "工作站无法连接内部网络",
  "description": "今日上午开始无法连接办公网络，重启后仍未恢复。",
  "categoryId": 1,
  "difficulty": "MEDIUM",
  "urgency": "HIGH"
}
```

客服可先获取 `GET /api/v1/service/tickets/{id}/recommendations`，然后将选中的 `employeeId` 传给 `POST /api/v1/service/tickets/{id}/assign`。转派批准同样需要目标工作人员 ID 和至少 10 个字的审核说明。客户评价请求示例：`{ "attitude": 5, "speed": 4, "result": 5, "comment": "响应及时，问题已经解决。" }`。

## 演示页面和外部服务边界

运行 `./scripts/run-local.sh` 后打开 `http://localhost:8080/service-demo.html`。登录页提供示例账号快捷入口，但仍会正常请求认证 API。每个角色只能通过后端授权接口读取和修改被允许的数据；刷新页面后从 MySQL 重新加载。客服可查看推荐人员并人工确认派单；WebSocket 推送站内通知，消息本身通过 REST 写入数据库。

本地示例账号：客户 `customer@local.test` / `CustomerLocal2026!`；客服 `support@local.test` / `SupportLocal2026!`；工作人员 `worker@local.test` / `WorkerLocal2026!` 或 `worker2@local.test` / `Worker2Local2026!`；管理员 `admin@local.test` / `AdminLocal2026!`。这些密码只用于本地开发。

电话来电弹屏和浏览器软电话需要云呼叫中心或 SIP 账号与客户端 SDK；本地前端把联系客服入口接到工单聊天。短信需要短信服务商账号、签名和审核通过的模板；邮件需要 SMTP 或邮件 API 凭据。当前两种外部通道只保存 `NOT_CONFIGURED` 投递意图，不会真的发出。附件上传需要对象存储配置，本地版本未实现上传。

## 数据库迁移

Flyway 新增 V3 至 V8，分别创建角色/员工技能、客服工单与流水号、派遣/转派、消息/通知/评价/外部投递记录及快捷回复模板，并统一技能等级的数据库整数类型。原工单表结构不变。生产库已有用户默认归类为 CUSTOMER。

## 部署提示

本次本地运行工作没有上传、启动或修改 ECS 文件。原服务器还未部署客服服务台的 API、数据库迁移和前端资源。

在 1.6 GB ECS 上继续使用现有单机 MySQL + Spring Boot 限额；本次没有加入 Redis、RabbitMQ、对象存储 SDK 或运行时前端构建工具。
