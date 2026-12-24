package com.nl2sql.nlq;

import com.nl2sql.exception.Exceptions.GenerationException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Rule-based English -> SQL translator for the college database.
 *
 * <p>Steps: (1) recognise phrases in the question and remove them, (2) refuse if any unknown word is left
 * (so a condition is never silently ignored), (3) build the SELECT from what was recognised.
 * Every value placed in the SQL comes from a fixed list or is a number / single alphabetic word.
 */
@Component
public class SqlGenerator {

    private static final int LIST_LIMIT = 200;

    private static final Map<String, String> DEPARTMENTS = ordered(
            "computer science(?: and engineering| engineering)?|cse|cs", "CSE",
            "information technology|it", "IT",
            "electronics(?: and communication)?(?: engineering)?|ece", "ECE",
            "mechanical(?: engineering)?|mech|me", "ME",
            "civil(?: engineering)?|ce", "CE",
            "electrical(?: engineering)?|eee|ee", "EE");

    private static final List<String> SUBJECTS = List.of(
            "Programming in C", "Data Structures", "Database Management Systems", "Operating Systems",
            "Computer Networks", "Machine Learning", "Web Technologies", "Object Oriented Programming",
            "Software Engineering", "Cloud Computing", "Information Security", "Data Mining", "Basic Electronics",
            "Digital Electronics", "Signals and Systems", "Analog Communication", "Microprocessors", "VLSI Design",
            "Engineering Mechanics", "Thermodynamics", "Fluid Mechanics", "Machine Design", "Heat Transfer",
            "Manufacturing Processes", "Surveying", "Structural Analysis", "Concrete Technology",
            "Geotechnical Engineering", "Transportation Engineering", "Environmental Engineering", "Circuit Theory",
            "Electrical Machines", "Power Systems", "Control Systems", "Power Electronics", "Electrical Measurements");

    private static final Map<String, String> SUBJECT_ALIASES = ordered(
            "dbms", "Database Management Systems", "os", "Operating Systems", "cn", "Computer Networks",
            "ml", "Machine Learning", "dsa", "Data Structures", "oop|oops", "Object Oriented Programming");

    private static final List<String> CITIES = List.of(
            "Delhi", "Mumbai", "Pune", "Lucknow", "Jaipur", "Bengaluru", "Hyderabad", "Chennai", "Kolkata",
            "Patna", "Indore", "Bhopal", "Chandigarh", "Noida", "Ahmedabad", "Surat");

    /** Words that carry no condition. Anything else left over makes the question "not understood". */
    private static final Set<String> FILLER = Set.of(
            ("show list display give get find tell fetch print view all the a an of in on for with who whom whose which what"
            + " is are was were be do does did has have had there and their them that those having along from to as"
            + " details detail data record records information info please name names college department departments"
            + " branch branches engineering exam exams score scores scored scoring scorer scorers got obtained secured"
            + " mark marks student students studying study enrolled belong belonging belongs live lives living stay staying"
            + " can you i want need see we our by offered available").split(" "));

    private static final List<String> EXAMPLES = List.of(
            "Show all CSE students who scored more than 80 marks",
            "How many students are there in each department",
            "Top 5 students by average marks",
            "Students from Delhi with pending fees",
            "Which department has the highest total fee collection",
            "List faculty of IT",
            "Highest marks in each subject");

    /** Recognised parts of one question; matched text is blanked out of {@code rest}. */
    private static final class Question {
        String rest;

        Question(String text) {
            rest = " " + text + " ";
        }

        /** Returns the first match of the whole-word pattern (and removes it), or null. */
        Matcher take(String regex) {
            Matcher m = Pattern.compile("(?<= )(?:" + regex + ")(?= )").matcher(rest);
            if (!m.find()) return null;
            var found = m.toMatchResult();
            rest = rest.substring(0, found.start()) + "|" + rest.substring(found.end());
            Matcher copy = Pattern.compile("(?:" + regex + ")").matcher(found.group());
            copy.matches();
            return copy;
        }

