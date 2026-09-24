# 客服工单系统 Implementation Plan

> **For agentic workers:** Execute this plan in the current authorized task, step by step.

**Goal:** Extend the Java project with role-isolated customer-service ticket flows and a front-end demo for integrations that need external credentials.

**Architecture:** Keep the current single Spring Boot application and JPA/MySQL stack. Add a separate service-ticket domain and keep existing team tickets working. Use MySQL-backed messages/events/outbox and the in-process Spring STOMP broker to fit the ECS memory budget.

**Tech Stack:** Java 17, current Spring Boot 3.3.x, Spring Security, Spring Data JPA, Flyway, MySQL 8.4, Spring WebSocket/STOMP, static HTML/CSS/JavaScript.

## Global Constraints

- Preserve existing team/project ticket routes and database data.
- Customer self-registration always creates CUSTOMER; no public role selection.
- Staff accounts are provisioned only by ADMIN; bootstrap admin credentials come from environment configuration.
- Every service ticket and assignment mutation records an actor and timestamp.
- Do not require Redis, RabbitMQ, an SMTP account, SMS credentials, a call-center account, or OSS for local startup.
- Do not add or run automated tests unless explicitly requested; compile/package and syntax checks are the delivery checks.

---

### Task 1: Role identity and employee provisioning

**Files:** `User`, `AuthController`, `UserRepository`, `SecurityConfig`, Flyway V3, service auth/account controllers and services.

- Add CUSTOMER/SUPPORT/WORKER/ADMIN roles with existing users migrated to CUSTOMER.
- Add employee number profile and skill relationships.
- Include role in newly issued JWTs; register remains customer-only.
- Add admin bootstrap from environment and ADMIN-only staff/category operations.

### Task 2: Service ticket and history domain

**Files:** new service ticket/category/difficulty/status entities, repositories, services, controllers, Flyway migrations.

- Add configurable service categories and customer ticket intake.
- Generate `GDyyyyMMddNNNNNN` via an atomic per-day sequence row and unique key.
- Add customer-scoped listing/search, agent history lookup, state transitions, and append-only event timeline.

### Task 3: Skill dispatch and transfer workflow

**Files:** employee skills, assignment and transfer entities, repositories/services/controllers, admin/staff console APIs.

- Filter eligible workers by category skill, level, and work status.
- Rank remaining workers by skill fit, difficulty fit, weighted workload, and historical handling time.
- Require an authenticated support/admin actor to confirm assignment; preserve manual override reason.
- Let workers request transfer; support approves/rejects and assigns again with complete handoff history.

### Task 4: Messaging, notifications, ratings, and demo workspace

**Files:** WebSocket config/handlers, persisted message/notification/outbox/rating entities, Nginx WebSocket route, `web/service-demo.html`, `web/service-demo.js`, `web/service-demo.css`.

- Store ticket chat messages and in-app notifications, then push online updates via STOMP user destinations.
- Use a DB outbox for email/SMS dispatch with retry state and provider interfaces; keep unconfigured providers in demo mode.
- Require customer rating after delivery before closure.
- Provide role-switchable UI examples for each workbench, call action, SMS/email delivery states, chat, recommendation results, history panel, timeline, and rating.

### Task 5: Documentation and build checks

**Files:** README/API examples/development stages.

- Document setup, role provisioning, API contracts, simulated integrations, and deployment requirements.
- Run Maven package, JavaScript syntax check, and `git diff --check`; do not run the automated test suite.
