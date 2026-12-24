package com.nl2sql;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.nl2sql.exception.Exceptions.GenerationException;
import com.nl2sql.nlq.SqlGenerator;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class SqlGeneratorTest {

    private final SqlGenerator generator = new SqlGenerator();

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "Show all CSE students who scored more than 80 marks. | d.code = 'CSE' AND m.marks_obtained > 80",
        "Show me all students | FROM students s JOIN departments d ON d.id = s.department_id ORDER BY s.roll_no",
        "How many students are there in each department? | GROUP BY d.name",
        "Show average marks of each department | ROUND(AVG(m.marks_obtained), 2) AS average_marks",
        "Top 5 students by average marks | LIMIT 5",
        "Show students with pending fees | f.status = 'PENDING'",
        "Total fees collected by department | SUM(f.amount) AS total_fees",
        "Which department has the highest total fee collection? | ORDER BY total_fees DESC LIMIT 1",
        "List all faculty with their departments | FROM faculty fa JOIN departments d",
        "Show subjects offered in semester 3 | sub.semester = 3",
        "female students from Delhi | s.city = 'Delhi' AND s.gender = 'Female'",
        "students from Delhi and Mumbai | s.city IN ('Delhi', 'Mumbai')",
        "Who teaches DBMS | sub.name = 'Database Management Systems'",
        "count of assistant professors | fa.designation = 'Assistant Professor'",
        "Highest marks in each subject | MAX(m.marks_obtained) AS highest_marks",
        "students who failed in mechanical | m.marks_obtained < 40",
        "students with marks between 60 and 70 | BETWEEN 60 AND 70",
        "city wise number of students | GROUP BY s.city",
        "who is the HOD of civil | d.hod_name",
        "How many students are there city wise | GROUP BY s.city",
        "Female students from Delhi in IT | d.code = 'IT' AND s.city = 'Delhi'"
    })
    void translatesQuestion(String question, String expectedPart) {
        String sql = generator.generate(question);
        assertTrue(sql.contains(expectedPart), sql);
    }

    /** A part that is not understood must never be silently dropped. */
    @ParameterizedTest
    @ValueSource(strings = {
        "what is the weather today",
        "delete all students",
        "students not from Delhi",
        "students whose name starts with A",
        "students from Delhi or in CSE",
        "faculty from Delhi",
        "students older than 20"
    })
    void refusesWhatItDoesNotUnderstand(String question) {
        assertThrows(GenerationException.class, () -> generator.generate(question));
    }
}
