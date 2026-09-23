# API 演示步骤

以下请求以本机 `http://127.0.0.1:18080` 为例。除注册、登录外，请求头均添加 `Authorization: Bearer <accessToken>`。示例邮箱和密码只供本地演示。

1. 注册负责人：`POST /api/v1/auth/register`，请求体 `{"email":"owner@example.com","password":"replace-me-12345","displayName":"负责人"}`。响应返回 `teamId` 和 `accessToken`。
2. 注册成员：同一路径，用另一邮箱注册。负责人向 `POST /api/v1/teams/{teamId}/members` 提交 `{"email":"member@example.com","role":"MEMBER"}`，再用 `GET /api/v1/teams/{teamId}/members` 获取其 `userId`。
3. 创建项目：`POST /api/v1/teams/{teamId}/projects`，请求体 `{"name":"订单系统","description":"后端开发任务"}`。
4. 创建工单：`POST /api/v1/projects/{projectId}/tickets`，请求体 `{"title":"实现订单查询","description":"支持分页","priority":"HIGH","dueAt":"2026-10-01T00:00:00Z"}`。`dueAt` 可省略。
5. 编辑工单：`PUT /api/v1/projects/{projectId}/tickets/{ticketId}`，提交完整字段 `{"title":"实现订单查询与筛选","description":"支持分页和状态筛选","priority":"URGENT","dueAt":"2026-10-02T00:00:00Z"}`。
6. 指派成员：`PATCH /api/v1/projects/{projectId}/tickets/{ticketId}/assignee`，请求体 `{"assigneeId":2}`，实际 ID 以成员列表为准。传 `null` 可取消指派。被指派成员的 `GET /api/v1/notifications` 收件箱会有 `ASSIGNED` 通知。
7. 状态流转：`PATCH /api/v1/projects/{projectId}/tickets/{ticketId}/status`，请求体 `{"status":"IN_PROGRESS"}`。成员会收到 `STATUS_CHANGED` 通知。用 `PATCH /api/v1/notifications/{id}/read` 标记已读。
8. 查询：`GET /api/v1/projects/{projectId}/tickets?page=0&size=20&status=IN_PROGRESS`、`GET /api/v1/projects/{projectId}/tickets/{ticketId}`、`GET /api/v1/projects/{projectId}/tickets/{ticketId}/events`、`GET /api/v1/projects/{projectId}/stats`。
9. 项目完整操作：`GET /api/v1/teams/{teamId}/projects/{projectId}` 查询详情；`PUT` 同一路径并提交 `{"name":"新名称","description":"新描述"}` 编辑；`DELETE` 同一路径删除项目及其全部工单、通知和操作记录。
10. 删除工单：`DELETE /api/v1/projects/{projectId}/tickets/{ticketId}`，成功返回 204，相关通知和操作记录一起删除。

状态规则：`OPEN` 可到 `IN_PROGRESS`、`CANCELLED`；`IN_PROGRESS` 可到 `OPEN`、`BLOCKED`、`DONE`、`CANCELLED`；`BLOCKED` 可到 `IN_PROGRESS`、`CANCELLED`。`DONE` 和 `CANCELLED` 是终态。重复提交当前状态不会新增审计或通知。逾期统计只计有截止时间、当前时间已超过截止时间且尚未处于终态的工单。

权限规则：只有团队 OWNER/ADMIN 可管理成员以及创建、编辑、删除项目；团队成员可查看项目、工单、统计并操作工单。通知只允许接收人读取和标记已读。非法状态迁移返回 409，非法分页参数返回 400，无权查看的团队资源返回 404。
