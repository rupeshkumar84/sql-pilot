USE nl2sql_db;

SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE IF EXISTS fee_payments;
DROP TABLE IF EXISTS marks;
DROP TABLE IF EXISTS subjects;
DROP TABLE IF EXISTS students;
DROP TABLE IF EXISTS faculty;
DROP TABLE IF EXISTS departments;
SET FOREIGN_KEY_CHECKS = 1;

CREATE TABLE departments (
    id        INT AUTO_INCREMENT PRIMARY KEY,
    code      VARCHAR(10)  NOT NULL UNIQUE,
    name      VARCHAR(100) NOT NULL,
    hod_name  VARCHAR(100)
) ENGINE=InnoDB;

CREATE TABLE faculty (
    id            INT AUTO_INCREMENT PRIMARY KEY,
    name          VARCHAR(100) NOT NULL,
    email         VARCHAR(120) NOT NULL UNIQUE,
    designation   VARCHAR(50)  NOT NULL,
    department_id INT          NOT NULL,
    joined_on     DATE         NOT NULL,
    CONSTRAINT fk_faculty_department FOREIGN KEY (department_id) REFERENCES departments(id)
) ENGINE=InnoDB;

CREATE TABLE students (
    id             INT AUTO_INCREMENT PRIMARY KEY,
    roll_no        VARCHAR(20)  NOT NULL UNIQUE,
    name           VARCHAR(100) NOT NULL,
    email          VARCHAR(120) NOT NULL UNIQUE,
    gender         ENUM('Male','Female') NOT NULL,
    date_of_birth  DATE         NOT NULL,
    department_id  INT          NOT NULL,
    semester       TINYINT      NOT NULL,
    admission_year SMALLINT     NOT NULL,
    city           VARCHAR(60)  NOT NULL,
    CONSTRAINT fk_students_department FOREIGN KEY (department_id) REFERENCES departments(id)
) ENGINE=InnoDB;

CREATE TABLE subjects (
    id            INT AUTO_INCREMENT PRIMARY KEY,
    code          VARCHAR(15)  NOT NULL UNIQUE,
    name          VARCHAR(100) NOT NULL,
    department_id INT          NOT NULL,
    semester      TINYINT      NOT NULL,
    credits       TINYINT      NOT NULL,
    faculty_id    INT          NOT NULL,
    CONSTRAINT fk_subjects_department FOREIGN KEY (department_id) REFERENCES departments(id),
    CONSTRAINT fk_subjects_faculty    FOREIGN KEY (faculty_id)    REFERENCES faculty(id)
) ENGINE=InnoDB;

CREATE TABLE marks (
    id             INT AUTO_INCREMENT PRIMARY KEY,
    student_id     INT           NOT NULL,
    subject_id     INT           NOT NULL,
    exam_type      ENUM('MIDTERM','FINAL') NOT NULL,
    marks_obtained DECIMAL(5,2)  NOT NULL,
    max_marks      DECIMAL(5,2)  NOT NULL DEFAULT 100,
    CONSTRAINT fk_marks_student FOREIGN KEY (student_id) REFERENCES students(id),
    CONSTRAINT fk_marks_subject FOREIGN KEY (subject_id) REFERENCES subjects(id),
    CONSTRAINT uq_marks UNIQUE (student_id, subject_id, exam_type)
) ENGINE=InnoDB;

CREATE TABLE fee_payments (
    id           INT AUTO_INCREMENT PRIMARY KEY,
    student_id   INT           NOT NULL,
    amount       DECIMAL(10,2) NOT NULL,
    paid_on      DATE,
    payment_mode ENUM('UPI','CARD','CASH','NET_BANKING') NOT NULL,
    status       ENUM('PAID','PENDING') NOT NULL,
    CONSTRAINT fk_fee_student FOREIGN KEY (student_id) REFERENCES students(id)
) ENGINE=InnoDB;

-- Query history (also auto-maintained by Hibernate "ddl-auto: update")
CREATE TABLE IF NOT EXISTS query_history (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    question      VARCHAR(500)  NOT NULL,
    generated_sql VARCHAR(5000),
    executed_sql  VARCHAR(5000),
    mode          VARCHAR(40)   NOT NULL,
    status        VARCHAR(20)   NOT NULL,
    row_count     INT,
    execution_ms  BIGINT,
    error_message VARCHAR(1000),
    created_at    DATETIME(6)   NOT NULL,
    executed_at   DATETIME(6)
) ENGINE=InnoDB;

-- Read-only account: SELECT on the domain tables only (no INSERT/UPDATE/DELETE/DDL, no query_history)
GRANT SELECT ON nl2sql_db.departments  TO 'nl2sql_readonly'@'localhost';
GRANT SELECT ON nl2sql_db.faculty      TO 'nl2sql_readonly'@'localhost';
GRANT SELECT ON nl2sql_db.students     TO 'nl2sql_readonly'@'localhost';
GRANT SELECT ON nl2sql_db.subjects     TO 'nl2sql_readonly'@'localhost';
GRANT SELECT ON nl2sql_db.marks        TO 'nl2sql_readonly'@'localhost';
GRANT SELECT ON nl2sql_db.fee_payments TO 'nl2sql_readonly'@'localhost';
FLUSH PRIVILEGES;
