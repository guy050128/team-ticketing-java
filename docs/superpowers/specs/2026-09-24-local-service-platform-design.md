# Local Full-Stack Service Desk Design

## Goal

Run the customer service ticketing platform on the user's computer without connecting to the ECS. Keep the Spring Boot API, use local MySQL data, and make the browser UI perform real authenticated API operations with seeded demo records.

## Chosen approach

Use the existing Java 17, Spring Boot 3, JPA, Flyway, and MySQL backend. A local-only Spring profile serves the existing `web/` directory from the same origin as the APIs. MySQL stores a separate local schema named `ticketing_local`; the normal `ticketing` schema and cloud deployment configuration are not touched. Local seed accounts and sample tickets are created only while the `local` profile is active.

The current Mac has the MySQL client and server installed, but the MySQL server is stopped and Docker is unavailable. Its shared data directory contains another project's database. The ticketing project therefore starts a separate `mysqld` instance with `--no-defaults`, binds it to `127.0.0.1:3307`, and stores its data only under the ignored project directory `.local-data/mysql/`. It will not start or modify the shared MySQL instance, silently install software, or connect to a remote database.

## User experience

- The customer service page opens at `http://localhost:8080/service-demo.html`.
- Users log in through the existing authentication API. The page offers local demo account shortcuts for CUSTOMER, SUPPORT, WORKER, and ADMIN; switching roles logs into the selected account rather than spoofing the role in the browser.
- Demo accounts and representative tickets are stored in local MySQL. Ticket submission, search, chat messages, acceptance, dispatch, work progress, transfers, delivery confirmation, ratings, staff skills/status, reply templates, and notification reads use the existing API and persist across page reloads.
- The browser uses the existing STOMP/WebSocket endpoint for immediate in-system notifications and REST for durable messages and mutations.
- SMS and email are recorded as `NOT_CONFIGURED`; they are not sent. The phone action remains an explicitly labeled sample `tel:` link. File upload and real telephony are outside the local integration boundary.

## Data safety and compatibility

- Local startup reads `.env.local`, which is ignored by Git. Demo passwords and local JWT settings are for localhost use only.
- The DB setup script initializes only `.local-data/mysql/`, binds only to loopback, and creates or grants access only to the dedicated `ticketing_local` schema and local application user; it never drops existing databases.
- Seed initialization is idempotent. It does not overwrite passwords or reset user-created tickets on restart.
- `application.yml`, the ECS Compose file, Nginx configuration, and online deployment are not changed by local-only runtime settings.
- Existing API paths and role checks remain authoritative; the frontend must not manufacture roles or successful operations in JavaScript.

## Acceptance criteria

1. A documented local setup creates the dedicated MySQL schema and a single launcher starts Spring Boot with the `local` profile.
2. `GET /actuator/health` returns `UP`, and `service-demo.html`, CSS, and JavaScript load from localhost.
3. Four seeded roles can authenticate; the API rejects access outside each role's permissions.
4. A customer can submit a ticket; support can accept and manually dispatch it using the recommendation list; a worker can start and resolve it; the customer can confirm delivery and rate it.
5. Chat messages, event history, transfer requests/reviews, staff data, templates, and notifications survive refresh and application restart.
6. No local UI request targets the ECS IP or any cloud service. External SMS/email remains explicitly simulated.