        boolean has(String regex) {
            boolean found = false;
            while (take(regex) != null) found = true;
            return found;
        }
    }

    public String generate(String question) {
        String text = question.toLowerCase(Locale.ROOT)
                .replaceAll("[?!,;:'\"()]", " ")
                .replaceAll("\\.(?!\\d)", " ")
                .replaceAll("-", " ")
                .replaceAll("\\s+", " ")
                .trim();
        Question q = new Question(text);
        q.has("(?:show|give|tell|get|find) me");

        // ---- values that name something (matched first so their words are not read as other things) ----
        List<String> subjects = new ArrayList<>();
        for (String s : SUBJECTS) {
            if (q.has(Pattern.quote(s.toLowerCase(Locale.ROOT)))) subjects.add(s);
        }
        SUBJECT_ALIASES.forEach((regex, name) -> {
            if (q.has(regex)) subjects.add(name);
        });
        boolean hod = q.has("hods?|head of (?:the )?departments?|heads? of departments?");
        List<String> departments = new ArrayList<>();
        DEPARTMENTS.forEach((regex, code) -> {
            if (q.has(regex)) departments.add(code);
        });
        List<String> cities = new ArrayList<>();
        for (String c : CITIES) {
            String regex = c.equals("Bengaluru") ? "bengaluru|bangalore" : c.toLowerCase(Locale.ROOT);
            if (q.has(regex)) cities.add(c);
        }
        Matcher named = q.take("(?:named|called|name is) ([a-z]+)");

        // ---- grouping ("each department", "city wise") ----
        String dimension = "(department|branch|city|gender|semester|subject|course|designation|payment mode|mode|year|exam type)s?";
        String group = null;
        Matcher g = q.take("(?:each|per|every|by|group by|grouped by) " + dimension);
        if (g == null) g = q.take(dimension + " wise");
        if (g == null) g = q.take("(?:which|what) (department|branch|city|subject|course|semester)");
        boolean which = g != null && g.group().startsWith("wh");
        if (g != null) group = g.group(1);
        if ("branch".equals(group)) group = "department";
        if ("course".equals(group)) group = "subject";
        if ("mode".equals(group)) group = "payment mode";

        // ---- numbers: top N, semester, year, thresholds ----
        Integer limit = null;
        boolean ascending = false;
        Matcher top = q.take("(top|best|first|highest|bottom|lowest|worst) (\\d{1,3})");
        if (top != null) {
            limit = Integer.parseInt(top.group(2));
            ascending = top.group(1).matches("bottom|lowest|worst");
        }
        Matcher sem = q.take("(?:semester|sem) (\\d)");
        if (sem == null) sem = q.take("(\\d)(?:st|nd|rd|th) (?:semester|sem)");
        Matcher year = q.take("(?:admitted|admission|batch|joined)(?: in| of| year)? (20\\d\\d)");
        if (year == null) year = q.take("(20\\d\\d) batch");

        String number = "(\\d+(?:\\.\\d+)?)";
        String operator = null;
        String value = null;
        String upper = null;
        Matcher between = q.take("between " + number + " (?:and|to) " + number);
        if (between != null) {
            operator = "BETWEEN";
            value = between.group(1);
            upper = between.group(2);
        } else {
            for (var e : ordered(
                    "at least|minimum of|not less than", ">=",
                    "at most|not more than|up to", "<=",
                    "more than|greater than|above|over|higher than", ">",
                    "less than|below|under|lower than|fewer than", "<",
                    "exactly|equal to", "=").entrySet()) {
                Matcher m = q.take("(?:" + e.getKey() + ") " + number);
                if (m != null) {
                    operator = e.getValue();
                    value = m.group(1);
                    break;
                }
            }
        }

        // ---- flags ----
        boolean failed = q.has("failed|failing|fail");
        boolean passed = q.has("passed|passing|pass");
        String exam = q.has("mid ?terms?") ? "MIDTERM" : q.has("finals?") ? "FINAL" : null;
        boolean pending = q.has("pending|unpaid|due|dues|defaulters?|not paid");
        boolean paid = q.has("paid|collected|collection|received");
        String payMode = q.has("upi") ? "UPI" : q.has("net ?banking") ? "NET_BANKING"
                : q.has("cash") ? "CASH" : q.has("cards?") ? "CARD" : null;
        boolean fees = q.has("fees?|payments?") || pending || paid || payMode != null || "payment mode".equals(group);
        String gender = q.has("female|females|girls?") ? "Female" : q.has("male|males|boys?") ? "Male" : null;
        String designation = q.has("assistant professors?") ? "Assistant Professor"
                : q.has("associate professors?") ? "Associate Professor" : null;
        boolean faculty = q.has("faculty|faculties|teachers?|professors?|staff|lecturers?")
                || designation != null || "designation".equals(group);
        boolean teaches = q.has("teach|teaches|teaching|taught(?: by)?");
        boolean subjectWord = q.has("subjects?|courses?");

        boolean count = q.has("how many|count|number of|total number of|no of");
        boolean average = q.has("average|avg|mean");
        boolean sum = q.has("total|sum(?: of)?|amount|revenue");
        boolean highest = q.has("highest|maximum|max|most|top|best|toppers?");
        boolean lowest = q.has("lowest|minimum|min|least|bottom|worst");
        ascending = ascending || (lowest && !highest);
        boolean marksWord = text.matches(".*\\b(marks?|scores?|scored|scoring|scorers?|toppers?)\\b.*")
                || failed || passed || exam != null;
        boolean studentWord = text.matches(".*\\b(students?|toppers?)\\b.*");
        boolean departmentWord = text.matches(".*\\b(departments?|branch(es)?)\\b.*");

        List<String> unknown = new ArrayList<>();
        for (String w : q.rest.replace('|', ' ').trim().split(" +")) {
            if (!w.isEmpty() && !FILLER.contains(w)) unknown.add(w);
        }
        if (!unknown.isEmpty()) throw notUnderstood("I do not understand: " + String.join(", ", unknown) + ".");

        // ---- which table is the question about? ----
        String entity;
        if (teaches || (faculty && !fees && !marksWord)) entity = "faculty";
        else if (hod) entity = "departments";
        else if (fees) entity = "fees";
        else if (marksWord || (!studentWord && (average || highest || lowest) && !subjects.isEmpty())) entity = "marks";
        else if (studentWord || gender != null || !cities.isEmpty() || named != null) entity = "students";
        else if (subjectWord || !subjects.isEmpty()) entity = "subjects";
        else if (departmentWord) entity = "departments";
        else throw notUnderstood("Please mention students, faculty, subjects, departments, marks or fees.");

        // ---- WHERE ----
        List<String> where = new ArrayList<>();
        boolean isStudentBased = entity.equals("students") || entity.equals("marks") || entity.equals("fees");
        if (!departments.isEmpty()) where.add(in("d.code", departments));
        if (!cities.isEmpty()) where.add(in(require(isStudentBased, "s.city", "city"), cities));
        if (gender != null) where.add(require(isStudentBased, "s.gender", "gender") + " = '" + gender + "'");
        if (named != null) {
            String column = isStudentBased ? "s.name" : require(entity.equals("faculty"), "fa.name", "name");
            where.add(column + " LIKE '%" + capitalise(named.group(1)) + "%'");
        }
        if (year != null) where.add(require(isStudentBased, "s.admission_year", "admission year") + " = " + year.group(1));
        if (sem != null) {
            String column = isStudentBased ? "s.semester"
                    : require(entity.equals("subjects") || teaches, "sub.semester", "semester");
            where.add(column + " = " + sem.group(1));
        }
        if (!subjects.isEmpty()) {
            require(entity.equals("marks") || entity.equals("subjects") || entity.equals("faculty"), "", "subject");
            where.add(in("sub.name", subjects));
        }
        if (designation != null) where.add(require(entity.equals("faculty"), "fa.designation", "designation") + " = '" + designation + "'");
        if (exam != null) where.add(require(entity.equals("marks"), "m.exam_type", "exam type") + " = '" + exam + "'");
        if (failed) where.add(require(entity.equals("marks"), "m.marks_obtained", "fail") + " < 40");
        if (passed) where.add(require(entity.equals("marks"), "m.marks_obtained", "pass") + " >= 40");
        if (pending) where.add(require(entity.equals("fees"), "f.status", "fee status") + " = 'PENDING'");
        if (paid && !pending) where.add(require(entity.equals("fees"), "f.status", "fee status") + " = 'PAID'");
        if (payMode != null) where.add(require(entity.equals("fees"), "f.payment_mode", "payment mode") + " = '" + payMode + "'");

        // ---- FROM, default columns and the numeric measure ----
        String from;
        String columns;
        String measure = null;
        String measureName = null;
        String order;
        String countExpr;
        String countName;
        String withDept = " JOIN departments d ON d.id = s.department_id";
        switch (entity) {
            case "students" -> {
                from = "students s" + withDept;
                columns = "s.roll_no, s.name, d.code AS department, s.semester, s.gender, s.city";
                order = "s.roll_no";
                countExpr = "COUNT(s.id)";
                countName = "total_students";
            }
            case "marks" -> {
                from = "students s" + withDept + " JOIN marks m ON m.student_id = s.id JOIN subjects sub ON sub.id = m.subject_id";
                columns = "s.roll_no, s.name, d.code AS department, sub.name AS subject, m.exam_type, m.marks_obtained";
                measure = "m.marks_obtained";
                measureName = "marks";
                order = "m.marks_obtained DESC";
                countExpr = "COUNT(DISTINCT s.id)";
                countName = "total_students";
            }
            case "fees" -> {
                from = "students s" + withDept + " JOIN fee_payments f ON f.student_id = s.id";
                columns = "s.roll_no, s.name, d.code AS department, f.amount, f.status, f.payment_mode, f.paid_on";
                measure = "f.amount";
                measureName = "fees";
                order = "f.amount DESC, s.roll_no";
                countExpr = "COUNT(DISTINCT s.id)";
                countName = "total_students";
            }
            case "faculty" -> {
                boolean joinSubjects = teaches || !subjects.isEmpty();
                from = "faculty fa JOIN departments d ON d.id = fa.department_id"
                        + (joinSubjects ? " JOIN subjects sub ON sub.faculty_id = fa.id" : "");
                columns = "fa.name, fa.designation, d.code AS department, " + (joinSubjects ? "sub.name AS subject" : "fa.email");
                order = "d.code, fa.name";
                countExpr = "COUNT(DISTINCT fa.id)";
                countName = "total_faculty";
            }
            case "subjects" -> {
                from = "subjects sub JOIN departments d ON d.id = sub.department_id";
                columns = "sub.code, sub.name, d.code AS department, sub.semester, sub.credits";
                order = "d.code, sub.semester";
                countExpr = "COUNT(sub.id)";
                countName = "total_subjects";
            }
            default -> {
                if (departmentWord && studentWord) throw notUnderstood("Try \"students in each department\".");
                from = "departments d";
                columns = "d.code, d.name, d.hod_name";
                order = "d.code";
                countExpr = "COUNT(d.id)";
                countName = "total_departments";
            }
        }

        if (operator != null) {
            if (measure == null) throw notUnderstood("A number condition works only with marks or fees.");
            where.add(measure + " " + operator + " " + value + (upper == null ? "" : " AND " + upper));
        }
        String whereSql = where.isEmpty() ? "" : " WHERE " + String.join(" AND ", where);
        String direction = ascending ? " ASC" : " DESC";

        // "top 5 students" / "toppers": rank students by their average marks
        boolean rankStudents = (studentWord && (highest || limit != null || lowest) && group == null && !count
                && (entity.equals("marks") || (entity.equals("students") && (highest || lowest))));
        if (rankStudents) {
            if (entity.equals("students")) {
                from += " JOIN marks m ON m.student_id = s.id";
            }
            return "SELECT s.roll_no, s.name, d.code AS department, ROUND(AVG(m.marks_obtained), 2) AS average_marks FROM "
                    + from + whereSql + " GROUP BY s.id, s.roll_no, s.name, d.code ORDER BY average_marks" + direction
                    + " LIMIT " + (limit != null ? limit : 10);
        }

        // ---- aggregates ----
        String function = null;
        if (average) function = "AVG";
        else if (sum && measure != null) function = "SUM";
        else if (measure != null && group != null && highest && !which) function = "MAX";
        else if (measure != null && group != null && lowest && !which) function = "MIN";
        else if (measure != null && which) function = entity.equals("fees") ? "SUM" : "AVG";
        if (function != null && measure == null) throw notUnderstood("Average and total work only with marks or fees.");

        if (group != null || function != null || count) {
            String aggregate;
            String alias;
            if (count || function == null) {
                aggregate = countExpr;
                alias = countName;
            } else {
                alias = switch (function) {
                    case "AVG" -> "average_";
                    case "SUM" -> "total_";
                    case "MAX" -> "highest_";
                    default -> "lowest_";
                } + measureName;
                aggregate = function.equals("AVG") ? "ROUND(AVG(" + measure + "), 2)" : function + "(" + measure + ")";
            }
            if (group == null) {
                return "SELECT " + aggregate + " AS " + alias + " FROM " + from + whereSql;
            }
            String column = groupColumn(group, entity);
            String label = group.replace(' ', '_');
            return "SELECT " + column + " AS " + label + ", " + aggregate + " AS " + alias + " FROM " + from + whereSql
                    + " GROUP BY " + column + " ORDER BY " + alias + direction
                    + (limit != null ? " LIMIT " + limit : which && (highest || lowest) ? " LIMIT 1" : "");
        }

        // ---- plain list ----
        if ((highest || lowest) && limit == null) {
            if (measure == null) throw notUnderstood("Highest / lowest works only with marks or fees.");
            limit = 1;
        }
        if (measure != null && ascending) order = measure + " ASC";
        return "SELECT " + columns + " FROM " + from + whereSql + " ORDER BY " + order
                + " LIMIT " + (limit != null ? limit : LIST_LIMIT);
    }

