# Campus Gigs

Campus Gigs is a student freelance marketplace with a Java 17/Javalin REST backend, Hibernate, JDBC financial transactions, PostgreSQL, and an HTML/CSS/JavaScript web frontend.

## Current implementation status

### Implemented

- User registration and login with PBKDF2 password hashing
- `CLIENT`, `FREELANCER`, and `ADMINISTRATOR` role handling
- `ACTIVE` and `SUSPENDED` account statuses
- Freelancer profile and skill management
- Administrator user listing and status management
- Javalin REST controllers and session-based authentication
- PostgreSQL schema for users, profiles, skills, gigs, applications, escrow, ledger, and disputes
- Gig and application persistence, filtering, pagination, hiring, submission, and approval workflows
- BigDecimal token and escrow values
- Atomic JDBC escrow lock, refund, release, and dispute freeze operations
- Append-only ledger read APIs
- Release, refund, and split dispute resolution strategies
- Binary activity snapshot export and restore
- H2 PostgreSQL-mode test database support
- Maven wrapper, executable JAR, JaCoCo coverage reporting, CI workflow, and GitHub release workflow

### Remaining work

- Complete gig JavaScript and three.js frontend
- Full real-PostgreSQL end-to-end demonstration
- GitHub branch protection and final pull-request workflow
- GitHub Release attachment and presentation diagrams

## Technology

- Java 17
- Javalin 6
- Hibernate ORM 6
- PostgreSQL JDBC Driver
- PostgreSQL 13+
- H2 for local unit testing
- JUnit 5 and Mockito
- JaCoCo
- Maven Shade
- HTML, CSS, and JavaScript

## Project structure

```text
src/main/java/com/campusgigs/
  App.java
  DataSeeder.java
  controller/
  service/
  dao/
  dao/hibernate/
  dao/jdbc/
  model/
  util/
src/main/resources/public/
  index.html
  css/
  js/
  vendor/
sql/
  schema-postgres.sql
  seed-5000-gigs.sql
  migrations/
.github/workflows/ci.yml
```

## PostgreSQL setup

1. Install PostgreSQL 13 or newer (or use a hosted PostgreSQL database).
2. Create a login role and the database:

```sql
CREATE ROLE campusgigs WITH LOGIN PASSWORD 'ChangeMe!123';
CREATE DATABASE campusgigs OWNER campusgigs;
```

3. Load the schema while connected to that database:

```bash
psql -h localhost -U campusgigs -d campusgigs -f sql/schema-postgres.sql
```

For an existing database created before these features, run the files in `sql/migrations/` instead.
On PostgreSQL the app also creates the support tables (password reset tokens, portfolio, reviews,
notifications, hire requests, task board) automatically at startup if they are missing.

Do not expose real database passwords in source files or commit them to Git.

## Environment configuration

Set these variables before running against PostgreSQL:

```bat
set CAMPUS_GIGS_DB_URL=jdbc:postgresql://localhost:5432/campusgigs
set CAMPUS_GIGS_DB_USER=campusgigs
set CAMPUS_GIGS_DB_PASSWORD=ChangeMe!123
```

PowerShell:

```powershell
$env:CAMPUS_GIGS_DB_URL="jdbc:postgresql://localhost:5432/campusgigs"
$env:CAMPUS_GIGS_DB_USER="campusgigs"
$env:CAMPUS_GIGS_DB_PASSWORD="ChangeMe!123"
```

Hosted databases usually need SSL, e.g. `jdbc:postgresql://<host>:5432/<db>?sslmode=require`.

### Forgot password

To email reset links, set all of:

```text
CAMPUS_GIGS_PUBLIC_URL=https://your-site.example     (the address users open; required for emails)
CAMPUS_GIGS_SMTP_HOST=smtp.gmail.com
CAMPUS_GIGS_SMTP_PORT=587                             (465 switches to SSL automatically)
CAMPUS_GIGS_SMTP_USERNAME=you@example.com
CAMPUS_GIGS_SMTP_PASSWORD=<app password>
CAMPUS_GIGS_SMTP_FROM=you@example.com                 (optional, defaults to the username)
```

Without these, "Forgot password" switches to **admin approval**: the user enters their email, a new
password (stored hashed only) and an optional note so the admin can confirm it's them. Administrators see
the request under **Users → Password change requests** and approve or reject it; the password changes only
on approval. Requests expire after 7 days, a newer request replaces an older one, the reply is identical for
unknown emails, and an admin cannot approve a change to their own password. Admins can still create a
one-time link from **Users → Reset password** instead. Reset links are never built from
the request's Host header on a public site (that would allow password-reset poisoning). Links expire after
30 minutes and work once.

