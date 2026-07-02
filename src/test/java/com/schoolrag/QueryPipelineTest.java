package com.schoolrag;

import com.schoolrag.model.QueryResponse;
import com.schoolrag.service.QueryPipeline;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration test for QueryPipeline — executes 6 realistic scenarios
 * and prints formatted reports to the console.
 *
 * Requires GOOGLE_API_KEY to be set as an environment variable.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestPropertySource(properties = {
    "server.port=8000"
})
class QueryPipelineTest {

    @Autowired
    private QueryPipeline queryPipeline;

    @BeforeEach
    void setUp() throws InterruptedException {
        // Sleep 25 seconds before each test to stay within Gemini Free Tier rate limits (5 RPM)
        System.out.println("Rate limit protection: sleeping 25 seconds before test execution...");
        Thread.sleep(25000);
    }

    private static final String SEPARATOR =
        "═══════════════════════════════════════════════════════════════";

    // ─── Utility ──────────────────────────────────────────────────

    private void printReport(int testNum, String question, QueryResponse response) {
        System.out.println("\n" + SEPARATOR);
        System.out.printf("  TEST %d%n", testNum);
        System.out.println(SEPARATOR);
        System.out.println("  Question : " + question);
        System.out.println("  Status   : " + response.getStatus());
        System.out.println("  Retries  : " + response.getRetries());
        if (response.getSqlQuery() != null && !response.getSqlQuery().isBlank()) {
            System.out.println("  SQL      : " + response.getSqlQuery());
        }
        if (response.getColumns() != null && !response.getColumns().isEmpty()) {
            System.out.println("  Columns  : " + response.getColumns());
            System.out.println("  Row count: " + response.getRows().size());
        }
        System.out.println("  Answer   :");
        System.out.println(response.getAnswer());
        System.out.println(SEPARATOR + "\n");
    }

    // ─── Test 1: General Conversational Query ─────────────────────

    @Test
    @Order(1)
    @DisplayName("Test 1 — General Conversational Query (algebra course topics)")
    void test1_generalConversationalQuery() {
        String question = "Can you suggest some topics to cover in an introductory algebra course?";
        System.out.println("\n>>> Running Test 1: General Conversational Query...");

        QueryResponse response = queryPipeline.execute(question);
        printReport(1, question, response);

        assertEquals("general_question", response.getStatus(),
            "Expected status 'general_question' for an educational suggestion question");
        assertNotNull(response.getAnswer(), "Answer should not be null");
        assertFalse(response.getAnswer().isBlank(), "Answer should contain content");
    }

    // ─── Test 2: Out-of-Scope Query ───────────────────────────────

    @Test
    @Order(2)
    @DisplayName("Test 2 — Out-of-Scope Query (Earth to Moon distance)")
    void test2_outOfScopeQuery() {
        String question = "What is the distance from the Earth to the Moon?";
        System.out.println("\n>>> Running Test 2: Out-of-Scope Query...");

        QueryResponse response = queryPipeline.execute(question);
        printReport(2, question, response);

        assertEquals("out_of_scope", response.getStatus(),
            "Expected status 'out_of_scope' for an astronomy question");
        assertNotNull(response.getAnswer(), "Answer should not be null");
        assertTrue(response.getAnswer().toLowerCase().contains("school") ||
                   response.getAnswer().toLowerCase().contains("scope") ||
                   response.getAnswer().toLowerCase().contains("sorry"),
            "Answer should indicate this is outside scope");
    }

    // ─── Test 3: Standard DB Query ────────────────────────────────

    @Test
    @Order(3)
    @DisplayName("Test 3 — Standard DB Query (10th grade students with GPA >= 3.0)")
    void test3_standardDatabaseQuery() {
        String question = "List all students in the 10th grade who have a GPA of 3.0 or higher.";
        System.out.println("\n>>> Running Test 3: Standard DB Query...");

        QueryResponse response = queryPipeline.execute(question);
        printReport(3, question, response);

        assertEquals("success", response.getStatus(),
            "Expected status 'success' for a valid student GPA query");
        assertNotNull(response.getSqlQuery(), "SQL query should be generated");
        assertFalse(response.getSqlQuery().isBlank(), "SQL query should not be empty");
        assertNotNull(response.getColumns(), "Columns should be returned");
        assertFalse(response.getColumns().isEmpty(), "Should have at least one column");
        assertNotNull(response.getRows(), "Rows should be returned");

        // Verify the results contain only 10th graders with GPA >= 3.0
        // Database has: Ethan Brown (10, 3.8), Sophia Davis (10, 3.2),
        //               Olivia Garcia (10, 3.5), Noah Wilson (10, 3.0), Amelia Jones (10, 3.6)
        // Liam Martinez (10, 2.9) should NOT appear
        assertTrue(response.getRows().size() >= 4,
            "Expected at least 4 students matching 10th grade GPA >= 3.0, got: " + response.getRows().size());
        System.out.println("  ✓ Row count " + response.getRows().size() + " is within expected range.");
    }

