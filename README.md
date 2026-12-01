<div align="center">

# 🎓 Campus Gigs

### A student freelance marketplace with escrow-protected payments

Clients post small paid jobs, student freelancers apply, and the platform holds the money in escrow until the work is approved.

<br>

![Java](https://img.shields.io/badge/Java-17-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Javalin](https://img.shields.io/badge/Javalin-6.4-4A90D9?style=for-the-badge)
![Hibernate](https://img.shields.io/badge/Hibernate-6.6-59666C?style=for-the-badge&logo=hibernate&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-13+-336791?style=for-the-badge&logo=postgresql&logoColor=white)
![three.js](https://img.shields.io/badge/three.js-Frontend-000000?style=for-the-badge&logo=threedotjs&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-Ready-2496ED?style=for-the-badge&logo=docker&logoColor=white)

<br>

[![Live Demo](https://img.shields.io/badge/🌍_Live_Demo-Open_the_app-46E3B7?style=for-the-badge&logo=render&logoColor=white)](https://campus-gigs-3s6u.onrender.com)

<br>

[Live Demo](#-live-demo) •
[Overview](#-overview) •
[Tech Stack](#-technology-stack) •
[Architecture](#-architecture) •
[Run Locally](#-running-locally) •
[Deploy](#-deployment-render--neon) •
[Testing](#-testing) •
[API](#-api-overview) •
[Team](#-team)

</div>

---

## 🌍 Live demo

The app is deployed on Render:

**👉 <https://campus-gigs-3s6u.onrender.com>**

> [!NOTE]
> The free Render plan puts the service to sleep when idle, so the first load can take up to a minute. Sign up with your own email to try the client or freelancer role.

---

## 👥 Team

<table>
  <tr>
    <th>Roll No.</th>
    <th>Name</th>
    
  </tr>
  <tr>
    <td>24L-3078</td>
    <td><b>Zainab Sharif</b></td>
    
  </tr>

   <tr>
    <td>24L-3067</td>
    <td><b>Ammar Arif</b></td>
    
  </tr>
  
  <tr>
    <td>23L-6021</td>
    <td><b>Rida Fatima</b></td>
    
  </tr>
 
</table>


## 📖 Overview

### The problem

Students often want to earn money from their skills (design, coding, writing, tutoring), and other students need that help. Informal arrangements over chat have no protection: the client may not pay, or the freelancer may not deliver.

**Campus Gigs** fixes this by holding the payment in **escrow**. Both sides are protected, and disputes go to a neutral administrator.

### Features by role

<table>
  <tr>
    <th width="20%">Role</th>
    <th>What they can do</th>
  </tr>
  <tr>
    <td align="center">🧑‍💼<br><b>Client</b></td>
    <td>
      • Post, edit and cancel gigs (budget is escrowed when posted)<br>
      • Review applications and hire one applicant<br>
      • Approve submitted work to release payment<br>
      • Rate freelancers, chat, and raise disputes
    </td>
  </tr>
  <tr>
    <td align="center">🧑‍💻<br><b>Freelancer</b></td>
    <td>
      • Maintain a profile with bio, hourly rate and skills<br>
      • Browse and filter open gigs, apply with a cover note and optional bid<br>
      • Submit work and get paid on approval<br>
      • Rate clients, chat, and raise disputes
    </td>
  </tr>
  <tr>
    <td align="center">🛡️<br><b>Administrator</b></td>
    <td>
      • List and suspend or activate users<br>
      • Remove gigs (with automatic refund)<br>
      • Review all escrow transactions and the ledger<br>
      • Resolve disputes: release, refund or split<br>
      • Approve password-change requests and export snapshots
    </td>
  </tr>
</table>

Also included: profile photos, in-app notifications, reviews and ratings, a portfolio, and a forgot-password flow.

### Gig workflow

```mermaid
flowchart LR
    A[Client posts gig<br/>budget locked in escrow] --> B[Open]
    B -->|Freelancers apply| C[Client hires one applicant]
    C --> D[In progress]
    D -->|Freelancer submits work| E[Submitted]
    E -->|Client approves| F[Completed<br/>escrow released]
    B -->|Client cancels| G[Cancelled<br/>escrow refunded]
    D -->|Dispute| H[Disputed<br/>escrow frozen]
    E -->|Dispute| H
    H -->|Admin resolves| I[Released / Refunded / Split]
```

---

## 🧰 Technology stack

| Technology | Version | Why it was chosen |
|:--|:--:|:--|
| ☕ **Java** | 17 | Strong typing, `BigDecimal` for money, long-term support release |
| 🌐 **Javalin** | 6.4 | Small, simple REST framework without heavy configuration |
| 🗃️ **Hibernate ORM** | 6.6 | Maps non-financial entities and handles reads and row locking |
| 🔌 **PostgreSQL JDBC driver** | 42.7 | Direct control for atomic escrow and ledger transactions |
| 🐘 **PostgreSQL** | 13+ | Reliable relational database with exact `DECIMAL` money types |
| 🧪 **H2 (PostgreSQL mode)** | - | Fast in-memory database for unit tests |
| ✅ **JUnit 5 + Mockito** | 5 | Standard testing and mocking tools |
| 📊 **JaCoCo** | - | Coverage reporting |
| 📦 **Maven wrapper + Shade** | - | Reproducible build and a single executable JAR |
| 🎨 **HTML, CSS, JavaScript, three.js** | - | Frontend served as static files by the backend |

---

## 🏗️ Architecture

### Layers

```text
Frontend (HTML / CSS / JS / three.js)
        │  HTTP + JSON
Controller layer   (Javalin REST controllers, session auth)
        │
Service layer      (business rules, validation, workflows)
        │
DAO layer          (interfaces)
   ├── dao/hibernate   non-financial entities
   └── dao/jdbc        escrow, balances, ledger (atomic JDBC)
        │
PostgreSQL
```

<details>
<summary><b>📁 Project structure</b></summary>

```text
src/main/java/com/campusgigs/
  App.java            entry point
  DataSeeder.java     demo data
  controller/         REST endpoints
  service/            business logic
  dao/                DAO interfaces
  dao/hibernate/      Hibernate implementations
  dao/jdbc/           JDBC implementations (money)
  model/              entities and DTOs
  util/               helpers
src/main/resources/public/   frontend (index.html, css/, js/, vendor/)
sql/                         schema, seed data, migrations
```

</details>

### Data flow: a client posts a gig

1. 🖱️ The browser sends `POST /api/client/gigs` with title, description, budget, deadline and skill IDs.
2. 🎛️ The **controller** reads the signed-in user from the session (the client identity is never taken from the request body) and passes the data to the service.
3. ⚙️ The **gig service** validates the input and checks that the user is an active `CLIENT`.
4. 💰 Inside one **JDBC transaction**, the service creates the gig, locks the budget in escrow, updates balances and writes a ledger entry.
5. ↩️ If any step fails, the transaction is rolled back and nothing changes.
6. ✅ The controller returns the created gig as JSON and the frontend updates the page.

### Design patterns

| Pattern | Where it is used |
|:--|:--|
| **Layered / MVC** | Controllers, services and DAOs kept separate |
| **DAO** | `dao/` interfaces with Hibernate and JDBC implementations |
| **Strategy** | Dispute resolution: release, refund and split strategies |
| **DTO** | Responses such as the admin user list, which never exposes password hashes |
| **Snapshot** | Binary activity snapshot export and restore validation |

### SOLID principles

| | Principle | How it applies |
|:--:|:--|:--|
| **S** | Single responsibility | Controllers handle HTTP, services handle rules, DAOs handle persistence |
| **O** | Open/closed | New dispute outcomes are added as new strategies |
| **L** | Liskov substitution | Hibernate and JDBC DAOs, and H2 or PostgreSQL, swap behind the same interfaces |
| **I** | Interface segregation | Small, focused DAO and service interfaces |
| **D** | Dependency inversion | Services depend on DAO interfaces, not concrete database code |

### 💰 Money-handling rules

- Java uses `BigDecimal`; database money columns use `DECIMAL(12,2)`.
- Escrow lock, refund, release, dispute freeze and ledger writes run in **atomic JDBC transactions**.
- Hiring and work submission use Hibernate transactions with row locks.
- SQL runs only through `PreparedStatement`.
- Guarded updates check affected row counts, and every failure rolls back.
- `LEDGER_ENTRIES` is **insert-only**: there are no update or delete methods.
- Gig budgets cannot be changed after creation, because that would need a coordinated escrow adjustment.

---

## 🚀 Running locally

**Prerequisites:** Java 17 • PostgreSQL 13+ (or a hosted database) • Maven is optional (the wrapper is included)

### 1️⃣ Create the database

```sql
CREATE ROLE campusgigs WITH LOGIN PASSWORD 'ChangeMe!123';
CREATE DATABASE campusgigs OWNER campusgigs;
```

```bash
psql -h localhost -U campusgigs -d campusgigs -f sql/schema-postgres.sql
```

> [!NOTE]
> For a database created before newer features, run the files in `sql/migrations/` instead. On PostgreSQL the app also creates its support tables (password reset tokens, portfolio, reviews, notifications, hire requests, task board) at startup if they are missing.

### 2️⃣ Set the database variables

<details open>
<summary><b>Windows (cmd)</b></summary>

```bat
set CAMPUS_GIGS_DB_URL=jdbc:postgresql://localhost:5432/campusgigs
set CAMPUS_GIGS_DB_USER=campusgigs
set CAMPUS_GIGS_DB_PASSWORD=ChangeMe!123
```

</details>

<details>
<summary><b>PowerShell</b></summary>

```powershell
$env:CAMPUS_GIGS_DB_URL="jdbc:postgresql://localhost:5432/campusgigs"
$env:CAMPUS_GIGS_DB_USER="campusgigs"
$env:CAMPUS_GIGS_DB_PASSWORD="ChangeMe!123"
```

</details>

<details>
<summary><b>macOS / Linux</b></summary>

```bash
export CAMPUS_GIGS_DB_URL=jdbc:postgresql://localhost:5432/campusgigs
export CAMPUS_GIGS_DB_USER=campusgigs
export CAMPUS_GIGS_DB_PASSWORD='ChangeMe!123'
```

</details>

### 3️⃣ Build and start

```bash
./mvnw clean package -DskipTests     # Windows: mvnw.cmd clean package -DskipTests
java -jar target/campus-gigs.jar
```

Then open **<http://localhost:7070>**.

> [!TIP]
> On Windows, double-click `run-campus-gigs.cmd` (or use **Terminal → Run Task → Run Campus Gigs** in VS Code). It builds, starts the app and opens your browser. If port 7070 is busy, stop the old process with <kbd>Ctrl</kbd>+<kbd>C</kbd> and run it again.

### 🔑 Demo account and signing up

The seeder creates an administrator account only if it does not already exist:

| Role | Email | Password |
|:--|:--|:--|
| 🛡️ Administrator | `admin@campusgigs.local` | `Admin@123` |

> [!IMPORTANT]
> The `client@campusgigs.local` and `freelancer@campusgigs.local` addresses are blocked by the code and **cannot be used**. To try the client and freelancer roles, **sign up with your own email** and choose the role during registration.

> [!WARNING]
> Change the demo administrator password before any public deployment.

---

## ⚙️ Configuration

| Variable | Required | Description |
|:--|:--:|:--|
| `CAMPUS_GIGS_DB_URL` | ✅ | JDBC URL, e.g. `jdbc:postgresql://localhost:5432/campusgigs`. Hosted databases usually need `?sslmode=require` |
| `CAMPUS_GIGS_DB_USER` | ✅ | Database user |
| `CAMPUS_GIGS_DB_PASSWORD` | ✅ | Database password (never commit it to Git) |
| `PORT` | – | HTTP port, default `7070` |
| `CAMPUS_GIGS_PUBLIC_URL` | 📧 | Public address users open, used to build reset links |
| `CAMPUS_GIGS_SMTP_HOST` | 📧 | SMTP server, e.g. `smtp.gmail.com` |
| `CAMPUS_GIGS_SMTP_PORT` | 📧 | e.g. `587` (`465` switches to SSL automatically) |
| `CAMPUS_GIGS_SMTP_USERNAME` | 📧 | SMTP login |
| `CAMPUS_GIGS_SMTP_PASSWORD` | 📧 | SMTP password or app password |
| `CAMPUS_GIGS_SMTP_FROM` | – | Sender address, defaults to the SMTP username |

✅ = required  •  📧 = required only for emailed password resets  •  – = optional

### Forgot-password modes

<table>
  <tr>
    <td width="50%" valign="top">
      <b>📧 Email mode</b><br><br>
      Set <code>CAMPUS_GIGS_PUBLIC_URL</code> and all the SMTP settings, and the app emails a reset link.<br><br>
      Links expire after <b>30 minutes</b> and work <b>once</b>.
    </td>
    <td width="50%" valign="top">
      <b>🛡️ Admin-approval mode</b><br><br>
      Without email settings, the user enters their email, a new password (stored hashed only) and an optional note. Admins approve or reject it under <b>Users → Password change requests</b>.<br><br>
      Requests expire after 7 days, a newer request replaces an older one, and admins cannot approve a change to their own password.
    </td>
  </tr>
</table>

In both modes, admins can create a one-time link from **Users → Reset password**. Reset links are never built from the request's Host header (that would allow password-reset poisoning).

---

## ☁️ Deployment (Render + Neon)

Render runs the app from the `campusgigs/` folder using the included `Dockerfile`, and Neon provides the PostgreSQL database.

<details>
<summary><b>1. Database on Neon</b></summary>

1. Create a free project at [neon.tech](https://neon.tech).
2. Copy the connection details (host, database, user, password).
3. Load the schema, for example with `psql` pointed at the Neon host and `sql/schema-postgres.sql`.
4. Build the JDBC URL: `jdbc:postgresql://<host>/<database>?sslmode=require`

</details>

<details>
<summary><b>2. Web service on Render</b></summary>

1. Create a new **Web Service** from the GitHub repository.
2. Set the **Root Directory** to `campusgigs` and the runtime to **Docker**.
3. Add `CAMPUS_GIGS_DB_URL`, `CAMPUS_GIGS_DB_USER` and `CAMPUS_GIGS_DB_PASSWORD` (plus the email settings if you want email resets). Render supplies `PORT` automatically.
4. Deploy. Render builds the image and starts the app.

> [!NOTE]
> Free Render services sleep when idle, so the first request after a pause can be slow.

</details>

<details>
<summary><b>🐳 Docker locally</b></summary>

```bash
docker build -t campus-gigs .
docker run -p 7070:7070 \
  -e CAMPUS_GIGS_DB_URL=jdbc:postgresql://host.docker.internal:5432/campusgigs \
  -e CAMPUS_GIGS_DB_USER=campusgigs \
  -e CAMPUS_GIGS_DB_PASSWORD=... \
  campus-gigs
```

</details>

---

## 🧪 Testing

```bash
./mvnw test          # Windows: mvnw.cmd test
```

The normal test suite uses H2 in PostgreSQL compatibility mode and reports through JUnit. A JaCoCo report is generated at `target/site/jacoco/index.html`.

> [!CAUTION]
> **Coverage:** `mvnw verify` enforces an 80% line and branch coverage rule on the `service` and `dao.jdbc` packages. **That threshold is not met yet**, so `mvnw verify` currently fails the coverage check. Use `mvnw test` until coverage is raised.

**CI (GitHub Actions)** runs the tests on push and pull request, supports manual runs, and includes a manual PostgreSQL integration job using the `postgres:16` container.

> [!WARNING]
> `sql/seed-5000-gigs.sql` is a performance fixture. Run it only against a disposable database: its gigs are open browse fixtures with no escrow records.

---

## 🔌 API overview

All endpoints are under `/api`. The signed-in session decides who is acting; request bodies cannot choose a client or freelancer identity.

| Area | Examples |
|:--|:--|
| 🔐 **Authentication** | `POST /api/register`, `POST /api/login`, `POST /api/logout` |
| 👤 **Profiles and skills** | `GET/PUT /api/freelancer/profile`, `PUT /api/freelancer/skills` |
| 📋 **Gigs** | `GET /api/gigs` (filters: `skillId`, `minBudget`, `maxBudget`, `deadlineBefore`, `page`, `pageSize` up to 100), `POST /api/client/gigs`, `PUT/DELETE /api/client/gigs/{id}` |
| 📨 **Applications and work** | `POST /api/freelancer/gigs/{id}/applications`, `POST /api/client/gigs/{id}/applications/{appId}/hire`, `POST /api/freelancer/gigs/{id}/submit`, `POST /api/client/gigs/{id}/approve` |
| 📒 **Ledger** | `GET /api/ledger/me`, `GET /api/admin/ledger` |
| ⚖️ **Disputes** | `POST /api/gigs/{id}/dispute`, `GET /api/admin/disputes`, `POST /api/admin/disputes/{id}/resolve` |
| 💳 **Transactions (admin)** | `GET /api/admin/transactions`, `POST /api/admin/transactions/{id}/status` |
| 🛡️ **User administration** | `GET /api/admin/users`, `PATCH /api/admin/users/{id}/status`, `DELETE /api/admin/users/{id}` |
| 💬 **Chat** | `GET /api/messages/conversations`, `GET/POST /api/messages/with/{userId}` |
| 🖼️ **Photos and ratings** | `PUT/DELETE /api/me/photo`, `POST /api/freelancer/gigs/{id}/client-review` |
| 💾 **Snapshots** | `POST /api/admin/snapshot/export`, `POST /api/admin/snapshot/restore` (validates only, does not change live data) |

> [!NOTE]
> Deleting a user with no history removes the account. If the user has gigs or payments, the account is anonymised ("Deleted user", status `DELETED`) so other parties' ledgers stay intact. Deletion is refused while the user has active gigs.

---

## 🔒 Security notes

- 🔑 Passwords are hashed with **PBKDF2**; hashes are never returned by the API.
- 🧾 Session-based authentication with role checks (`CLIENT`, `FREELANCER`, `ADMINISTRATOR`) and `ACTIVE` / `SUSPENDED` account status.
- 💉 All SQL uses `PreparedStatement` to prevent SQL injection.
- 🔗 Password reset links are never built from the Host header, expire after 30 minutes and are single-use.
- 🙈 Never put real database or SMTP passwords in source files or Git; use environment variables.
- 🛡️ Change the demo administrator password before exposing the app publicly.

---



<div align="center">

<sub>Course project • FAST-NUCES Lahore Campus</sub>

</div>
