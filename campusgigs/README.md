# Campus Gigs

**A student freelance marketplace with escrow-protected payments.**

Campus Gigs connects students who need work done (clients) with students who can do it (freelancers). A client posts a gig and its reward is locked in escrow, a freelancer is hired and delivers, and the tokens are released only when the client approves the work. If something goes wrong, either side can open a dispute and an administrator decides who gets paid.

---

## The problem it solves

Campus projects usually happen in group chats: briefs get lost, deadlines are vague, and nobody is sure the other side will pay or deliver. Campus Gigs gives that work a clear structure and a guarantee:

- **Clients** know their money is only paid out for approved work.
- **Freelancers** know the reward exists before they start, because it's already locked in escrow.
- **Administrators** have the tools to resolve disputes fairly and keep every token accounted for.

## Features

### Clients
- Browse freelancers by skill, hourly rate and rating; view profiles, portfolios, resumes and reviews
- Post gigs with a reward and a deadline; the reward is locked in escrow on posting
- Review applications, hire a freelancer, or send a hire request to someone directly
- Shared **To do / Doing / Done** task board for each hired gig
- Approve submitted work to release payment, then rate the freelancer
- **Buy tokens:** pay an administrator off-platform, then submit the payment reference for approval
- Open disputes, chat with freelancers and admins, and see their own rating from freelancers

### Freelancers
- Browse open gigs with filters (skill, reward, deadline) and see each client's rating
- Apply to gigs, accept or decline hire requests, and submit work
- Profile with bio, hourly rate, skills, **profile photo**, **portfolio projects** and a **PDF resume** shown on their profile
- Rate clients after a completed gig; payments view with contract details

### Administrators
- **Users:** suspend, reactivate or delete accounts; create password-reset links; approve password-change requests
- **Gigs:** see every gig and remove ones that break the rules (escrow is refunded to the client)
- **Transactions:** every escrow payment with its full token trail; release, refund, freeze or unfreeze, with an audit log
- **Tokens:** every user's balance and escrowed tokens; approve token purchases; add or remove tokens with a reason
- **Disputes:** full context (both parties, contract, work progress) and resolution by **release**, **refund** or **split**, plus a resolved-dispute history
- **Snapshots:** download a point-in-time file of the ledger and open disputes for auditing

### For everyone
- Direct chat (client ↔ freelancer, anyone ↔ admin) with unread badges
- In-app notifications
- Forgot-password by email link, or by admin approval when email isn't configured

## Workflow

```text
 Client posts gig ──► reward locked in escrow (HELD)
        │
 Freelancers apply ──► client hires one ──► work on the task board, chat
        │
 Freelancer submits work
        │
        ├─► Client approves ──► escrow RELEASED to freelancer ──► both leave ratings
        │
        └─► Either side disputes ──► escrow FROZEN ──► admin decides:
                                      release · refund · split
```

Every token movement (lock, release, refund, dispute payout) is written to an append-only ledger.

---

## Technology stack

| Area | Technology | Why |
|---|---|---|
| Language | **Java 17** | Records, text blocks, strong typing for money logic |
| Web server | **Javalin 6** | Lightweight REST framework, simple to reason about |
| JSON | **Jackson 2.18** | Serialises records and `java.time` types |
| ORM | **Hibernate 6.6** | User, gig and application entities with inheritance |
| Database access | **JDBC (PreparedStatement)** | Explicit, atomic transactions for anything that moves money |
| Database | **PostgreSQL 16** (hosted on **Neon**) | Reliable relational store; H2 in PostgreSQL mode for tests |
| Email | **Jakarta Mail** | Optional SMTP for password-reset links |
| Frontend | **HTML, CSS, vanilla JavaScript (ES modules)** | No build step; served directly by the Java server |
| Testing | **JUnit 5, Mockito, H2, JaCoCo** | Unit, DAO and integration tests with coverage reporting |
| Build | **Maven** (wrapper included) + **Maven Shade** | One executable JAR |
| Deployment | **Docker**, **Render** | The included `Dockerfile` builds and runs the JAR |

---

## Architecture

The backend is split into strict layers. Each layer only talks to the one below it, and a test (`ArchitectureProofTest`) fails the build if database code appears outside the DAO and util packages.

```text
Browser (public/*.html, js/controller/*.js)
        │  HTTP + JSON
        ▼
controller/   Routes, request parsing, status codes. AuthGuard checks the session and role.
        ▼
service/      Business rules and validation (who may do what, amounts, state transitions).
        ▼
dao/          Repository interfaces ─► dao/hibernate (entities) · dao/jdbc (atomic money operations)
        ▼
PostgreSQL
```

`model/` holds entities and records shared across layers; `util/` holds infrastructure (Hibernate setup, JDBC connections, password hashing, schema bootstrap).

### Example data flow: a client posts a gig

