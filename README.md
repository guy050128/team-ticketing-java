# Team Ticketing

一个面向小团队的 Java 工单协作项目，采用 Java 17、Spring Boot 3、MySQL 和 JWT，配有静态前端工作台，可用 Docker Compose 部署后端。

**在线入口：** [https://47.93.85.86/ticketing/](https://47.93.85.86/ticketing/)（HTTPS，IP 地址证书自动续期）。打开后可创建账号，系统会自动建立个人团队。登录后可创建项目、工单并查看统计；团队协作需要将其他已注册用户添加到团队。

## 当前开发阶段

1. **工程底座与数据模型**：Spring Boot 工程、Flyway 数据迁移、用户/团队/项目/工单/审计表、健康检查端点。
2. **认证与团队权限**：注册和登录、BCrypt 密码、短期 JWT、个人团队自动创建、团队成员校验和管理角色校验。
3. **项目与工单流程**：创建/列出项目；工单分页、详情、编辑、截止时间、指派、状态迁移和事件审计。使用 JPA `@Version` 支持乐观锁。
4. **协作与统计**：成员列表、指派和状态变更站内通知、项目状态/优先级/逾期统计。
5. **前端工作台与公网入口**：响应式页面支持注册登录、项目和工单管理、通知及统计；Nginx 在 HTTPS 下提供页面和 API 代理。
6. **容器化与交付**：本机 Maven 构建、精简 Java 运行镜像、MySQL/App Compose 编排、环境变量配置和部署文档。

## 本地启动

需要 Docker Compose。先复制 `.env.example` 为 `.env` 并替换所有密码，在本目录先本机构建，再启动容器：

```sh
./mvnw -B package
docker compose up --build -d
```

服务地址：`http://localhost:18080`；健康检查：`GET /actuator/health`。首次启动 Flyway 会自动创建表。

也可以在本机安装 MySQL 8 后通过 `./mvnw spring-boot:run` 启动；首次运行 Wrapper 需要联网下载 Maven。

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

当前 ECS 的后端位于 `/opt/team-ticketing`，前端静态文件位于 `/var/www/ticketing`。镜像构建只复制本机预编译 JAR，不在小规格 ECS 上下载 Maven 依赖。API 继续只绑定 `127.0.0.1:18080`，公网请求经 Nginx 的 `/ticketing/api/` 转发。Compose 将应用和 MySQL 各限制为 384MB，并限制 Java 堆、Tomcat 线程和数据库缓冲池。

公网入口沿用原有 Nginx 的 80 端口配置，仅增加 `/ticketing/` 的 HTTPS 跳转及证书校验路径；443 端口有独立配置，避免改动现有照片墙等站点。相关配置位于 [`deploy/`](deploy/)。因当前没有域名，使用 Let’s Encrypt 短期 IP 地址证书，`certbot-ticketing.timer` 每天检查两次，续期后重载 Nginx。首次证书签发和续期演练均已通过。数据库不映射公网端口；部署前的备份保存在服务器 `/opt/team-ticketing/backup-before-v2-20260923.sql`。该方案是单机部署，不提供高可用能力。

## 当前限制及下一阶段

- 当前注册自动建立个人团队；管理员可通过团队成员 API 将已注册用户加入/移出团队，尚无邮件邀请流程。
- 工单状态过滤在数据库分页查询中执行，审计接口提供操作者和字段变更详情。
- 通知持久化在 MySQL 中，不增加 Redis 或消息队列，以适应小规格 ECS。
- 当前测试覆盖状态规则、工单字段更新、通知接收人和统计聚合；尚未配置 CI/CD、OpenAPI 文档或邮件邀请。
- 公网入口已提供 HTTPS；没有自有域名，当前以服务器 IP 访问。未来绑定域名时可换成长周期域名证书并调整 Nginx `server_name`。
