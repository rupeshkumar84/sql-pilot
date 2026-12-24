# SQL PILOT – Natural Language → SQL Query Generator

Full-stack BTech CSE minor project. A user types or speaks a question in English; a rule-based translator turns it into MySQL SQL; the backend validates the SQL, the user confirms it, and the query runs against a real MySQL database. Results appear in a table with charts and can be exported as PDF, CSV or Excel.

| Layer    | Technology |
|----------|-----------|
| Frontend | React 18 + Vite, Recharts, browser Web Speech API |
| Backend  | Spring Boot 3.5, Spring Web / Data JPA / Security / Validation, Maven |
| SQL guard| JSqlParser (+ a dedicated read-only MySQL account as 2nd defence) |
| NL → SQL | Own rule-based translator in Java (`nlq/SqlGenerator.java`) |
| Database | MySQL 8 – database `nl2sql_db` |
| Reports  | OpenPDF (PDF + chart), Apache POI (Excel), CSV |

## How the flow works
`question → /api/query/generate → phrases in the question are matched by rules → SQL → JSqlParser validation → SQL shown in editor → user clicks "Confirm & Run" → /api/query/execute (read-only MySQL account) → table + summary + chart → history saved → /api/export/{pdf|csv|xlsx}`

Safety: only one `SELECT`, only known tables, no comments / `;` / `INTO OUTFILE` / `SLEEP` / `information_schema`…; execution needs `confirmed=true`; row cap and timeout; MySQL account `nl2sql_readonly` has `SELECT` only.

---

## Run it in the browser (GitHub Codespaces, nothing to install)
1. On the GitHub page of this repository: **Code → Codespaces → Create codespace on main**.
2. Wait for the setup to finish (several minutes the first time). The terminal prints the login **username and password**.
3. Open the **Ports** tab and click port **5173**.

The port is private: only your GitHub account can open it. Stop the Codespace when you are done, because it uses your monthly free hours.

## Run it on a Windows laptop
Install once: JDK 25+ (`winget install EclipseAdoptium.Temurin.25.JDK`), Maven (`winget install Apache.Maven`), Node.js 20+, MySQL Server 8 (remember the root password). Then, from the project folder:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\setup.ps1   # once: database, login password, packages
powershell -ExecutionPolicy Bypass -File .\scripts\start.ps1   # every time
```
Open **http://localhost:5173** and sign in as `admin` with the password you chose.

## Security
* Passwords live in `backend/.env`, which is never committed. `.env.example` holds demo values only.
* The `App@12345` / `ReadOnly@12345` database passwords in `database/` are for local demos. Change them before any shared or online use.
* Generated and hand-edited SQL must pass the validator and runs on a `SELECT`-only MySQL account.
* The backend listens on `127.0.0.1` only. This is a single-login project: do not put real personal data in it.

## Tests
```powershell
cd backend
mvn test
```
72 automated tests (see [docs/TESTING.md](docs/TESTING.md)). They run against an in-memory H2 database in MySQL mode, so they do not need MySQL.
**Not covered by automated tests:** the real MySQL server and the browser UI – verify those with the checklist in [docs/DEMO_GUIDE.md](docs/DEMO_GUIDE.md) before presenting.

## What questions it understands
Students, faculty, subjects, departments, marks and fees; filters on department, city, gender, semester, admission year, subject, designation, fee status, payment mode, pass/fail and number ranges; count, average, total, highest/lowest, top N and grouping ("each department", "city wise").
If any word is not understood, the app says so instead of guessing. It is not a general language model: "or", "not" and questions outside the college database are refused.

## Documentation
* [docs/API.md](docs/API.md) – REST API
* [docs/DEMO_GUIDE.md](docs/DEMO_GUIDE.md) – live demonstration guide, sample queries
* [docs/TESTING.md](docs/TESTING.md) – test cases

## Troubleshooting
| Symptom | Cause / fix |
|---------|-------------|
| Backend exits with `Communications link failure` / `Connection refused` | MySQL is not running. Start the *MySQL80* service, then run again. |
| `Access denied for user 'nl2sql_app'` | `init-db.ps1` not run, or passwords in `backend/.env` differ from the SQL scripts. |
| `Unknown database 'nl2sql_db'` | Run `.\database\init-db.ps1`. |
| Status chip **Read-only DB: DOWN** | `nl2sql_readonly` missing or wrong `DB_READONLY_PASSWORD`; re-run `init-db.ps1`. |
| "I do not understand: …" | Rephrase using the words listed under *What questions it understands*. |
| `Port 8080 already in use` | Set `SERVER_PORT=8081` in `.env` **and** change the proxy target in `frontend/vite.config.js`. |
| Frontend shows "Cannot reach the backend" | Backend not running, or not on port 8080. |
| Login says invalid password | Use the `APP_USERNAME`/`APP_PASSWORD` from `backend/.env` (defaults `admin` / `admin123`). |
| 🎤 button disabled / no voice | Use Chrome or Edge, allow the microphone, internet needed (browser speech service). |
| `mvn` not recognised | Open a new terminal after installing Maven, or check `PATH`. |
| `mysql` not recognised in `init-db.ps1` | Pass `-MysqlExe` with the full path (see step 2). |

## Project layout
```
backend/    Spring Boot app (src/main/java/com/nl2sql/…), tests, .env.example, pom.xml
frontend/   React + Vite app
scripts/    setup.ps1, start.ps1
.devcontainer/  GitHub Codespaces setup
database/   01_create_database.sql, 02_schema.sql, 03_seed_data.sql, init-db.ps1, generate_seed.mjs
docs/       API.md, DEMO_GUIDE.md, TESTING.md
```
