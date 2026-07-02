package com.schoolrag.db;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.sql.*;
import java.util.*;

@Component
public class DatabaseManager {

    private static final Logger log = LoggerFactory.getLogger(DatabaseManager.class);
    private static final String DB_URL = "jdbc:sqlite:school.db";

    @PostConstruct
    public void init() {
        log.info("Initializing SQLite database...");
        try (Connection conn = getConnection()) {
            createTables(conn);
            seedData(conn);
            log.info("Database initialized successfully.");
        } catch (SQLException e) {
            log.error("Failed to initialize database", e);
            throw new RuntimeException("Database initialization failed", e);
        }
    }

    public Connection getConnection() throws SQLException {
        Connection conn = DriverManager.getConnection(DB_URL);
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("PRAGMA foreign_keys = ON");
        }
        return conn;
    }

    private void createTables(Connection conn) throws SQLException {
        String[] ddl = {
            """
            CREATE TABLE IF NOT EXISTS students (
                student_id   INTEGER PRIMARY KEY AUTOINCREMENT,
                first_name   TEXT NOT NULL,
                last_name    TEXT NOT NULL,
                grade_level  INTEGER NOT NULL,
                gpa          REAL NOT NULL CHECK(gpa >= 0.0 AND gpa <= 4.0)
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS teachers (
                teacher_id  INTEGER PRIMARY KEY AUTOINCREMENT,
                first_name  TEXT NOT NULL,
                last_name   TEXT NOT NULL,
                department  TEXT NOT NULL
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS classes (
                class_id    INTEGER PRIMARY KEY AUTOINCREMENT,
                class_name  TEXT NOT NULL,
                subject     TEXT NOT NULL,
                teacher_id  INTEGER NOT NULL,
                room_no     TEXT NOT NULL,
                FOREIGN KEY (teacher_id) REFERENCES teachers(teacher_id)
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS enrollments (
                enrollment_id  INTEGER PRIMARY KEY AUTOINCREMENT,
                student_id     INTEGER NOT NULL,
                class_id       INTEGER NOT NULL,
                quarter_grade  TEXT,
                FOREIGN KEY (student_id) REFERENCES students(student_id),
                FOREIGN KEY (class_id)   REFERENCES classes(class_id)
            )
            """,
            """
            CREATE TABLE IF NOT EXISTS attendance (
                attendance_id INTEGER PRIMARY KEY AUTOINCREMENT,
                student_id    INTEGER NOT NULL,
                date          TEXT NOT NULL,
                status        TEXT NOT NULL CHECK(status IN ('Present', 'Absent')),
                FOREIGN KEY (student_id) REFERENCES students(student_id)
            )
            """
        };
        try (Statement stmt = conn.createStatement()) {
            for (String sql : ddl) {
                stmt.execute(sql);
            }
        }
    }

    private void seedData(Connection conn) throws SQLException {
        // Only seed if tables are empty
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM students")) {
            if (rs.next() && rs.getInt(1) > 0) {
                log.info("Database already seeded, skipping.");
                return;
            }
        }

        log.info("Seeding database with mock data...");

        // ── Teachers (6) ──────────────────────────────────────────
        String insertTeacher = "INSERT INTO teachers (first_name, last_name, department) VALUES (?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(insertTeacher)) {
            Object[][] teachers = {
                {"Alice",   "Morgan",   "Mathematics"},
                {"Robert",  "Chen",     "Science"},
                {"Maria",   "Gomez",    "English"},
                {"James",   "Patel",    "History"},
                {"Susan",   "Lee",      "Mathematics"},
                {"David",   "Williams", "Science"}
            };
            for (Object[] t : teachers) {
                ps.setString(1, (String) t[0]);
                ps.setString(2, (String) t[1]);
                ps.setString(3, (String) t[2]);
                ps.addBatch();
            }
            ps.executeBatch();
        }

        // ── Students (18) ─────────────────────────────────────────
        String insertStudent = "INSERT INTO students (first_name, last_name, grade_level, gpa) VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(insertStudent)) {
            Object[][] students = {
                {"Ethan",    "Brown",    10, 3.8},
                {"Sophia",   "Davis",    10, 3.2},
                {"Liam",     "Martinez", 10, 2.9},
                {"Olivia",   "Garcia",   10, 3.5},
                {"Noah",     "Wilson",   10, 3.0},
                {"Emma",     "Taylor",   11, 3.9},
                {"Aiden",    "Anderson", 11, 2.7},
                {"Ava",      "Thomas",   11, 3.6},
                {"Lucas",    "Jackson",  11, 3.1},
                {"Isabella", "White",    12, 3.7},
                {"Mason",    "Harris",   12, 2.5},
                {"Mia",      "Martin",   12, 3.3},
                {"Elijah",   "Thompson", 9,  3.4},
                {"Charlotte","Moore",    9,  3.0},
                {"James",    "Johnson",  9,  2.8},
                {"Amelia",   "Jones",    10, 3.6},
                {"Logan",    "Clark",    11, 3.2},
                {"Harper",   "Lewis",    12, 3.9}
            };
            for (Object[] s : students) {
                ps.setString(1, (String) s[0]);
                ps.setString(2, (String) s[1]);
                ps.setInt(3, (int) s[2]);
                ps.setDouble(4, (double) s[3]);
                ps.addBatch();
            }
            ps.executeBatch();
        }

        // ── Classes (8) ───────────────────────────────────────────
        String insertClass = "INSERT INTO classes (class_name, subject, teacher_id, room_no) VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(insertClass)) {
            Object[][] classes = {
                {"Algebra I",         "Mathematics", 1, "101"},
                {"Geometry",          "Mathematics", 5, "102"},
                {"Biology",           "Science",     2, "201"},
                {"Chemistry",         "Science",     6, "202"},
                {"English Lit",       "English",     3, "301"},
                {"World History",     "History",     4, "401"},
                {"Algebra II",        "Mathematics", 1, "103"},
                {"Physics",           "Science",     2, "203"}
            };
            for (Object[] c : classes) {
                ps.setString(1, (String) c[0]);
                ps.setString(2, (String) c[1]);
                ps.setInt(3, (int) c[2]);
                ps.setString(4, (String) c[3]);
                ps.addBatch();
            }
            ps.executeBatch();
        }

        // ── Enrollments (30) ──────────────────────────────────────
        String insertEnroll = "INSERT INTO enrollments (student_id, class_id, quarter_grade) VALUES (?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(insertEnroll)) {
            Object[][] enrolls = {
                {1,  1, "A"},  {1, 2, "B+"},  {2, 1, "B"},   {2, 3, "A-"},
                {3,  1, "C+"},  {3, 5, "B"},   {4, 2, "A"},   {4, 6, "A-"},
                {5,  1, "B-"},  {5, 3, "B+"},  {6, 7, "A"},   {6, 5, "A+"},
                {7,  4, "C"},   {7, 6, "B-"},  {8, 7, "A-"},  {8, 8, "B"},
                {9,  4, "B+"},  {9, 5, "B"},   {10, 7, "A"}, {10, 8, "A-"},
                {11, 6, "C+"},  {11, 3, "B-"}, {12, 5, "A"}, {12, 6, "B+"},
                {13, 1, "B"},   {14, 2, "A-"}, {15, 3, "C"}, {16, 2, "A"},
                {17, 4, "B"},   {18, 8, "A+"}
            };
            for (Object[] e : enrolls) {
                ps.setInt(1, (int) e[0]);
                ps.setInt(2, (int) e[1]);
                ps.setString(3, (String) e[2]);
                ps.addBatch();
            }
            ps.executeBatch();
        }

        // ── Attendance (36) ───────────────────────────────────────
        String insertAttend = "INSERT INTO attendance (student_id, date, status) VALUES (?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(insertAttend)) {
            Object[][] attend = {
                {1,  "2026-06-15", "Present"}, {1,  "2026-06-16", "Present"},
                {2,  "2026-06-15", "Absent"},  {2,  "2026-06-16", "Present"},
                {3,  "2026-06-15", "Present"}, {3,  "2026-06-16", "Absent"},
                {4,  "2026-06-15", "Present"}, {4,  "2026-06-16", "Present"},
                {5,  "2026-06-15", "Absent"},  {5,  "2026-06-16", "Present"},
                {6,  "2026-06-15", "Present"}, {6,  "2026-06-16", "Present"},
                {7,  "2026-06-15", "Absent"},  {7,  "2026-06-16", "Absent"},
                {8,  "2026-06-15", "Present"}, {8,  "2026-06-16", "Present"},
                {9,  "2026-06-15", "Present"}, {9,  "2026-06-16", "Absent"},
                {10, "2026-06-15", "Present"}, {10, "2026-06-16", "Present"},
                {11, "2026-06-15", "Absent"},  {11, "2026-06-16", "Present"},
                {12, "2026-06-15", "Present"}, {12, "2026-06-16", "Present"},
                {13, "2026-06-15", "Absent"},  {13, "2026-06-16", "Present"},
                {14, "2026-06-15", "Present"}, {14, "2026-06-16", "Absent"},
                {15, "2026-06-15", "Present"}, {15, "2026-06-16", "Present"},
                {16, "2026-06-15", "Absent"},  {16, "2026-06-16", "Present"},
                {17, "2026-06-15", "Present"}, {17, "2026-06-16", "Present"},
                {18, "2026-06-15", "Present"}, {18, "2026-06-16", "Absent"}
            };
            for (Object[] a : attend) {
                ps.setInt(1, (int) a[0]);
                ps.setString(2, (String) a[1]);
                ps.setString(3, (String) a[2]);
                ps.addBatch();
            }
            ps.executeBatch();
        }

        log.info("Database seeded with {} students, 6 teachers, 8 classes, 30 enrollments, 36 attendance records.", 18);
    }

    /**
     * Execute a read-only SQL query and return structured results.
     */
    public QueryResult executeQuery(String sql) {
        log.info("Executing SQL: {}", sql);
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            ResultSetMetaData meta = rs.getMetaData();
            int colCount = meta.getColumnCount();

            List<String> columns = new ArrayList<>();
            for (int i = 1; i <= colCount; i++) {
                columns.add(meta.getColumnLabel(i));
            }

            List<List<Object>> rows = new ArrayList<>();
            while (rs.next()) {
                List<Object> row = new ArrayList<>();
                for (int i = 1; i <= colCount; i++) {
                    row.add(rs.getObject(i));
                }
                rows.add(row);
            }

            return new QueryResult(columns, rows, null);

        } catch (SQLException e) {
            log.warn("SQL execution error: {}", e.getMessage());
            return new QueryResult(List.of(), List.of(), e.getMessage());
        }
    }

    // ── Result container ──────────────────────────────────────────
    public record QueryResult(
            List<String> columns,
            List<List<Object>> rows,
            String errorMessage
    ) {
        public boolean hasError() {
            return errorMessage != null;
        }
    }
}
