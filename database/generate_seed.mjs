// Generates 03_seed_data.sql deterministically (same output every run).
// Usage:  node generate_seed.mjs > 03_seed_data.sql
let seed = 20260101;
const rnd = () => ((seed = (seed * 1664525 + 1013904223) % 4294967296) / 4294967296);
const pick = (a) => a[Math.floor(rnd() * a.length)];
const int = (lo, hi) => lo + Math.floor(rnd() * (hi - lo + 1));
const q = (s) => (s === null ? 'NULL' : `'${String(s).replace(/\\/g, '\\\\').replace(/'/g, "''")}'`);
const pad = (n, w) => String(n).padStart(w, '0');

const depts = [
  ['CSE', 'Computer Science and Engineering', 'Dr. Anil Verma', 30],
  ['IT', 'Information Technology', 'Dr. Sunita Rao', 20],
  ['ECE', 'Electronics and Communication Engineering', 'Dr. Rajesh Menon', 22],
  ['ME', 'Mechanical Engineering', 'Dr. Harpreet Singh', 16],
  ['CE', 'Civil Engineering', 'Dr. Meena Iyer', 14],
  ['EE', 'Electrical Engineering', 'Dr. Vikram Joshi', 18],
];
const maleFirst = ['Aarav','Rohan','Aditya','Karan','Vivek','Arjun','Rahul','Siddharth','Manish','Nikhil','Amit','Deepak','Harsh','Ishaan','Kunal','Pranav','Sahil','Tushar','Yash','Gaurav'];
const femaleFirst = ['Ananya','Priya','Sneha','Kavya','Neha','Pooja','Riya','Shruti','Aditi','Divya','Isha','Meera','Nisha','Sakshi','Tanvi','Anjali','Komal','Swati','Bhavna','Ritika'];
const last = ['Sharma','Verma','Gupta','Singh','Patel','Kumar','Mishra','Reddy','Nair','Iyer','Joshi','Mehta','Yadav','Chauhan','Pandey','Agarwal','Bansal','Kapoor','Malhotra','Saxena'];
const cities = ['Delhi','Mumbai','Pune','Lucknow','Jaipur','Bengaluru','Hyderabad','Chennai','Kolkata','Patna','Indore','Bhopal','Chandigarh','Noida','Ahmedabad'];
const designations = ['Professor','Associate Professor','Assistant Professor'];
const subjectNames = {
  CSE: ['Programming in C','Data Structures','Database Management Systems','Operating Systems','Computer Networks','Machine Learning'],
  IT: ['Web Technologies','Object Oriented Programming','Software Engineering','Cloud Computing','Information Security','Data Mining'],
  ECE: ['Basic Electronics','Digital Electronics','Signals and Systems','Analog Communication','Microprocessors','VLSI Design'],
  ME: ['Engineering Mechanics','Thermodynamics','Fluid Mechanics','Machine Design','Heat Transfer','Manufacturing Processes'],
  CE: ['Surveying','Structural Analysis','Concrete Technology','Geotechnical Engineering','Transportation Engineering','Environmental Engineering'],
  EE: ['Circuit Theory','Electrical Machines','Power Systems','Control Systems','Power Electronics','Electrical Measurements'],
};

const out = [];
out.push('USE nl2sql_db;', 'SET NAMES utf8mb4;', 'SET FOREIGN_KEY_CHECKS = 0;');

// departments
out.push('INSERT INTO departments (id, code, name, hod_name) VALUES');
out.push(depts.map((d, i) => `(${i + 1}, ${q(d[0])}, ${q(d[1])}, ${q(d[2])})`).join(',\n') + ';');

// faculty (3 per department)
const faculty = [];
let fid = 1;
depts.forEach((d, di) => {
  for (let k = 0; k < 3; k++) {
    const female = rnd() < 0.45;
    const name = `${k === 0 ? (female ? 'Dr. ' : 'Dr. ') : ''}${pick(female ? femaleFirst : maleFirst)} ${pick(last)}`;
    const email = `${name.toLowerCase().replace(/dr\. /, '').replace(/[^a-z]+/g, '.')}${fid}@college.edu`;
    faculty.push({ id: fid, dept: di + 1, name, email, desig: designations[k], joined: `${int(2008, 2022)}-${pad(int(1, 12), 2)}-${pad(int(1, 28), 2)}` });
    fid++;
  }
});
out.push('INSERT INTO faculty (id, name, email, designation, department_id, joined_on) VALUES');
out.push(faculty.map((f) => `(${f.id}, ${q(f.name)}, ${q(f.email)}, ${q(f.desig)}, ${f.dept}, ${q(f.joined)})`).join(',\n') + ';');

