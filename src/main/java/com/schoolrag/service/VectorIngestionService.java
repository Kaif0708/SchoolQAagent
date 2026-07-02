package com.schoolrag.service;

import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.googleai.GoogleAiEmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingSearchResult;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * VectorIngestionService — embeds 5 table schema chunks at startup and
 * provides semantic schema retrieval for the RAG pipeline.
 */
@Service
public class VectorIngestionService {

    private static final Logger log = LoggerFactory.getLogger(VectorIngestionService.class);
    private static final String STORE_FILE = "schema_embedding_store.json";

    @Value("${google.api.key}")
    private String googleApiKey;

    private InMemoryEmbeddingStore<TextSegment> embeddingStore;
    private GoogleAiEmbeddingModel embeddingModel;

    // ── Schema chunks for each table ──────────────────────────────
    private static final List<String> SCHEMA_CHUNKS = List.of(
        """
        Table: students
        Description: Stores information about all enrolled students at the school.
        Columns:
          - student_id   INTEGER PRIMARY KEY AUTOINCREMENT — unique identifier for each student
          - first_name   TEXT NOT NULL                    — student's first name
          - last_name    TEXT NOT NULL                    — student's last name
          - grade_level  INTEGER NOT NULL                 — grade/year level (9, 10, 11, 12)
          - gpa          REAL NOT NULL (0.0-4.0)          — student's grade point average
        Use this table to query student details, filter by grade level or GPA, or look up names.
        """,

        """
        Table: teachers
        Description: Stores information about all teachers employed at the school.
        Columns:
          - teacher_id  INTEGER PRIMARY KEY AUTOINCREMENT — unique identifier for each teacher
          - first_name  TEXT NOT NULL                     — teacher's first name
          - last_name   TEXT NOT NULL                     — teacher's last name
          - department  TEXT NOT NULL                     — department (e.g., Mathematics, Science)
        Use this table to query teacher names, department, or join with classes.
        """,

        """
        Table: classes
        Description: Stores all class/course offerings at the school.
        Columns:
          - class_id    INTEGER PRIMARY KEY AUTOINCREMENT — unique identifier for each class
          - class_name  TEXT NOT NULL                     — name (e.g., Algebra I, Geometry, Biology)
          - subject     TEXT NOT NULL                     — subject area (e.g., Mathematics, Science)
          - teacher_id  INTEGER NOT NULL (FK -> teachers) — teacher assigned to this class
          - room_no     TEXT NOT NULL                     — classroom room number
        Use this table to find which teacher teaches which class, or join teachers to students.
        """,

        """
        Table: enrollments
        Description: Tracks which students are enrolled in which classes and their grades.
        Columns:
          - enrollment_id  INTEGER PRIMARY KEY AUTOINCREMENT — unique enrollment record
          - student_id     INTEGER NOT NULL (FK -> students)  — the enrolled student
          - class_id       INTEGER NOT NULL (FK -> classes)   — the class they attend
          - quarter_grade  TEXT                              — grade received (e.g., A, B+, C)
        Use this table to find class rosters, student grades, or join students with classes.
        """,

        """
        Table: attendance
        Description: Records daily attendance for each student.
        Columns:
          - attendance_id  INTEGER PRIMARY KEY AUTOINCREMENT — unique attendance record
          - student_id     INTEGER NOT NULL (FK -> students)  — the student
          - date           TEXT NOT NULL                     — date (format: YYYY-MM-DD)
          - status         TEXT NOT NULL CHECK IN ('Present', 'Absent') — attendance status
        Use this table to query attendance, find absent or present students on a date.
        Use LIKE for case-insensitive date and status matching.
        """
    );

    @PostConstruct
    public void init() {
        log.info("Initializing VectorIngestionService...");

        embeddingModel = GoogleAiEmbeddingModel.builder()
                .apiKey(googleApiKey)
                .modelName("gemini-embedding-001")
                .build();

        File storeFile = new File(STORE_FILE);

        if (storeFile.exists()) {
            log.info("Loading existing embedding store from {}...", STORE_FILE);
            try {
                embeddingStore = InMemoryEmbeddingStore.fromFile(storeFile.toPath());
                log.info("Embedding store loaded successfully.");
                return;
            } catch (Exception e) {
                log.warn("Failed to load embedding store, re-embedding: {}", e.getMessage());
            }
        }

        log.info("Embedding {} schema chunks (first run)...", SCHEMA_CHUNKS.size());
        embeddingStore = new InMemoryEmbeddingStore<>();

        for (String chunk : SCHEMA_CHUNKS) {
            TextSegment segment = TextSegment.from(chunk.strip());
            Embedding embedding = embeddingModel.embed(segment).content();
            embeddingStore.add(embedding, segment);
        }

        embeddingStore.serializeToFile(storeFile.toPath());
        log.info("Schema embeddings persisted to {}.", STORE_FILE);
    }

    /**
     * Retrieve the top-N most relevant schema chunks for a given query.
     *
     * @param queryText the user question to embed and search
     * @param nResults  number of top schema chunks to return
     * @return list of matching schema strings
     */
    public List<String> querySchema(String queryText, int nResults) {
        Embedding queryEmbedding = embeddingModel.embed(queryText).content();

        EmbeddingSearchRequest request = EmbeddingSearchRequest.builder()
                .queryEmbedding(queryEmbedding)
                .maxResults(nResults)
                .minScore(0.0)
                .build();

        EmbeddingSearchResult<TextSegment> result = embeddingStore.search(request);

        List<String> schemas = new ArrayList<>();
        for (EmbeddingMatch<TextSegment> match : result.matches()) {
            schemas.add(match.embedded().text());
        }

        log.info("Schema retrieval for '{}' -> {} result(s)", queryText, schemas.size());
        return schemas;
    }
}
