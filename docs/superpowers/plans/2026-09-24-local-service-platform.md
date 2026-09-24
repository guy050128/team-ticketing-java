# Local Service Platform Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Make the four-role service desk run locally against its Java APIs and a dedicated local MySQL schema, with seeded demo accounts, persistent data, and simulated external delivery.

**Architecture:** Add a `local` Spring profile that serves the existing `web/` directory, connects only to `ticketing_local`, and bootstraps demo data idempotently. Replace the browser-only state transitions in `service-demo.js` with a same-origin API client, real login, durable REST mutations, and authenticated STOMP notifications. Keep the production MySQL profile and ECS deployment configuration independent.

**Tech Stack:** Java 17, Spring Boot 3.3, Spring Security JWT, Spring Data JPA, Flyway, MySQL 8, vanilla JavaScript, browser WebSocket/STOMP.

## Global Constraints

- Never connect to or change the ECS during this task.
- Use the separate local database `ticketing_local`; do not alter or drop another MySQL schema.
- Keep existing `/api/v1/**` route shapes and backend authorization as the source of truth.
- Run demo-account seeding only with Spring profile `local`; keep development passwords out of production config.
- Do not send real SMS or email; persist the current `NOT_CONFIGURED` records and label them in the UI.
- Do not add Redis, external frontend CDNs, or cloud dependencies.

---

### Task 1: Isolated local MySQL startup and static-serving profile

**Files:**
- Create: `src/main/resources/application-local.yml`
- Create: `.env.local.example`
- Create: `scripts/local-db.sql`
- Create: `scripts/setup-local-db.sh`
- Create: `scripts/run-local.sh`
- Create: `scripts/stop-local.sh`
- Modify: `.gitignore`
- Modify: `README.md`

**Interfaces:**
- `setup-local-db.sh` initializes the ignored `.local-data/mysql/` directory, starts a project-owned MySQL process on loopback port 3307, and applies `scripts/local-db.sql` through its isolated root socket. It never uses `/usr/local/mysql/data`.
- `run-local.sh` calls the idempotent setup script, exports `.env.local`, and launches `./mvnw spring-boot:run -Dspring-boot.run.profiles=local`.
- `stop-local.sh` stops only the project-owned MySQL process.
- `application-local.yml` uses `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, serves `file:./web/`, and sets the local admin bootstrap account.

- [x] **Step 1: Add local-only configuration and ignore local state**
  Add `.env.local` and `.local-data/` to `.gitignore`; add an `.env.local.example` with `jdbc:mysql://127.0.0.1:3307/ticketing_local`, a local-only user, and a 32-byte local JWT secret. Configure static resources at `file:./web/` in `application-local.yml`; leave `application.yml` and `compose.yaml` unchanged.
- [x] **Step 2: Add safe database setup and run scripts**
  Add SQL that uses `CREATE DATABASE IF NOT EXISTS`, `CREATE USER IF NOT EXISTS`, and `GRANT` only on `ticketing_local.*`. Add a setup script that locates the installed MySQL binaries, initializes `.local-data/mysql/` with `--no-defaults --initialize-insecure`, starts `mysqld` with `--bind-address=127.0.0.1 --port=3307`, waits for its private socket, and creates the app schema/user. It must refuse to operate on any datadir except `.local-data/mysql/`. Add a run script that sources `.env.local` and starts Spring Boot with profile `local`, and a stop script that shuts down using only the private socket.
- [x] **Step 3: Document first-run and repeat-run instructions**
  Document Java 17 and installed MySQL binary requirements, how to copy `.env.local.example`, run `scripts/setup-local-db.sh`, run `scripts/run-local.sh`, open `http://localhost:8080/service-demo.html`, call `http://localhost:8080/actuator/health`, and run `scripts/stop-local.sh`. State that MySQL binds to loopback port 3307 and stores data under `.local-data/mysql/`.