1. `client.js` sends `POST /api/client/gigs` with title, description, reward and deadline.
2. `AuthGuard` confirms a signed-in **client** session; `GigController` parses the request.
3. `GigService` validates the title, budget and deadline and checks the user is an active client.
4. `EscrowPaymentService` calls `EscrowTransactionDAO.createGigWithEscrow`, which in **one database transaction**:
   deducts the reward from the client's balance (only if it's high enough), inserts the gig and its skills,
   creates a `HELD` escrow record and writes a `LOCK` ledger entry. Any failure rolls everything back.
5. The new gig ID returns as JSON and the dashboard shows the gig with the updated wallet balance.

### Design patterns

| Pattern | Where | Why |
|---|---|---|
| **Strategy** | `ResolutionStrategy` with `ReleaseStrategy`, `RefundStrategy`, `SplitStrategy` | Each dispute outcome computes its own payout |
| **Registry** | `ResolutionStrategyRegistry` | Picks a strategy by code; new outcomes plug in without changing callers |
| **Factory** | `UserFactory` | Creates the right `Client`, `Freelancer` or `Administrator` from a role |
| **Singleton** | `HibernateUtil` | One shared `SessionFactory` for the application |
| **Repository / DAO** | `dao/*Repository` interfaces with Hibernate and JDBC implementations | Business code doesn't depend on how data is stored |
| **Inheritance / polymorphism** | `User` → `Client`, `Freelancer`, `Administrator` | Role-specific behaviour such as `roleCode()` and `dashboardRoute()` |

### SOLID in practice

- **Single responsibility:** each service owns one area (`WalletService`, `MessageService`, `DisputeCenterService`, …).
- **Open/closed:** a new dispute outcome is a new strategy class; existing code is unchanged.
- **Liskov substitution:** any `User` subtype works wherever a `User` is expected.
- **Interface segregation:** many small repository interfaces instead of one large DAO.
- **Dependency inversion:** services depend on repository interfaces; `App.java` wires concrete classes through constructors, which is also what lets tests use fakes and Mockito mocks.

### Financial rules

- Money is `BigDecimal` in Java and `DECIMAL(12,2)` in the database; balances can never go below zero.
- Every balance change runs in an atomic JDBC transaction with guarded `UPDATE`s that check affected row counts.
- `LEDGER_ENTRIES` is insert-only. Admin wallet adjustments and escrow status changes have their own audit tables.

---

## Project structure

```text
campusgigs/
├── src/main/java/com/campusgigs/
│   ├── App.java                 Wiring and startup
│   ├── controller/              REST endpoints and AuthGuard
│   ├── service/                 Business logic (+ service/dispute strategies)
│   ├── dao/                     Repository interfaces
│   │   ├── hibernate/           Hibernate implementations
│   │   └── jdbc/                JDBC implementations (escrow, wallets, chat, …)
│   ├── model/                   Entities and records
│   └── util/                    Hibernate, JDBC, hashing, schema bootstrap
├── src/main/resources/
│   ├── public/                  Website: HTML, CSS, JavaScript
│   ├── db/support-tables.sql    Tables created automatically at startup
│   └── hibernate.cfg.xml
├── src/test/java/               JUnit tests
├── sql/
│   ├── schema-postgres.sql      Full schema for a new database
│   └── migrations/              Incremental changes for existing databases
├── Dockerfile
├── run-campus-gigs.cmd / .ps1   Windows launcher
└── pom.xml
```

---

## Running locally

### Prerequisites
- **Java 17 or newer**
- **PostgreSQL 13 or newer**

### 1. Create the database

```sql
CREATE ROLE campusgigs WITH LOGIN PASSWORD 'choose-a-password';
CREATE DATABASE campusgigs OWNER campusgigs;
```

Then load the schema once:

```bash
psql -h localhost -U campusgigs -d campusgigs -f sql/schema-postgres.sql
```

The remaining support tables (chat, reviews, tokens, photos, resumes, …) are created automatically when the app starts.

### 2. Configure and start

On **Windows**, double-click **`run-campus-gigs.cmd`**. It builds the app, starts it and opens the browser. It reads the database settings below from your environment (or asks for the password).

Manually (any OS):

```bash
export CAMPUS_GIGS_DB_URL=jdbc:postgresql://localhost:5432/campusgigs
export CAMPUS_GIGS_DB_USER=campusgigs
export CAMPUS_GIGS_DB_PASSWORD=choose-a-password
./mvnw -DskipTests package
java -jar target/campus-gigs.jar
```

Open **http://localhost:7070**.

### Accounts

- An **administrator** is created on startup from `CAMPUS_GIGS_ADMIN_EMAIL` / `CAMPUS_GIGS_ADMIN_PASSWORD`. Locally these default to `admin@campusgigs.local` / `Admin@123`. **Always set your own values for a public deployment.**
- Clients and freelancers **sign up** from the home page. New accounts start with 1,000 tokens.

---

## Configuration

