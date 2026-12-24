# REST API documentation

Base URL: `http://localhost:8080/api`
Authentication: **HTTP Basic** (username/password from `APP_USERNAME` / `APP_PASSWORD` in `backend/.env`, default `admin` / `admin123`). Only `GET /api/health` is public.

All errors have the same JSON shape:

```json
{ "error": "SQL_REJECTED", "message": "…", "details": ["…"] }
```

| HTTP | `error` code        | Meaning |
|------|---------------------|---------|
| 400  | `VALIDATION_ERROR`  | Missing/too long field (details list the fields) |
| 400  | `BAD_REQUEST`       | Not confirmed, unknown mode/format, … |
| 400  | `QUERY_FAILED`      | MySQL rejected the (validated) query, e.g. unknown column |
| 401  | `UNAUTHORIZED`      | Missing or wrong credentials |
| 404  | `NOT_FOUND`         | History entry does not exist |
| 422  | `SQL_REJECTED`      | SQL failed the security validator (`details` = reasons) |
| 422  | `GENERATION_FAILED` | The question was not understood |
| 503  | `SERVICE_ERROR`     | e.g. schema could not be read (database down) |

---

## GET /api/health  (public)
Real checks: opens a connection and runs `SELECT 1` on both MySQL accounts.

```json
{
  "status": "UP",
  "backend":          { "status": "UP",        "detail": "Spring Boot backend is running" },
  "database":         { "status": "UP",        "detail": "Connected to MySQL 8.0.x (application account, database 'nl2sql_db')" },
  "readOnlyDatabase": { "status": "UP",        "detail": "…" },
  "timestamp": "2026-12-24T18:00:00Z"
}
```
`status` is `DEGRADED` if a database check fails.

## GET /api/auth/me
Returns `{ "username": "admin" }` – used by the login screen to verify credentials.

## GET /api/schema
Live schema read from MySQL metadata: tables, columns, primary/foreign keys and up to 6 sample rows per table.

## POST /api/query/generate
```json
{ "question": "Show all CSE students who scored more than 80 marks." }
```

Response:
```json
{ "historyId": 12, "question": "…", "sql": "SELECT …", "mode": "AUTO",
  "valid": true, "errors": [] }
```
If `valid` is `false` the SQL is returned for inspection but cannot be executed; `errors` explains why. Nothing is executed by this call. A history row is written.

## POST /api/query/execute
```json
{ "historyId": 12, "question": "…", "sql": "SELECT …", "confirmed": true }
```
* `confirmed` **must be `true`** (explicit user confirmation) – otherwise `400`.
* `sql` may be the user-edited SQL; it is validated again.
* Runs on the **read-only** MySQL account, max `QUERY_MAX_ROWS` rows, `QUERY_TIMEOUT_SECONDS` timeout.

Response:
```json
{ "historyId": 12, "question": "…", "sql": "SELECT …",
  "result": {
    "columns": ["roll_no","name","marks_obtained"],
    "columnTypes": ["text","text","number"],
    "rows": [["24CSE001","Aarav Sharma",91.00]],
    "rowCount": 1, "truncated": false, "executionMs": 4,
    "summary": "Returned 1 row(s) in 4 ms. marks_obtained: min 91, max 91, average 91, total 91.",
    "chart": null } }
```
`chart` is `{type:"bar", labelColumn, valueColumn, labels[], values[]}` when the result has 2–30 rows, a label column and a numeric measure column; otherwise `null`.

## GET /api/history
Latest 50 entries, newest first: `id, question, generatedSql, executedSql, mode, status, rowCount, executionMs, errorMessage, createdAt, executedAt`.
`status`: `GENERATED`, `EXECUTED`, `FAILED`, `REJECTED`.

## DELETE /api/history/{id}   ·   DELETE /api/history
Delete one entry / clear all. `204 No Content`.

## POST /api/export/{format}
`format` = `csv` | `xlsx` | `pdf`
```json
{ "question": "…", "sql": "SELECT …" }
```
The SQL is validated and **re-executed** so the file always contains actual current database data. Response is the file with `Content-Disposition: attachment; filename="sql-pilot-report-YYYYMMDD-HHMMSS.<ext>"`.
PDF contents: question, generated SQL, execution details (rows, time), report date, summary, chart (when applicable) and the result table (first 300 rows).
