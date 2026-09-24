# Java 工单与客户服务管理系统

采用 Java 17、Spring Boot 3、Spring Security JWT、MySQL 和静态前端的工单项目。代码包含原团队协作工单和独立的四角色客服工单服务台。本地客服服务台使用 Java API 和本机 MySQL 持久化数据。

原团队协作工单入口：[https://47.93.85.86/ticketing/](https://47.93.85.86/ticketing/)。本次客服服务台的本地版本没有部署到 ECS，请按下方说明在本机运行。

## 当前开发阶段

1. **工程底座与数据模型**：Spring Boot 工程、Flyway 数据迁移、用户/团队/项目/工单/审计表、健康检查端点。
2. **认证与团队权限**：注册和登录、BCrypt 密码、短期 JWT、个人团队自动创建、团队成员校验和管理角色校验。
3. **项目与工单流程**：创建/列出项目；工单分页、详情、编辑、截止时间、指派、状态迁移和事件审计。使用 JPA `@Version` 支持乐观锁。
4. **协作与统计**：成员列表、指派和状态变更站内通知、项目状态/优先级/逾期统计。
5. **前端工作台与公网入口**：响应式页面支持注册登录、项目和工单管理、通知及统计；Nginx 在 HTTPS 下提供页面和 API 代理。
6. **容器化与交付**：本机 Maven 构建、精简 Java 运行镜像、MySQL/App Compose 编排、环境变量配置和部署文档。

客服管理系统的功能范围、接口和集成边界见 [实现说明](docs/service-platform.md)。通过本地 Java 服务打开 `http://localhost:8080/service-demo.html`，使用四种真实角色账号体验工单全流程。

## 本地启动

客服服务台本地运行需要 Java 17 和 MySQL 8。仓库脚本会在项目自己的 `.local-data/mysql/` 目录初始化 MySQL，监听 `127.0.0.1:3307`，只使用独立的 `ticketing_local` 数据库；不会连接 ECS 或复用其他 MySQL 数据目录。首次启动会创建 `.env.local` 并填充本地示例数据。

```sh
./scripts/run-local.sh
```

浏览器打开 `http://localhost:8080/service-demo.html`；健康检查为 `http://localhost:8080/actuator/health`。运行终端按 Ctrl+C 可停止 Java；再运行 `./scripts/stop-local.sh` 停止项目专用 MySQL。数据库文件仍保存在 `.local-data/mysql/`，重复启动时保留数据。

本机示例账号（也可在登录页点快捷登录）：

| 角色 | 邮箱 | 密码 |
| --- | --- | --- |
| 客户 | `customer@local.test` | `CustomerLocal2026!` |
| 客服 | `support@local.test` | `SupportLocal2026!` |
| 工作人员 | `worker@local.test` | `WorkerLocal2026!` |
| 第二位工作人员 | `worker2@local.test` | `Worker2Local2026!` |
| 管理员 | `admin@local.test` | `AdminLocal2026!` |

这些密码仅供本机演示。若 MySQL 8 未安装在常见位置，可通过 `MYSQLD_BIN` 环境变量指定 `mysqld` 路径。Maven Wrapper 首次运行可能需要联网下载 Maven 及项目依赖。

## API 概览

- `POST /api/v1/auth/register`：`{ "email", "password", "displayName" }`；密码至少 10 位。
- `POST /api/v1/auth/login`：`{ "email", "password" }`。
- `GET /api/v1/teams`：列出当前用户所在团队。
- `GET /api/v1/teams/{teamId}/members`：列出同团队成员。
- `POST /api/v1/teams/{teamId}/members`：OWNER/ADMIN 将已注册用户加入团队，可设为 ADMIN 或 MEMBER。
- `DELETE /api/v1/teams/{teamId}/members/{userId}`：OWNER/ADMIN 移除普通成员或管理员。
- `POST /api/v1/teams/{teamId}/projects`：团队 OWNER/ADMIN 创建项目。
- `GET /api/v1/teams/{teamId}/projects`：列出团队项目。
- `GET|PUT|DELETE /api/v1/teams/{teamId}/projects/{projectId}`：查看、编辑或删除项目；编辑和删除仅限 OWNER/ADMIN，删除会清理项目内工单、通知和操作记录。
- `GET|POST /api/v1/projects/{projectId}/tickets`：分页查询或创建工单。
- `GET|PUT|DELETE /api/v1/projects/{projectId}/tickets/{ticketId}`：查看、编辑或删除工单；删除会清理对应通知和操作记录。
- `PATCH /api/v1/projects/{projectId}/tickets/{ticketId}/status`：状态流转。
- `PATCH /api/v1/projects/{projectId}/tickets/{ticketId}/assignee`：指派/取消指派。
- `GET /api/v1/projects/{projectId}/tickets/{ticketId}/events`：审计历史。
- `GET /api/v1/projects/{projectId}/stats`：项目统计。
- `GET /api/v1/notifications`、`PATCH /api/v1/notifications/{id}/read`：通知收件箱及已读。

除注册登录和健康检查外，API 需携带 `Authorization: Bearer <accessToken>`。

注册后先创建项目，再创建工单。团队成员只能通过管理员接口加入，且目标邮箱必须已注册。状态流转规则见 [接口示例](docs/api-examples.md)。项目和工单都支持新增、查询、编辑、删除；界面会在删除前显示确认框。工单详情编辑使用 `PUT` 提交完整字段；截止时间使用 UTC ISO 8601 格式。并发更新检测到版本冲突时返回 HTTP 409。

## 阿里云部署

下方为原团队协作工单应用的现有 ECS 部署信息。本次加入的客服服务台仅在本地运行，未上传或更改服务器。

原 ECS 后端位于 `/opt/team-ticketing`，前端静态文件位于 `/var/www/ticketing`。镜像构建只复制本机预编译 JAR，不在小规格 ECS 上下载 Maven 依赖。API 继续只绑定 `127.0.0.1:18080`，公网请求经 Nginx 的 `/ticketing/api/` 转发。Compose 将应用和 MySQL 各限制为 384MB，并限制 Java 堆、Tomcat 线程和数据库缓冲池。

公网入口沿用原有 Nginx 的 80 端口配置，仅增加 `/ticketing/` 的 HTTPS 跳转及证书校验路径；443 端口有独立配置，避免改动现有照片墙等站点。相关配置位于 [`deploy/`](deploy/)。因当前没有域名，使用 Let’s Encrypt 短期 IP 地址证书，`certbot-ticketing.timer` 每天检查两次，续期后重载 Nginx。首次证书签发和续期演练均已通过。数据库不映射公网端口；部署前的备份保存在服务器 `/opt/team-ticketing/backup-before-v2-20260923.sql`。该方案是单机部署，不提供高可用能力。

## 当前限制及下一阶段

- 当前注册自动建立个人团队；管理员可通过团队成员 API 将已注册用户加入/移出团队，尚无邮件邀请流程。
- 工单状态过滤在数据库分页查询中执行，审计接口提供操作者和字段变更详情。
- 通知持久化在 MySQL 中，不增加 Redis 或消息队列，以适应小规格 ECS。
- 当前测试覆盖状态规则、工单字段更新、通知接收人和统计聚合；尚未配置 CI/CD、OpenAPI 文档或邮件邀请。
- 公网入口已提供 HTTPS；没有自有域名，当前以服务器 IP 访问。未来绑定域名时可换成长周期域名证书并调整 Nginx `server_name`。
- 新客服业务后端和独立角色演示页已在本工作区实现，但尚未发布到 ECS。生产短信、邮件、电话线路和附件存储需要外部服务账号；当前页面明确显示未配置，不会模拟真实投递。