| Variable | Required | Purpose |
|---|---|---|
| `CAMPUS_GIGS_DB_URL` | yes | JDBC URL, e.g. `jdbc:postgresql://host/db?sslmode=require` |
| `CAMPUS_GIGS_DB_USER` | yes | Database user |
| `CAMPUS_GIGS_DB_PASSWORD` | yes | Database password |
| `CAMPUS_GIGS_ADMIN_EMAIL` | recommended | Administrator email |
| `CAMPUS_GIGS_ADMIN_PASSWORD` | recommended | Administrator password. Applied on every start, so changing it here changes the admin password |
| `CAMPUS_GIGS_PUBLIC_URL` | for email | The site's public address, used in password-reset emails |
| `CAMPUS_GIGS_SMTP_HOST` / `_PORT` / `_USERNAME` / `_PASSWORD` / `_FROM` / `_SSL` | optional | SMTP for password-reset emails (port 465 uses SSL automatically) |
| `CAMPUS_GIGS_PAYMENT_INSTRUCTIONS` | optional | Text shown to clients buying tokens (e.g. your account details) |
| `PORT` | optional | HTTP port (default `7070`) |

### Forgot password

- **With SMTP and `CAMPUS_GIGS_PUBLIC_URL` set:** users receive a one-time reset link valid for 30 minutes.
- **Without email:** users enter their email, a new password and an optional note so an admin can confirm their identity. An administrator approves the request under **Users** and the password changes only then. The new password is stored hashed, requests expire after 7 days, and the reply is identical for unknown emails.

---

## Deployment (Render + Neon)

1. **Neon:** create a project, turn **connection pooling off** (use the host without `-pooler`), and run `sql/schema-postgres.sql` once in the SQL Editor.
2. **Render:** *New → Web Service* → connect the GitHub repository →
   **Language** Docker · **Root Directory** `campusgigs` · **Instance Type** Free · **Health Check Path** `/`.
3. Add the environment variables from the table above. The database URL looks like
   `jdbc:postgresql://<neon-host>/neondb?sslmode=require`.
4. Deploy. Pushes to `main` redeploy automatically.

Free Render instances sleep after 15 minutes without traffic, so the first request afterwards takes up to a minute. Sessions are kept in memory, so a restart signs everyone out.

---

## Testing

```bash
./mvnw test
```

The tests use an in-memory H2 database in PostgreSQL mode, so no database server is needed. They cover services, JDBC DAOs (escrow, wallets, chat, disputes, password requests), architecture rules and a full gig workflow.

`./mvnw verify` also generates a JaCoCo coverage report (`target/site/jacoco/index.html`) and enforces an 80% line and branch coverage gate on the `service` and `dao.jdbc` packages. The project does not currently meet that gate, so use `./mvnw test` to run the suite.

---

## API overview

All endpoints are under `/api` and use JSON. The signed-in session decides who is acting; request bodies can't choose another user. Paths under `/api/client/`, `/api/freelancer/` and `/api/admin/` are restricted to that role.

| Area | Endpoints |
|---|---|
| Auth | `POST /register`, `/login`, `/logout`, `GET /me`, `/password-reset/*` |
| Gigs | `GET /gigs`, `/gigs/{id}`, `/me/gigs`, `POST /client/gigs`, applications, hiring, hire requests, submit, approve |
| Board & contract | `GET /gigs/{id}/board`, `/gigs/{id}/contract`, card create / move / delete |
| Profiles | `/freelancer/profile`, `/freelancer/skills`, `/freelancer/projects`, `/client/freelancers`, `/clients/{id}/profile` |
| Photos & resumes | `PUT /me/photo`, `GET /users/{id}/photo`, `PUT /freelancer/resume`, `GET /freelancers/{id}/resume` |
| Reviews | `POST /client/gigs/{id}/review`, `POST /freelancer/gigs/{id}/client-review`, `GET /clients/ratings` |
| Chat | `GET /messages/conversations`, `/messages/contacts`, `/messages/unread`, `GET`/`POST /messages/with/{userId}` |
| Tokens | `GET /client/token-purchase`, `POST /client/token-requests` |
| Disputes | `POST /gigs/{id}/dispute`, `GET /disputes/mine`, `POST /disputes/{id}/request-resolution` |
| Notifications | `GET /notifications`, `POST /notifications/read` |
| Admin | `/admin/users`, `/admin/gigs`, `/admin/transactions`, `/admin/wallets`, `/admin/token-requests`, `/admin/disputes`, `/admin/disputes/history`, `/admin/password-requests`, `/admin/ledger`, `/admin/snapshot/*` |

---

## Security notes

- Passwords are hashed with **PBKDF2-HMAC-SHA256**; reset tokens are stored as SHA-256 hashes.
- All SQL uses `PreparedStatement`; a test rejects string-built queries.
- Role checks happen on the server for every request.
- Reset emails are never built from the request's `Host` header on a public site (prevents password-reset poisoning).
- Uploaded photos and resumes are checked by their file signature, not just their name.

---

## Team

| GitHub | Role |
|---|---|
| [@zainabsharif](https://github.com/zainabsharif) | Contributor |
| [@AmmarrSheikhh](https://github.com/AmmarrSheikhh) | Contributor |
| [@ridafatima4627-dev](https://github.com/ridafatima4627-dev) | Contributor |

Feature work happens on branches and is merged into `main`, which Render deploys automatically.
