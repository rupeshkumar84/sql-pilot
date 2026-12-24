# Live college demonstration guide

## A. 30 minutes before (pre-flight checklist)
Do every step on the demo laptop and tick it off. **Nothing below has been verified on your machine by me – this is the list that proves it works there.**

- [ ] MySQL service *MySQL80* is running.
- [ ] `.\database\init-db.ps1` completed and printed the row counts.
- [ ] Terminal 1: `cd backend; mvn spring-boot:run` → "Started Nl2sqlApplication".
- [ ] Terminal 2: `cd frontend; npm run dev`.
- [ ] Open http://localhost:5173 in Chrome/Edge, sign in.
- [ ] All three chips are green: **Backend UP · MySQL UP · Read-only DB UP**.
- [ ] Click the microphone once and **allow** the microphone permission. Say a sentence – it must appear in the box.
- [ ] Run the main question once end-to-end, export a PDF, open it. Then press *Clear all* in history.
- [ ] Have internet if you want voice input (browser speech service).

## B. Demo script (≈ 8 minutes)
1. **Architecture (1 min)** – React → Spring Boot → rule-based SQL translator → MySQL; explain the status chips are real checks.
2. **Show the schema** – click *Show database schema* (tables are read live from MySQL).
3. **Voice question** – click 🎤, say: *"Show all CSE students who scored more than 80 marks."* The text appears in the same editable box. Fix any mis-heard word by typing.
4. **Generate SQL** – click *Generate SQL*. Explain: the backend matched the phrases of your question with its rules, built the SQL, and the validator checked it ("✔ Passed validation").
5. **Review & confirm** – optionally edit the SQL, click *Confirm & Run Query*, confirm the dialog. Explain execution uses the **read-only** MySQL account.
6. **Results** – table of real rows, summary line (rows, ms, min/max/avg/total).
7. **Chart** – ask *"Show average marks of each department"* → bar chart appears automatically.
8. **Export** – click PDF, CSV and Excel; open the PDF (question, SQL, execution details, date, chart, data).
9. **History** – scroll down: every question with status, rows, time; *Load* re-opens a query.
10. **Security demo** – click in the SQL editor, replace the text with `DROP TABLE students` and press *Confirm & Run* → the server rejects it (422, reasons shown). Also try `SELECT * FROM query_history` → unknown/not permitted table.
11. **Failure handling (optional)** – stop the MySQL service to show the red chip and clear error.

## C. Sample questions for the presentation
| Question | What it shows |
|----------|---------------|
| Show all CSE students who scored more than 80 marks. | Joins + filter (main flow) |
| How many students are there in each department? | GROUP BY + chart |
| Show average marks of each department | AVG + chart |
| Top 5 students by average marks | Ranking, LIMIT |
| Show students with pending fees | Join on fee_payments |
| Total fees collected by department | SUM + chart |
| List all faculty with their departments | Join |
| Show subjects offered in semester 3 | Filter |
| How many students are there city wise | Grouping by city |
| Female students from Delhi in IT | Several filters together |
| Who teaches DBMS | Faculty–subject join |

Ask something outside the database (e.g. *What is the weather today*) to show that the app refuses instead of guessing.

## D. If something goes wrong on stage
| Problem | Quick action |
|---------|--------------|
| "I do not understand" | Use one of the sample questions above |
| Voice does not work | Type the question |
| Backend crashed | MySQL stopped? Start it, rerun `mvn spring-boot:run` |
| SQL is not what you wanted | Edit it in the editor (it is revalidated) – good chance to show human-in-the-loop |
