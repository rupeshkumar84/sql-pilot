INSERT INTO departments (id, code, name, hod_name) VALUES
(1, 'CSE', 'Computer Science and Engineering', 'Dr. A'),
(2, 'ECE', 'Electronics and Communication Engineering', 'Dr. B');
INSERT INTO faculty (id, name, email, designation, department_id, joined_on) VALUES
(1, 'Dr. Mehta', 'mehta@college.edu', 'Professor', 1, '2015-07-01'),
(2, 'Dr. Rao', 'rao@college.edu', 'Professor', 2, '2016-07-01');
INSERT INTO students (id, roll_no, name, email, gender, date_of_birth, department_id, semester, admission_year, city) VALUES
(1, '24CSE001', 'Aarav Sharma', 'aarav@s.edu', 'Male', '2005-01-10', 1, 3, 2024, 'Delhi'),
(2, '24CSE002', 'Priya Verma', 'priya@s.edu', 'Female', '2005-02-11', 1, 3, 2024, 'Pune'),
(3, '24CSE003', 'Rohan Gupta', 'rohan@s.edu', 'Male', '2005-03-12', 1, 3, 2024, 'Jaipur'),
(4, '24ECE001', 'Sneha Nair', 'sneha@s.edu', 'Female', '2005-04-13', 2, 3, 2024, 'Chennai'),
(5, '24ECE002', 'Karan Patel', 'karan@s.edu', 'Male', '2005-05-14', 2, 3, 2024, 'Surat');
INSERT INTO subjects (id, code, name, department_id, semester, credits, faculty_id) VALUES
(1, 'CSE101', 'Data Structures', 1, 3, 4, 1),
(2, 'ECE101', 'Digital Electronics', 2, 3, 4, 2);
INSERT INTO marks (id, student_id, subject_id, exam_type, marks_obtained, max_marks) VALUES
(1, 1, 1, 'FINAL', 91.00, 100),
(2, 2, 1, 'FINAL', 85.50, 100),
(3, 3, 1, 'FINAL', 62.00, 100),
(4, 4, 2, 'FINAL', 88.00, 100),
(5, 5, 2, 'FINAL', 45.00, 100);
INSERT INTO fee_payments (id, student_id, amount, paid_on, payment_mode, status) VALUES
(1, 1, 45000.00, '2025-07-10', 'UPI', 'PAID'),
(2, 2, 45000.00, NULL, 'CARD', 'PENDING');