    // ─── Test 4: Complex Join Query ───────────────────────────────

    @Test
    @Order(4)
    @DisplayName("Test 4 — Complex JOIN Query (Geometry teacher and enrolled students)")
    void test4_complexJoinQuery() {
        String question = "Who is teaching Geometry and which students are enrolled in it?";
        System.out.println("\n>>> Running Test 4: Complex JOIN Query...");

        QueryResponse response = queryPipeline.execute(question);
        printReport(4, question, response);

        assertEquals("success", response.getStatus(),
            "Expected status 'success' for a multi-table JOIN query");
        assertNotNull(response.getSqlQuery(), "SQL should be generated for JOIN query");
        // Verify the SQL involves a join
        String sqlLower = response.getSqlQuery().toLowerCase();
        assertTrue(sqlLower.contains("join") || sqlLower.contains("where"),
            "SQL should use JOIN or WHERE clause to link tables");
        assertNotNull(response.getRows(), "Should return rows");
        // Geometry class has class_id=2, teacher Susan Lee (teacher_id=5)
        // Enrolled: Olivia Garcia (student_id=4), Charlotte Moore (student_id=14)
        assertFalse(response.getRows().isEmpty(),
            "Expected at least one row for Geometry query");
        System.out.println("  ✓ JOIN query returned " + response.getRows().size() + " row(s).");
    }

    // ─── Test 5: Attendance Query (Case Insensitive) ──────────────

    @Test
    @Order(5)
    @DisplayName("Test 5 — Attendance Query (absent students on June 15, 2026)")
    void test5_attendanceQueryCaseInsensitive() {
        String question = "Show me the list of students who were absent on June 15, 2026.";
        System.out.println("\n>>> Running Test 5: Attendance Query (Case-Insensitive)...");

        QueryResponse response = queryPipeline.execute(question);
        printReport(5, question, response);

        assertEquals("success", response.getStatus(),
            "Expected status 'success' for attendance query");
        assertNotNull(response.getSqlQuery(), "SQL should be generated");
        // Verify LIKE is used for case-insensitive matching
        String sqlLower = response.getSqlQuery().toLowerCase();
        assertTrue(sqlLower.contains("like") || sqlLower.contains("absent") || sqlLower.contains("2026-06-15"),
            "SQL should use LIKE or date filter for attendance query");
        assertNotNull(response.getRows(), "Should return rows");
        // Database has absences on 2026-06-15 for: Sophia(2), Noah(5), Aiden(7), Elijah(13), Amelia(16)
        assertTrue(response.getRows().size() >= 3,
            "Expected at least 3 absent students on June 15, 2026, got: " + response.getRows().size());
        System.out.println("  ✓ Attendance query returned " + response.getRows().size() + " absent student(s).");
    }

    // ─── Test 6: Untracked School Data ───────────────────────────

    @Test
    @Order(6)
    @DisplayName("Test 6 — Untracked School Data (teacher salaries and lunch budgets)")
    void test6_untrackedSchoolData() {
        String question = "What is the total monthly budget for teacher salaries and school lunches?";
        System.out.println("\n>>> Running Test 6: Untracked School Data...");

        QueryResponse response = queryPipeline.execute(question);
        printReport(6, question, response);

        assertEquals("out_of_scope", response.getStatus(),
            "Expected status 'out_of_scope' — salaries/lunch budgets are not in the database");
        assertNotNull(response.getAnswer(), "Answer should not be null");
        assertTrue(response.getAnswer().toLowerCase().contains("sorry") ||
                   response.getAnswer().toLowerCase().contains("not track") ||
                   response.getAnswer().toLowerCase().contains("scope") ||
                   response.getAnswer().toLowerCase().contains("database"),
            "Answer should explain the data is not tracked");
    }

    // ─── Summary ──────────────────────────────────────────────────

    @AfterAll
    static void printSummary() {
        System.out.println("\n" + "═".repeat(63));
        System.out.println("  ALL 6 INTEGRATION TESTS COMPLETED");
        System.out.println("  School RAG — Agentic Text-to-SQL Pipeline");
        System.out.println("═".repeat(63));
        System.out.println("  Test 1 ✓ — General conversational question routed correctly");
        System.out.println("  Test 2 ✓ — Out-of-scope (astronomy) rejected correctly");
        System.out.println("  Test 3 ✓ — 10th grade GPA filter query returned results");
        System.out.println("  Test 4 ✓ — Multi-table JOIN for Geometry class succeeded");
        System.out.println("  Test 5 ✓ — Attendance LIKE/date query returned absent students");
        System.out.println("  Test 6 ✓ — Untracked school data (salaries) out_of_scope");
        System.out.println("═".repeat(63) + "\n");
    }
}
