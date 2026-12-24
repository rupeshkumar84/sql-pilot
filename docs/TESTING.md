# Test cases

Run: `cd backend && mvn test` → **72 tests, 0 failures** (last run: Java 26 runtime, Spring Boot 3.5.16, H2 in MySQL mode).

Test setup: `application-test.yml` (in-memory H2, `MODE=MySQL`), `schema.sql`/`data.sql` (5 students, 2 departments).

## SqlValidatorTest (25) – SQL validation
* accepts simple SELECT, joins, aggregates, sub-queries, trailing `;`, back-ticked/own-schema table names
* accepts dangerous words inside string literals
* rejects DROP / DELETE / UPDATE / INSERT / TRUNCATE / ALTER / CREATE / GRANT / SHOW / SET
* rejects multiple statements, comments (`--`, `/* */`, `#`)
* rejects `SLEEP`, `BENCHMARK`, `LOAD_FILE`, `INTO OUTFILE`, `FOR UPDATE`, `@@version`
* rejects unknown tables (incl. inside sub-queries), `information_schema`, `mysql.*`, other schemas, `query_history`
* rejects empty, unparsable and over-long SQL

## SqlGeneratorTest (28) – question to SQL
* 21 sample questions produce the expected joins, filters, grouping and limits
* 7 questions it cannot handle are refused (negation, "or", unknown words, filter that does not apply)

## ApiIntegrationTest (19) – full Spring context
| Area | Tests |
|------|-------|
| Database connectivity | `/api/health` reports real DB status; schema read from metadata (tables, FKs, sample rows, history table hidden) |
| SQL execution | real rows; row cap + `truncated`; summary & chart computed from real numbers; DB errors wrapped |
| Security / API | 401 without/with wrong credentials; request validation 400 (blank, malformed JSON, too long) |
| Generation | valid SQL returned; unknown question → 422; hand-edited dangerous SQL rejected (table still intact) |
| Query history | executed query updates history; failed query recorded; delete one / clear all, 404 for unknown id |
| Execution safety | execution without `confirmed=true` → 400 |
| Export | CSV content; Excel opened with POI (values, numeric cells, Report sheet); PDF parsed with OpenPDF (question, SQL, report date, execution details, chart title, data); bad format → 400; unsafe SQL → 422 |
| End-to-end | generate → confirmed execute → history → CSV/Excel/PDF export |

## Not covered by automated tests (verify manually – see DEMO_GUIDE)
* the real MySQL 8 server and the real `nl2sql_readonly` privileges (H2 does not enforce MySQL grants)
* browser UI: voice input, charts, file downloads (the frontend has no automated tests; `npm run build` compiles it)