The HTTP port comes from `PORT` (default `7070`).

## Docker

The [Dockerfile](Dockerfile) builds `target/campus-gigs.jar` and runs it:

```bash
docker build -t campus-gigs .
docker run -p 7070:7070   -e CAMPUS_GIGS_DB_URL=jdbc:postgresql://host.docker.internal:5432/campusgigs   -e CAMPUS_GIGS_DB_USER=campusgigs -e CAMPUS_GIGS_DB_PASSWORD=... campus-gigs
```

## Build and test

Use the Maven wrapper:

```bat
mvnw.cmd clean verify
```

Or with Maven installed:

```bat
mvn clean verify
```

The verification build:

- Runs JUnit tests
- Generates the JaCoCo report
- Builds the executable JAR
- Enforces the scoped 80% line and branch coverage rule

The JaCoCo rule applies to the `service` and `dao.jdbc` packages. The HTML report is generated at:

```text
target/site/jacoco/index.html
```

To enable the repository pre-commit check in this clone, run `git config core.hooksPath campusgigs/.githooks` from the repository root.

## Run the application

On Windows, double-click `run-campus-gigs.cmd` in File Explorer to build and start the latest app. It uses the database environment variables above, or prompts for the PostgreSQL password without displaying it. Once the app responds successfully, the launcher opens the default browser. The same launcher is available in VS Code through **Terminal > Run Task > Run Campus Gigs**.

If port `7070` is already in use, stop the existing app with **Ctrl+C** in its terminal and run the launcher again.

To run manually:

```bat
mvnw.cmd clean verify
java -jar target/campus-gigs.jar
```

Open:

```text
http://localhost:7070
```

The demo seeder creates accounts only when matching accounts do not already exist.

## Demo accounts

| Role | Email | Password |
|---|---|---|
| Administrator | `admin@campusgigs.local` | `Admin@123` |
| Client | `client@campusgigs.local` | `Client@123` |
| Freelancer | `freelancer@campusgigs.local` | `Freelancer@123` |

## REST endpoints

### Authentication

- `POST /api/register`
- `POST /api/login`
- `POST /api/logout`

### Profiles and skills

- `GET /api/freelancer/profile`
- `GET /api/freelancer/skills`
- `PUT /api/freelancer/profile`
- `PUT /api/freelancer/skills`
- `DELETE /api/freelancer/skills/{id}`

`PUT /api/freelancer/skills` accepts `{"skills":["Java","SQL"]}`; the PUT profile body accepts `bio`, `hourlyRate`, and `skills`.

### Gigs and applications

- `GET /api/gigs` — open gigs; optional `skillId`, `minBudget`, `maxBudget`, and ISO local `deadlineBefore` filters, plus `page` and `pageSize` (maximum 100)
- `GET /api/gigs/{gigId}` — gig details
- `GET /api/me/gigs` — gigs created, applied to, or assigned to the signed-in user
- `POST /api/client/gigs` — create a gig and escrow its budget; accepts `title`, `description`, `budget`, `deadline`, and `skillIds`
- `PUT /api/client/gigs/{gigId}` — edit an open gig's title, description, deadline, and skills
- `DELETE /api/client/gigs/{gigId}` — cancel an open gig and refund its escrow
- `POST /api/freelancer/gigs/{gigId}/applications` — apply with `coverNote` and optional informational `proposedBid`
- `GET /api/client/gigs/{gigId}/applications` — review applications
- `POST /api/client/gigs/{gigId}/applications/{applicationId}/hire` — hire one applicant and reject the others
- `POST /api/freelancer/gigs/{gigId}/submit` — submit work with `notes`
- `POST /api/client/gigs/{gigId}/approve` — approve submitted work and release escrow

The authenticated session determines the acting user; request bodies cannot choose a client or freelancer identity. Application uniqueness and gig/application state changes are transactionally enforced. Budget changes are intentionally not supported after creation because they require a coordinated escrow adjustment.

### User administration

- `GET /api/admin/users`
- `GET /api/admin/users/{id}/activity`
- `PATCH /api/admin/users/{id}/status`
- `DELETE /api/admin/users/{id}` — accounts with no history are deleted; accounts with gigs or payments are anonymised ("Deleted user", status `DELETED`) so the other party's ledger stays intact. Refused while the user has active gigs.
- `GET /api/admin/gigs?scope=ACTIVE|ALL|<status>&q=` — platform-wide gig list
- `POST /api/admin/gigs/{id}/remove` — body `{"reason":"..."}`; cancels an open / in-progress / submitted gig, refunds held escrow to the client and notifies both parties (disputed gigs go through Disputes)

