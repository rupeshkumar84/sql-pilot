CREATE TABLE departments (
    id INT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(10) NOT NULL UNIQUE,
    name VARCHAR(100) NOT NULL,
    hod_name VARCHAR(100)
);
CREATE TABLE faculty (
    id INT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    email VARCHAR(120) NOT NULL,
    designation VARCHAR(50) NOT NULL,
    department_id INT NOT NULL,
    joined_on DATE NOT NULL,
    CONSTRAINT fk_faculty_department FOREIGN KEY (department_id) REFERENCES departments(id)
);
CREATE TABLE students (
    id INT AUTO_INCREMENT PRIMARY KEY,
    roll_no VARCHAR(20) NOT NULL UNIQUE,
    name VARCHAR(100) NOT NULL,
    email VARCHAR(120) NOT NULL,
    gender VARCHAR(10) NOT NULL,
    date_of_birth DATE NOT NULL,
    department_id INT NOT NULL,
    semester TINYINT NOT NULL,
    admission_year SMALLINT NOT NULL,
    city VARCHAR(60) NOT NULL,
    CONSTRAINT fk_students_department FOREIGN KEY (department_id) REFERENCES departments(id)
);
CREATE TABLE subjects (
    id INT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(15) NOT NULL UNIQUE,
    name VARCHAR(100) NOT NULL,
    department_id INT NOT NULL,
    semester TINYINT NOT NULL,
    credits TINYINT NOT NULL,
    faculty_id INT NOT NULL,
    CONSTRAINT fk_subjects_department FOREIGN KEY (department_id) REFERENCES departments(id),
    CONSTRAINT fk_subjects_faculty FOREIGN KEY (faculty_id) REFERENCES faculty(id)
);
CREATE TABLE marks (
    id INT AUTO_INCREMENT PRIMARY KEY,
    student_id INT NOT NULL,
    subject_id INT NOT NULL,
    exam_type VARCHAR(10) NOT NULL,
    marks_obtained DECIMAL(5,2) NOT NULL,
    max_marks DECIMAL(5,2) NOT NULL DEFAULT 100,
    CONSTRAINT fk_marks_student FOREIGN KEY (student_id) REFERENCES students(id),
    CONSTRAINT fk_marks_subject FOREIGN KEY (subject_id) REFERENCES subjects(id)
);
CREATE TABLE fee_payments (
    id INT AUTO_INCREMENT PRIMARY KEY,
    student_id INT NOT NULL,
    amount DECIMAL(10,2) NOT NULL,
    paid_on DATE,
    payment_mode VARCHAR(20) NOT NULL,
    status VARCHAR(10) NOT NULL,
    CONSTRAINT fk_fee_student FOREIGN KEY (student_id) REFERENCES students(id)
);
