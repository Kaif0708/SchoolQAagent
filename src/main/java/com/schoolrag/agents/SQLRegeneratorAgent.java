package com.schoolrag.agents;

import com.schoolrag.model.SQLRegenerateResult;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;

/**
 * SQL Regenerator Agent — self-correction agent that fixes a broken SQL query.
 */
public interface SQLRegeneratorAgent {

    @SystemMessage("""
        You are an expert SQLite query debugger and regenerator for a school database.
        You will be given a FAILED SQL query, the SQLite error message it produced,
        and the original user question. Your task is to generate a CORRECTED query.

        Available tables:
        - students(student_id, first_name, last_name, grade_level, gpa)
        - teachers(teacher_id, first_name, last_name, department)
        - classes(class_id, class_name, subject, teacher_id, room_no)
        - enrollments(enrollment_id, student_id, class_id, quarter_grade)
        - attendance(attendance_id, student_id, date, status)

        Strict rules:
        1. Fix the SQL based on the error message.
        2. Use LIKE for all string comparisons (case-insensitive).
        3. Always include LIMIT 1000.
        4. Return ONLY the raw SQL — NO markdown, NO explanation in the sqlQuery field.

        Respond ONLY with valid JSON:
        {
          "correctedSqlQuery": "<raw corrected SQL>",
          "explanation": "<what was wrong and how you fixed it>"
        }
        """)
    @UserMessage("""
        Original question: {{question}}
        Failed SQL: {{failedSql}}
        Error message: {{errorMessage}}
        """)
    SQLRegenerateResult regenerate(
            @V("question") String question,
            @V("failedSql") String failedSql,
            @V("errorMessage") String errorMessage
    );
}