The admin user list uses a response DTO and does not expose password hashes. Activity history returns `gigs` and `transactions` arrays for the selected user.

### Transactions (escrow payments)

- `GET /api/admin/transactions?status=ALL|HELD|FROZEN|RELEASED|REFUNDED|SPLIT&q=`
- `GET /api/admin/transactions/{id}` — parties, every ledger movement for the gig, and the admin change log
- `POST /api/admin/transactions/{id}/status` — body `{"status":"...","reason":"..."}`. HELD → RELEASED / REFUNDED / FROZEN (freezing opens an admin dispute); FROZEN → HELD (dismisses the dispute). Settled payments cannot change. Each change moves balances, writes the ledger, and is recorded in `ESCROW_STATUS_CHANGES`.
- `POST /api/admin/users/{id}/reset-link` — one-time password reset link for a user

### Profile photos

- `PUT /api/me/photo` — body `{"image":"data:image/jpeg;base64,..."}` (JPG/PNG/WebP, max 400 KB; the browser crops and shrinks it first)
- `DELETE /api/me/photo`, `GET /api/users/photos` (who has one), `GET /api/users/{id}/photo`

### Chat

- `GET /api/messages/conversations`, `GET /api/messages/contacts`, `GET /api/messages/unread`
- `GET /api/messages/with/{userId}` — thread (marks it read), `POST /api/messages/with/{userId}` — body `{"body":"..."}`

Clients and freelancers can message each other; anyone can message an administrator.

### Client ratings

- `POST /api/freelancer/gigs/{gigId}/client-review` — the hired freelancer rates the client (1–5) once the gig is completed
- `GET /api/freelancer/client-reviews`, `GET /api/clients/ratings`, `GET /api/clients/{clientId}/profile`

### Ledger

- `GET /api/ledger/me`
- `GET /api/admin/ledger`

### Disputes

- `POST /api/gigs/{id}/dispute`
- `GET /api/admin/disputes` — open queue with both parties, contract and work progress
- `GET /api/admin/disputes/history` — resolved disputes with outcome and amounts
- `GET /api/admin/disputes/{id}`
- `POST /api/admin/disputes/{id}/resolve` — a dispute raised by the client can be refunded or split; one raised by the freelancer can be released or split

### Snapshots

- `POST /api/admin/snapshot/export`
- `POST /api/admin/snapshot/restore` — reads and validates a snapshot file and returns its contents; it does not change live data

## Financial rules

- Java uses `BigDecimal`; database monetary columns use `DECIMAL(12,2)`.
- Hibernate manages non-financial entities and reads.
- Escrow and balance mutations, finance-coupled state changes, and ledger writes use atomic JDBC transactions.
- Hiring and work-submission state changes use Hibernate transactions with row locks.
- SQL is executed only through `PreparedStatement`.
- Guarded updates verify affected row counts.
- Rollback is used on every transaction failure.
- `LEDGER_ENTRIES` is insert-only and has no update or delete service methods.

## GitHub Actions

The CI workflow includes:

- Push and pull-request test runs
- Workflow dispatch support
- JUnit test report output
- A manual PostgreSQL integration job using the `postgres:16` container

The normal test suite uses H2 in PostgreSQL compatibility mode.

The PostgreSQL performance fixture is in `sql/seed-5000-gigs.sql`. Run it only against a disposable database: the seeded gigs are open browse fixtures and intentionally have no escrow records.

## Real PostgreSQL verification

Before presentation, verify:

1. PostgreSQL accepts connections on port `5432`.
2. `sql/schema-postgres.sql` loads successfully.
3. All expected tables exist.
4. The application starts with PostgreSQL as its active database.
5. Registration, login, profile, ledger, dispute, snapshot, and financial flows complete successfully.
6. Forced transaction failures leave balances unchanged.

## Git and release

The intended workflow is:

```text
feature/* -> dev -> main
```

Pull requests should include passing CI checks. Branch protection should require the test workflow before merging.

Release checklist:

1. Merge tested work into `dev`.
2. Run `mvnw.cmd clean verify`.
3. Merge `dev` into `main`.
4. Create and push the `v1.0` tag.
5. Attach `target/campus-gigs.jar` to the GitHub Release.
6. Keep the SQL setup, schema, demo credentials, and verification evidence in the release notes.
