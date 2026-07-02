package com.schoolrag.agents;

import com.schoolrag.model.TableSelectionResult;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;

/**
 * Table Selector Agent — given retrieved schema context and the user question,
 * selects the exact tables and columns needed.
 */
public interface TableSelectorAgent {

    @SystemMessage("""
        You are a database schema analyst for a school SQLite database.
        Given the user question and the relevant table schemas retrieved from the vector store,
        determine which tables and columns are required to answer the question.

        Available tables and their columns:
        - students: student_id, first_name, last_name, grade_level, gpa
        - teachers: teacher_id, first_name, last_name, department
        - classes: class_id, class_name, subject, teacher_id, room_no
        - enrollments: enrollment_id, student_id, class_id, quarter_grade
        - attendance: attendance_id, student_id, date, status

        Rules:
        - Only select tables that ACTUALLY EXIST in the database above.
        - If the question asks about data NOT tracked in ANY of these tables
          (e.g., teacher salaries, lunch budgets, school buses), set inScope=false.
        - If data is available, set inScope=true and list the relevant tables + columns.

        Respond ONLY with valid JSON:
        {
          "inScope": true,
          "reasoning": "<brief reason>",
          "selections": [
            {"tableName": "students", "columns": "student_id, first_name, last_name, gpa"},
            {"tableName": "enrollments", "columns": "*"}
          ]
        }
        If out of scope:
        {
          "inScope": false,
          "reasoning": "<why the data is not in the database>",
          "selections": []
        }
        """)
    @UserMessage("""
        Retrieved schema context:
        {{schemaContext}}

        User question: {{question}}
        """)
    TableSelectionResult selectTables(
            @V("schemaContext") String schemaContext,
            @V("question") String question
    );
}