- [x] **Step 4: Verify local profile configuration**
  Run `./mvnw -q -DskipTests package` and inspect the resolved local config without starting any remote service. Expected: package succeeds; the profile points only to `127.0.0.1:3307/ticketing_local`; no ECS IP is present in local scripts/config.

### Task 2: Idempotent local demo accounts and sample data

**Files:**
- Create: `src/main/java/com/acme/ticketing/demo/LocalDemoDataSeeder.java`
- Modify: local setup documentation in `README.md`

**Interfaces:**
- Seed accounts: `customer@local.test`, `support@local.test`, `worker@local.test`, and `admin@local.test`, each with a documented local-only password.
- Seed representative customer service records in the ticket lifecycle, with event histories, one assignment path, messages, and an outstanding transfer request.
- Seed employees with categories, on-duty states, and skill levels so recommendation and manual-dispatch flows have usable data.

- [x] **Step 1: Add a profile-scoped idempotent seeder**
  Implement an `ApplicationRunner` annotated with `@Profile("local")`. Look up each seed email before creation; never overwrite an existing password or update existing ticket content. Create missing roles with BCrypt, create employee profiles and skills, and persist sample records through existing JPA entities/repositories.
- [x] **Step 2: Seed workflow states and audit data**
  Seed tickets in `NEW`, `IN_PROGRESS`, `WAITING_ACCEPTANCE`, and `WAITING_RATING`, plus messages/events/assignments and one pending transfer. Ensure all foreign keys reference the seeded customer, support, worker, and category records. Seed enough skill variety for a recommendation list.
- [x] **Step 3: Verify bootstrap behavior against local MySQL**
  Start the local app against `ticketing_local`; confirm Flyway reaches V8 and the four demo accounts/tickets are present. Stop and restart once; confirm seed counts do not increase and existing demo records remain.

### Task 3: Authenticated browser API client and account entry

**Files:**
- Modify: `web/service-demo.html`
- Modify: `web/service-demo.js`
- Modify: `web/service-demo.css`

**Interfaces:**
- API helpers in `service-demo.js` prefix requests with `/api/v1`, attach the current Bearer token, parse JSON, and show localized errors for non-2xx responses.
- Login calls `/auth/login`; profile and tickets load from `/service/me` and `/service/tickets`. API identifiers and timestamps are mapped for the UI.
- Demo quick-login uses the four seeded account credentials but authenticates through the normal login API. The role displayed in the UI comes from the server response.

- [x] **Step 1: Add login and logged-out states**
  Add a login view with email/password, validation and localized errors. Add quick-login buttons for the four local accounts. Store only the short-lived JWT in local storage; add logout and clear the token on 401/expiry.
- [x] **Step 2: Add the same-origin API client and response mapping**
  Implement authenticated fetch helpers and mappings from `ticketNumber`, `customerName`, employee numbers, ISO timestamps, and backend status enums into the fields consumed by the existing render functions. Keep all request URLs relative so local pages cannot accidentally call ECS.
- [x] **Step 3: Load the real user and role after authentication**
  Call `/service/me` after login, map `CUSTOMER`, `SUPPORT`, `WORKER`, and `ADMIN` to the corresponding page/navigation, and replace the spoofable role selector with a logout/demo-account switch that performs a new API login.
- [x] **Step 4: Verify account entry manually**
  Open the local page, log into each seeded role, refresh, and confirm the stored JWT restores the same account; log out and confirm protected pages are no longer shown.

### Task 4: Connect customer, support, and worker workflows to REST APIs

**Files:**
- Modify: `web/service-demo.js`

**Interfaces:**
- Customer: list/search/create tickets; load ticket events/messages; post messages; confirm delivery; submit ratings; read own tickets only.
- Support: queue/list tickets, accept, load customer context/history, load recommendations and assignments, confirm manual dispatch, approve/reject transfers, manage reply templates.
- Worker: list assigned tickets, load events and assignment paths, start work, submit resolution, request transfer.
- After each mutation, reload affected data from the API; do not claim success until a successful HTTP response returns.