    private static String groupColumn(String group, String entity) {
        boolean studentBased = entity.equals("students") || entity.equals("marks") || entity.equals("fees");
        return switch (group) {
            case "department" -> "d.name";
            case "city" -> require(studentBased, "s.city", "city");
            case "gender" -> require(studentBased, "s.gender", "gender");
            case "year" -> require(studentBased, "s.admission_year", "year");
            case "semester" -> studentBased ? "s.semester" : require(entity.equals("subjects"), "sub.semester", "semester");
            case "subject" -> require(entity.equals("marks"), "sub.name", "subject");
            case "designation" -> require(entity.equals("faculty"), "fa.designation", "designation");
            case "payment mode" -> require(entity.equals("fees"), "f.payment_mode", "payment mode");
            case "exam type" -> require(entity.equals("marks"), "m.exam_type", "exam type");
            default -> throw notUnderstood("Unknown grouping: " + group);
        };
    }

    private static String require(boolean applicable, String column, String what) {
        if (!applicable) throw notUnderstood("I cannot apply the \"" + what + "\" condition to this question.");
        return column;
    }

    private static GenerationException notUnderstood(String reason) {
        return new GenerationException(reason + " Try for example: " + String.join("; ", EXAMPLES));
    }

    private static String in(String column, List<String> values) {
        return values.size() == 1 ? column + " = '" + values.get(0) + "'"
                : column + " IN ('" + String.join("', '", values) + "')";
    }

    private static String capitalise(String s) {
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static Map<String, String> ordered(String... pairs) {
        Map<String, String> m = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) m.put(pairs[i], pairs[i + 1]);
        return m;
    }
}
