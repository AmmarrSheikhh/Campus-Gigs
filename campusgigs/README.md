# Campus Gigs

Java 17, Javalin, Hibernate 6, HTML/CSS/JS and Microsoft SQL Server campus gig platform.

## SQL Server setup

1. Install SQL Server Express or Developer Edition and SQL Server Management Studio.
2. Enable TCP/IP in SQL Server Configuration Manager and keep port `1433`.
3. Enable mixed-mode authentication.
4. Create login `campusgigs` and database `CampusGigs`; grant `db_owner`.
5. Run `sql/schema-mssql.sql`.

Configure:

- `CAMPUS_GIGS_DB_URL`
- `CAMPUS_GIGS_DB_USER`
- `CAMPUS_GIGS_DB_PASSWORD`

For local SQL Server the default URL is
`jdbc:sqlserver://localhost:1433;databaseName=CampusGigs;encrypt=true;trustServerCertificate=true`.

## Run

```bat
mvn clean package
java -jar target/campus-gigs.jar
```

Open `http://localhost:7070`.

## Demo accounts

- Administrator: `admin@campusgigs.local` / `Admin@123`
- Client: `client@campusgigs.local` / `Client@123`
- Freelancer: `freelancer@campusgigs.local` / `Freelancer@123`

Demo accounts are seeded automatically by `App.java` when an account is absent.

## APIs

- `POST /api/register`
- `POST /api/login`
- `POST /api/logout`
- `GET/PUT/DELETE /api/freelancer/skills`
- `PUT /api/freelancer/profile`
- `GET /api/admin/users`
- `PATCH /api/admin/users/{id}/status`
