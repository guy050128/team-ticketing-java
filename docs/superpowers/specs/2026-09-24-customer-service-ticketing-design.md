# 客服工单管理系统设计

## 目标

在现有 Java 工单项目上扩展客户、客服、工作人员和管理员四类工作流，保留当前 `/api/v1/teams/**` 项目协作接口。新增独立的客服工单域，支持账号角色、日流水编号、客户历史、类别与技能、推荐派单、人工派单、转派申请、消息通知和评价。网页提供角色工作台；短信供应商与呼叫中心无凭证/线路时以可操作的演示面板展示。

## 架构

- Java 17、Spring Boot 3.3.x（沿用仓库版本）、Spring Security/JWT、Spring Data JPA、Flyway、MySQL 8.4。
- Vue 等新框架不在本次引入，沿用静态网页构建方式以保持 ECS 资源需求低；新增客服系统演示页，不覆盖当前团队协作页。
- 客服域按模块组织：认证与员工资料、工单、调度、沟通、通知、评价。写操作保存业务数据和不可覆盖的事件记录。
- 实时功能使用 Spring WebSocket/STOMP 与应用内 simple broker；在线提示可实时推送，消息和未读通知以 MySQL 为准。邮件/短信先经持久化 outbox 异步发送接口，未配置供应商时在演示页标记为模拟投递。
- 工单日编号由按日期行锁定递增的数据库流水表产生，并由唯一索引兜底；不会通过读取 MAX 编号递增。
- 管理员可创建客服/工作人员；客户自行注册。第一位管理员由环境配置安全初始化，禁止公开注册管理员。

## 角色与业务规则

- CUSTOMER 仅能读取、沟通和评价本人工单。
- SUPPORT 可受理、查看客户历史、沟通、查看派单候选并确认分派、审核转派申请。
- WORKER 仅能查看分配给自己的工单、提交处理记录和转派申请。
- ADMIN 可管理员工、类别、技能与模板并查看全局工作量。
- 工单状态：NEW、ACCEPTED、WAITING_ASSIGNMENT、ASSIGNED、IN_PROGRESS、WAITING_CUSTOMER、WAITING_ACCEPTANCE、WAITING_RATING、CLOSED、CANCELLED。转派申请使用独立状态，不伪装成工单状态。
- 推荐派单先进行资格过滤，再按技能匹配、等级匹配、加权未结工作量和历史效率排序；最终由客服确认。人工越过推荐仍需记录原因。
- 通过客户账号关联历史；已验证联系方式仅用于辅助查找，不以姓名或描述相似度自动合并身份。
- 评价拆分为态度、速度、解决效果，工单交付后进入 WAITING_RATING。
- 聊天消息及站内通知持久化；可用系统按配置投递邮件/短信，不可用的第三方服务由 outbox 记录失败并重试。

## 首次交付边界

本次交付按一体化最小可用垂直链路实现：角色鉴权与管理员引导配置、类别/员工技能、编号/建单/查询/时间线、推荐和人工派单/转派、持久化聊天与通知/评价接口、四角色静态演示工作台。短信签名/模板审核、真实 SMTP 凭证、云呼叫中心、OSS 账号需要用户的第三方配置，因此仅提供适配接口和前端模拟状态。

## 数据实体

users（角色/联系方式）、employee_profiles（工号/类型/在岗）、service_categories、employee_skills、ticket_daily_sequences、service_tickets、service_ticket_events、ticket_assignments、ticket_transfer_requests、service_messages、service_notifications、notification_outbox、service_ratings。

## 安全边界

每个 REST 与 STOMP 操作都检查角色和对象归属；用户输入按普通文本展示，不允许前端指定可访问者；员工账号只由管理员创建；流水与状态变化在数据库事务内完成；供应商凭证只从环境变量读取。
