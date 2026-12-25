# SkillTrack Backend (Group 18) – Foundation, Login & Dashboard

Danyo's part of the SkillTrack backend: **project foundation**, **login and profiles**, and **dashboard and analytics**.

Not in this repository:

| What | Where |
|---|---|
| Courses, lessons, notifications (Vera) | `SkillTrack-Backend-Vera` |
| Goals, projects, study sessions (Priscilla) | Priscilla's module. The dashboard only reads their tables, through the database team's views |
| Database migrations | `SkillTrack-Database-` |

## Tech stack

Java 25 · Spring Boot 4.2 · Spring Data JPA · Spring Security · Spring Validation · Spring WebMVC · PostgreSQL 16 · Flyway · Swagger/OpenAPI · Maven (wrapper included: `./mvnw`)

## Local setup

### 1. Get the database migrations

Clone the database repository **next to** this project and use the branch that holds the migrations:

```bash
git clone https://github.com/SkillTrack-Group18/SkillTrack-Database-.git
cd SkillTrack-Database-
git switch Develop
```

### 2. Start PostgreSQL 16 (Docker)

```bash
docker run --name skilltrack-db -e POSTGRES_PASSWORD='<your-local-password>' \
  -p 127.0.0.1:5432:5432 -v skilltrack-pgdata:/var/lib/postgresql/data -d postgres:16
docker exec skilltrack-db psql -U postgres -c "CREATE DATABASE skilltrack_dev;"
```

If port 5432 is already used on your machine (for example by a locally installed PostgreSQL),
use `-p 127.0.0.1:5433:5432` and put `5433` in the URL below.

Leave `skilltrack_dev` **empty**: Flyway creates the tables when the app starts.

### 3. Create `src/main/resources/application-dev.yml`

This file holds your local password and is ignored by Git. **Never commit it.**
Start from `application-dev.yml.example` in the database repository:

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/skilltrack_dev
    username: postgres
    password: <your-local-password>
  jpa:
    hibernate:
      ddl-auto: validate        # Flyway owns the schema. Hibernate only checks it.
    open-in-view: false
  flyway:
    enabled: true
    # Read the migrations from your clone of SkillTrack-Database- (absolute path):
    locations: filesystem:/absolute/path/to/SkillTrack-Database-/src/main/resources/db/migration
```

### 4. Run the app once (applies the migrations)

```bash
SPRING_PROFILES_ACTIVE=dev ./mvnw spring-boot:run
```

The log should show `Successfully applied 12 migrations`, then `Started SkilltrackBackendApplication`.

### 5. Load the demo data (optional, recommended)

From the database repository folder:

```bash
git show origin/feature/db-seed-tests-docs:src/main/resources/db/dev/seed_dev_data.sql \
  | docker exec -i skilltrack-db psql -U postgres -d skilltrack_dev -v ON_ERROR_STOP=1
```

This creates `demo@skilltrack.dev` (3 courses, 11 lessons) and `second@skilltrack.dev`.

## Running the tests

The database container must be running.

```bash
./mvnw test
```

The tests run against the local `skilltrack_dev` database (dev profile) so that the team's triggers and
constraints are really exercised. Every test is rolled back: no test data is left behind.

## Login and profiles

| Method | Path | Token? | Result |
|---|---|---|---|
| POST | `/api/auth/register` | no | `{ "fullName", "email", "password", "timezone"? }` → `201`; `409` if the email is taken |
| POST | `/api/auth/login` | no | `{ "email", "password" }` → `accessToken` (valid 1 hour) and the user; `401` if wrong |
| POST | `/api/auth/logout` | yes | This token stops working at once → `204` |
| GET | `/api/users/me` | yes | My profile |
| PUT | `/api/users/me` | yes | Update `fullName`, `bio`, `avatarUrl`, `timezone`, `dailyStudyGoalMinutes` |
| PUT | `/api/users/me/password` | yes | `{ "currentPassword", "newPassword" }` → `204` |

Send the token with every other request: `Authorization: Bearer <accessToken>`. Without a valid token the answer is `401`.
Logged-out tokens are remembered in memory, so restarting the app forgets them (they still expire within an hour). Changing the password does not cancel tokens already handed out; they expire within an hour.

**Profiles**

| `SPRING_PROFILES_ACTIVE` | Login | Use it for |
|---|---|---|
| `dev` | none, every request is the demo user | working on a module without logging in |
| `local` | real login | trying the app as real users; uses the database settings from your `application-dev.yml` |
| `prod` | real login | a server; all settings come from environment variables, see `application-prod.yml` |

Never use `dev` on a server: it has no login.

## Dashboard

Read-only, always for the logged-in user. Days and weeks follow the user's own time zone.

| Method | Path | Result |
|---|---|---|
| GET | `/api/dashboard/summary` | Counts of goals, courses and projects, study time (`totalHours`), learning streak, unread notifications |
| GET | `/api/dashboard/study-time/daily?days=30` | `[{ "date", "studySeconds", "sessions" }]`, one per day (1-365) |
| GET | `/api/dashboard/study-time/weekly?weeks=8` | The same per week; `date` is the Monday (1-52) |
| GET | `/api/dashboard/progress?days=30` | Lessons, goals and projects completed per day, with running totals (1-365) |

The charts have a point for every day or week, with `0` where nothing happened.
The numbers come from the database team's views (`v_dashboard_summary`, `v_study_time_daily`, `v_study_time_weekly`).

## Shared by all modules

- **API documentation:** `http://localhost:8080/swagger-ui.html` (off in `prod`). Log in, then paste the token under "Authorize".
- **React frontend (CORS):** `http://localhost:3000` and `http://localhost:5173` are allowed. Change it with `skilltrack.cors.allowed-origins`.
- **Errors:** always `ProblemDetail` JSON. Throw `ResourceNotFoundException` (404) or `BadRequestException` (400).
- **Own data only:** load by id and user id, or call `OwnershipChecker.requireMine(ownerId, "Goal 7")`.
- **New entities** can extend `BaseEntity` (`id`, `createdAt`, `updatedAt`).

## Project structure

```
src/main/java/SkillTrack/
├── common/     shared: errors, CORS, API documentation, BaseEntity, OwnershipChecker, CurrentUserProvider
├── auth/       register, login, logout, tokens, security rules
├── user/       profile and password
├── dashboard/  summary and chart data
└── dev/        dev profile only: no login, every request is the demo user
```

## Shared with Vera's repository

Vera wrote these first and they are copied here **unchanged**, because this code needs them to run:
the application class, `CurrentUserProvider`, `GlobalExceptionHandler`, `BadRequestException`, `ResourceNotFoundException`,
`DevCurrentUserProvider`, `DevSecurityConfig` and their tests. The package names are the same too, so when the modules
are combined, keep one copy of each. Do not change them here only.

## Branches

`main` ← `Develop` ← `feature/...` branches, merged through pull requests into `Develop`.
`application-dev.yml` and passwords are never committed.