// subjects: one per semester 1..6 for each department
const subjects = [];
let sid = 1;
depts.forEach((d, di) => {
  subjectNames[d[0]].forEach((name, si) => {
    const fac = faculty.filter((f) => f.dept === di + 1)[si % 3];
    subjects.push({ id: sid, code: `${d[0]}${pad(si + 1, 1)}${pad(10 + si * 3, 2)}`, name, dept: di + 1, sem: si + 1, credits: pick([3, 4, 4]), fac: fac.id });
    sid++;
  });
});
out.push('INSERT INTO subjects (id, code, name, department_id, semester, credits, faculty_id) VALUES');
out.push(subjects.map((s) => `(${s.id}, ${q(s.code)}, ${q(s.name)}, ${s.dept}, ${s.sem}, ${s.credits}, ${s.fac})`).join(',\n') + ';');

// students
const students = [];
let stid = 1;
const usedNames = new Set();
depts.forEach((d, di) => {
  for (let k = 0; k < d[3]; k++) {
    const female = rnd() < 0.42;
    let name;
    do { name = `${pick(female ? femaleFirst : maleFirst)} ${pick(last)}`; } while (usedNames.has(name));
    usedNames.add(name);
    const sem = int(2, 6);
    const admission = 2026 - Math.ceil(sem / 2);
    const roll = `${String(admission).slice(2)}${d[0]}${pad(k + 1, 3)}`;
    students.push({
      id: stid, roll, name, email: `${name.toLowerCase().replace(/[^a-z]+/g, '.')}${stid}@student.college.edu`,
      gender: female ? 'Female' : 'Male', dob: `${int(2002, 2006)}-${pad(int(1, 12), 2)}-${pad(int(1, 28), 2)}`,
      dept: di + 1, sem, admission, city: pick(cities), ability: 68 + (rnd() + rnd() + rnd() - 1.5) * 26,
    });
    stid++;
  }
});
out.push('INSERT INTO students (id, roll_no, name, email, gender, date_of_birth, department_id, semester, admission_year, city) VALUES');
out.push(students.map((s) => `(${s.id}, ${q(s.roll)}, ${q(s.name)}, ${q(s.email)}, ${q(s.gender)}, ${q(s.dob)}, ${s.dept}, ${s.sem}, ${s.admission}, ${q(s.city)})`).join(',\n') + ';');

// marks: every student has MIDTERM + FINAL for each subject of own department with semester <= own semester
const marks = [];
let mid = 1;
const clamp = (v) => Math.max(28, Math.min(99, v));
for (const s of students) {
  for (const sub of subjects.filter((x) => x.dept === s.dept && x.sem <= s.sem)) {
    for (const exam of ['MIDTERM', 'FINAL']) {
      const v = clamp(s.ability + (rnd() - 0.5) * 24);
      marks.push(`(${mid++}, ${s.id}, ${sub.id}, ${q(exam)}, ${v.toFixed(2)}, 100.00)`);
    }
  }
}
for (let i = 0; i < marks.length; i += 400) {
  out.push('INSERT INTO marks (id, student_id, subject_id, exam_type, marks_obtained, max_marks) VALUES');
  out.push(marks.slice(i, i + 400).join(',\n') + ';');
}

// fee payments
const fees = [];
let fpid = 1;
for (const s of students) {
  const modes = ['UPI', 'CARD', 'CASH', 'NET_BANKING'];
  const installments = int(1, 2);
  for (let k = 0; k < installments; k++) {
    const pending = rnd() < 0.18;
    const amount = k === 0 ? pick([42000, 45000, 48000]) : pick([15000, 20000]);
    fees.push(`(${fpid++}, ${s.id}, ${amount.toFixed(2)}, ${pending ? 'NULL' : q(`2025-${pad(int(6, 12), 2)}-${pad(int(1, 28), 2)}`)}, ${q(pick(modes))}, ${q(pending ? 'PENDING' : 'PAID')})`);
  }
}
out.push('INSERT INTO fee_payments (id, student_id, amount, paid_on, payment_mode, status) VALUES');
out.push(fees.join(',\n') + ';');

out.push('SET FOREIGN_KEY_CHECKS = 1;');
console.log(out.join('\n'));
console.error(`departments=${depts.length} faculty=${faculty.length} subjects=${subjects.length} students=${students.length} marks=${marks.length} fees=${fees.length}`);