- [x] **Step 1: Connect ticket lists, search, creation, details, and timeline**
  Load paged tickets and categories from REST, convert the form fields to `categoryId`/`difficulty`/`urgency`, and reload list/details/events after submit or filter changes.
- [x] **Step 2: Connect acceptance, recommendation, dispatch, and transfer review**
  Use the recommendation endpoint to populate eligible workers, then send selected `workerProfileId` and any override reason to the assign endpoint. Send approval notes and selected worker IDs to transfer endpoints; reload queue and history afterward.
- [x] **Step 3: Connect worker progress and customer delivery/rating**
  Call start, resolve, confirm-delivery, and rating endpoints with the exact API payloads. Surface validation/conflict responses and refresh the ticket status/timeline.
- [x] **Step 4: Connect customer lookup and employee administration**
  Use customer search/context/history APIs for support. Use employee, skill, and work-status APIs for admin operations; collect email, password, display name, role, phone, category, and skill level required by the API.
- [x] **Step 5: Connect reply-template CRUD and statistics**
  Load templates and create/edit/deactivate them through their API endpoints. Load administrator metrics and external-delivery records rather than displaying hardcoded totals.
- [x] **Step 6: Manually walk the full ticket lifecycle**
  Using the seeded accounts, create a ticket as customer, accept/dispatch as support, start/resolve as worker, confirm/rate as customer, and review a transfer. Refresh between each role; verify data and event history remain consistent.

### Task 5: Durable chat, live notifications, and simulated external channels

**Files:**
- Modify: `web/service-demo.js`
- Modify: `web/service-demo.html`
- Modify: `web/service-demo.css`

**Interfaces:**
- REST persists chat messages and notification read state.
- The native WebSocket helper in `service-demo.js` opens `/ws`, sends STOMP `CONNECT` with Bearer authorization, subscribes only to `/user/queue/notifications`, reconnects, and falls back to notification polling while disconnected.
- External delivery UI displays the backend `NOT_CONFIGURED` records. It never makes SMS/email network calls.

- [x] **Step 1: Make chats durable through REST**
  Load messages for the active ticket, POST new content to `/service/tickets/{id}/messages`, and reload the conversation after success.
- [x] **Step 2: Add native authenticated STOMP notifications**
  Implement the minimal STOMP frames needed over browser `WebSocket`; connect with the JWT, subscribe to the user's notification queue, reconnect after brief disconnects, and close the socket at logout. Provide a visible connection state and retain REST polling as recovery when reconnecting.
- [x] **Step 3: Connect notification list/read and external-delivery status**
  Fetch notifications for the current account, mark items read through the API, display live arrivals, and render SMS/email/telephone integrations with their actual local availability.
- [x] **Step 4: Verify chat and notification persistence**
  Confirm saved chat history loads from MySQL, a ticket status change refreshes the connected customer view through STOMP, and external-delivery records remain `NOT_CONFIGURED`.

### Task 6: Final local run instructions and handoff

**Files:**
- Modify: `README.md`
- Modify: `docs/service-platform.md`
- Modify: `docs/development-stages.md`

- [x] **Step 1: Align documentation with the runnable local app**
  Replace the old “role demo is not published” description with the API-connected local workflow, demo accounts, local MySQL setup, and explicit external-service simulation boundary. Keep cloud deployment steps labeled optional and separate.
- [x] **Step 2: Run the project locally from a clean app start**
  Start the app using the documented script and verify `GET /actuator/health`, static page/CSS/JS responses, all four role logins, a seeded ticket lifecycle, live notification delivery, and no ECS access.
- [x] **Step 3: Hand off the exact commands and demo credentials**
  Report the local URL, setup/start/stop commands, account credentials, local database location/schema, what is persisted, and which external channels remain simulated.
