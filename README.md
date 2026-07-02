# 🏫 School RAG — Agentic Text-to-SQL Pipeline

> A production-grade **Retrieval-Augmented Generation (RAG)** system built with **Spring Boot + LangChain4j + Google Gemini** that lets users ask natural-language questions about a school database and get back formatted answers powered by an agentic multi-step pipeline.

---

## Table of Contents

- [What This Project Does](#what-this-project-does)
- [High-Level Architecture](#high-level-architecture)
- [Agentic Pipeline — Step by Step](#agentic-pipeline--step-by-step)
- [Tech Stack](#tech-stack)
- [Project Structure](#project-structure)
- [File-by-File Breakdown](#file-by-file-breakdown)
  - [Root Files](#root-files)
  - [Application Entry Point](#application-entry-point)
  - [Agents (`agents/`)](#agents-agents)
  - [Configuration (`config/`)](#configuration-config)
  - [Controller (`controller/`)](#controller-controller)
  - [Database (`db/`)](#database-db)
  - [Models / DTOs (`model/`)](#models--dtos-model)
  - [Services (`service/`)](#services-service)
  - [Observability (`observability/`)](#observability-observability)
  - [Tests](#tests)
  - [Resources](#resources)
- [Database Schema](#database-schema)
  - [Entity-Relationship Overview](#entity-relationship-overview)
  - [Table Definitions](#table-definitions)
  - [Seed Data Summary](#seed-data-summary)
- [REST API Contract](#rest-api-contract)
- [Configuration & Environment Variables](#configuration--environment-variables)
- [How to Run](#how-to-run)
- [How to Test](#how-to-test)
- [Key Design Decisions](#key-design-decisions)

---

## What This Project Does

A user sends a **natural-language question** (e.g. _"List all 10th graders with GPA above 3.0"_) to a REST endpoint. The system:

1. **Classifies** the question (is it a data query? a general question? out of scope?).
2. **Retrieves** the relevant database schema chunks via **vector similarity search** (RAG).
3. **Selects** the exact tables and columns needed.
4. **Generates** a valid SQLite query using an LLM.
5. **Executes** the query against a local SQLite database.
6. **Self-corrects** up to 3 times if the SQL fails.
7. **Formats** the raw results into a clean, human-readable markdown answer.

All of this happens through a **chain of 6 specialized LLM agents**, each with its own system prompt and structured JSON output contract.

---

## High-Level Architecture

```
┌──────────────────────────────────────────────────────────────────┐
│                        User (HTTP Client)                        │
│                   POST /api/query { "question": "..." }          │
└──────────────────────┬───────────────────────────────────────────┘
                       │
                       ▼
┌──────────────────────────────────────────────────────────────────┐
│                      QueryController (REST)                      │
│            Validates input → delegates to QueryPipeline          │
└──────────────────────┬───────────────────────────────────────────┘
                       │
                       ▼
┌──────────────────────────────────────────────────────────────────┐
│                     QueryPipeline (Orchestrator)                 │
│                                                                  │
│  Phase 2: TriageAgent ──────────────────────────────────┐        │
│      ├─ "general_question" → GeneralAssistant → respond │        │
│      ├─ "out_of_scope"     → polite refusal             │        │
│      └─ "data_question"    → continue ↓                 │        │
│                                                          │        │
│  Phase 3: VectorIngestionService.querySchema() (RAG)     │        │
│           + TableSelectorAgent                           │        │
│      └─ inScope=false → polite refusal                   │        │
│                                                          │        │
│  Phase 4: SQLGeneratorAgent → raw SQL                    │        │
│                                                          │        │
│  Phase 5: Execute SQL → if error → SQLRegeneratorAgent   │        │
│           (retry loop, max 3)                            │        │
│           → FormatAnswerAgent → markdown answer          │        │
└──────────────────────┬───────────────────────────────────────────┘
                       │
                       ▼
┌──────────────────────────────────────────────────────────────────┐
│                    SQLite Database (school.db)                    │
│       students | teachers | classes | enrollments | attendance    │
└──────────────────────────────────────────────────────────────────┘
```

---

## Agentic Pipeline — Step by Step

| Phase | Agent | LLM Config | Input | Output |
|-------|-------|------------|-------|--------|
| **Startup** | `VectorIngestionService` | Embedding model (`gemini-embedding-001`) | 5 schema description chunks | Persisted vector store (`schema_embedding_store.json`) |
| **Phase 2** | `TriageAgent` | Reasoning (temp=0.0) | User question | `TriageResult` — `{category, reasoning}` |
| **Phase 2b** | `GeneralAssistant` | Chat (temp=0.7) | User question | Free-form text answer _(only if `general_question`)_ |
| **Phase 3a** | `VectorIngestionService` | Embedding model | User question | Top-3 relevant schema chunks |
| **Phase 3b** | `TableSelectorAgent` | Reasoning (temp=0.0) | Schema context + question | `TableSelectionResult` — `{inScope, selections[]}` |
| **Phase 4** | `SQLGeneratorAgent` | Reasoning (temp=0.0) | Selected schema + question | `SQLGenerationResult` — `{sqlQuery, explanation}` |
| **Phase 5a** | `SQLRegeneratorAgent` | Reasoning (temp=0.0) | Failed SQL + error + question | `SQLRegenerateResult` — `{correctedSqlQuery, explanation}` |
| **Phase 5b** | `FormatAnswerAgent` | Formatting (temp=0.2) | Question + columns + rows JSON | Markdown-formatted answer string |

---

## Tech Stack

| Layer | Technology | Version |
|-------|-----------|---------|
| Framework | Spring Boot | 3.3.0 |
| Language | Java | 17 |
| LLM Integration | LangChain4j | 1.0.0-beta2 |
| LLM Provider | Google Gemini (`gemini-2.0-flash`) | — |
| Embedding Model | Google (`gemini-embedding-001`) | — |
| Vector Store | LangChain4j `InMemoryEmbeddingStore` | In-process, persisted to JSON |
| Database | SQLite | 3.45.1.0 (via `sqlite-jdbc`) |
| Rate Limiting | Guava `RateLimiter` | 33.2.1 |
| JSON Serialization | Jackson | (via Spring Boot starter) |
| Build Tool | Maven | — |
| Testing | JUnit 5 + Spring Boot Test | — |

---

## Project Structure

```
rag_java/
├── pom.xml                              # Maven build config & dependencies
├── school.db                            # SQLite database file (auto-created)
├── schema_embedding_store.json          # Persisted vector embeddings (auto-created)
├── README.md                            # ← You are here
│
├── src/main/java/com/schoolrag/
│   ├── SchoolRagApplication.java        # Spring Boot entry point
│   │
│   ├── agents/                          # LLM Agent interfaces (LangChain4j AI Services)
│   │   ├── TriageAgent.java             #   Classifies question type
│   │   ├── TableSelectorAgent.java      #   Picks relevant tables + columns
│   │   ├── SQLGeneratorAgent.java       #   Generates SQL from schema
│   │   ├── SQLRegeneratorAgent.java     #   Fixes broken SQL (self-correction)
│   │   ├── FormatAnswerAgent.java       #   Formats query results as markdown
│   │   └── GeneralAssistant.java        #   Handles general school Q&A
│   │
│   ├── config/                          # Spring @Configuration classes
│   │   ├── AIConfig.java                #   Creates Gemini models + registers agents
│   │   ├── LangfuseConfig.java          #   Provides LangfuseTracker bean
│   │   └── RateLimiterConfig.java       #   Guava rate limiter bean (5 req/min)
│   │
│   ├── controller/                      # REST controllers
│   │   └── QueryController.java         #   POST /api/query + GET /api/health
│   │
│   ├── db/                              # Database access layer
│   │   └── DatabaseManager.java         #   DDL, seed data, SQL execution
│   │
│   ├── model/                           # POJOs / DTOs
│   │   ├── QueryRequest.java            #   Incoming REST request body
│   │   ├── QueryResponse.java           #   Outgoing REST response body
│   │   ├── TriageResult.java            #   Output of TriageAgent
│   │   ├── TableSelectionResult.java    #   Output of TableSelectorAgent
│   │   ├── TableColumnSelection.java    #   Single table+columns within selection
│   │   ├── SQLGenerationResult.java     #   Output of SQLGeneratorAgent
│   │   └── SQLRegenerateResult.java     #   Output of SQLRegeneratorAgent
│   │
│   ├── service/                         # Core business logic
│   │   ├── QueryPipeline.java           #   Orchestrates the full 5-phase pipeline
│   │   └── VectorIngestionService.java  #   Schema embedding + RAG retrieval
│   │
│   └── observability/                   # Tracing / observability
│       └── LangfuseTracker.java         #   No-op trace/span tracker (pluggable)
│
├── src/main/resources/
│   └── application.properties           # App config (port, API keys, logging)
│
└── src/test/java/com/schoolrag/
    └── QueryPipelineTest.java           # 6 integration tests (end-to-end)
```

---

## File-by-File Breakdown

### Root Files

| File | Purpose |
|------|---------|
| `pom.xml` | Maven project descriptor. Defines parent (Spring Boot 3.3.0), Java 17, and all dependencies: LangChain4j core/gemini/ai-services, SQLite JDBC, Guava, Jackson, and Spring Boot starters for web and test. Compiles with `-parameters` flag for LangChain4j `@V` annotations. |
| `school.db` | Auto-generated SQLite database file. Created and seeded on first startup by `DatabaseManager`. Contains 5 tables with mock school data. |
| `schema_embedding_store.json` | Persisted vector embedding store. Created on first startup by `VectorIngestionService`. Contains embedded representations of 5 table schema descriptions. Loaded from disk on subsequent restarts to avoid re-calling the embedding API. |

---

### Application Entry Point

#### `SchoolRagApplication.java`
Standard Spring Boot main class. Annotated with `@SpringBootApplication` — triggers component scanning, auto-configuration, and starts the embedded Tomcat server on port 8000.

---

### Agents (`agents/`)

All agents are **Java interfaces** annotated with LangChain4j's `@SystemMessage` and `@UserMessage`. At runtime, LangChain4j's `AiServices.builder()` generates proxy implementations that call the configured Gemini model and parse responses into the declared return types.

| File | Role | System Prompt Summary | Input | Output |
|------|------|-----------------------|-------|--------|
| `TriageAgent.java` | **Question classifier** | Classifies into `data_question`, `general_question`, or `out_of_scope` | User question string | `TriageResult` |
| `TableSelectorAgent.java` | **Schema analyst** | Given retrieved schema context and the question, selects which tables/columns are needed. Returns `inScope=false` if the data doesn't exist in the DB (e.g. salaries). | Schema context + question | `TableSelectionResult` |
| `SQLGeneratorAgent.java` | **SQL writer** | Generates a valid SQLite `SELECT` query. Enforces `LIKE` for string comparisons, `LIMIT 1000`, no markdown fences. | Selected schema text + question | `SQLGenerationResult` |
| `SQLRegeneratorAgent.java` | **SQL debugger** | Takes a failed SQL + error message and produces a corrected query. Has the full table schema hardcoded in its prompt. | Question + failed SQL + error message | `SQLRegenerateResult` |
| `FormatAnswerAgent.java` | **Data presenter** | Converts raw query results (columns + rows JSON) into a clean markdown report with tables, headings, and bold highlights. | Question + columns + rows | `String` (markdown) |
| `GeneralAssistant.java` | **School chatbot** | Answers general K-12 educational questions (curricula, study tips, teaching strategies). No database access. | User question | `String` (free-form) |

---

### Configuration (`config/`)

| File | What It Does |
|------|-------------|
| `AIConfig.java` | **Central AI wiring.** Creates 3 `GoogleAiGeminiChatModel` beans with different temperature settings for different task types: **Reasoning** (temp=0.0, 2048 tokens) for Triage/TableSelector/SQLGenerator/SQLRegenerator, **Formatting** (temp=0.2, 4096 tokens) for FormatAnswer, and **Chat** (temp=0.7, 2048 tokens) for GeneralAssistant. Registers all 6 agent beans via `AiServices.builder()`. |
| `LangfuseConfig.java` | Provides a no-op `LangfuseTracker` bean. Placeholder for real Langfuse integration in production. |
| `RateLimiterConfig.java` | Provides a Guava `RateLimiter` bean configured at **5 permits/minute** (≈1 request every 12 seconds) to stay within Gemini free-tier limits. |

---

### Controller (`controller/`)

#### `QueryController.java`

Exposes two REST endpoints:

| Method | Path | Description |
|--------|------|-------------|
| `POST` | `/api/query` | Accepts `{"question": "..."}`, validates it, delegates to `QueryPipeline.execute()`, returns `QueryResponse` |
| `GET` | `/api/health` | Returns `{"status": "ok", "service": "School RAG"}` |

Validation: Returns `400 Bad Request` if the question is null or blank.

---

### Database (`db/`)

#### `DatabaseManager.java`

A Spring `@Component` that manages the entire SQLite lifecycle:

| Responsibility | Details |
|---------------|---------|
| **Connection management** | JDBC connection to `school.db` file in project root. Foreign keys enabled via `PRAGMA`. |
| **Schema creation** (`@PostConstruct`) | Creates all 5 tables with `CREATE TABLE IF NOT EXISTS` on startup. |
| **Data seeding** (`@PostConstruct`) | Inserts mock data only if `students` table is empty. Seeds: 18 students, 6 teachers, 8 classes, 30 enrollments, 36 attendance records. |
| **Query execution** | `executeQuery(String sql)` — executes arbitrary read-only SQL and returns a `QueryResult` record containing column names, row data, and any error message. |
| **`QueryResult`** | Inner `record` with `columns`, `rows`, and `errorMessage`. Has `hasError()` helper. |

---

### Models / DTOs (`model/`)

These are simple Java POJOs (getters + setters) used for JSON serialization/deserialization between the REST layer, the LLM agents, and the pipeline.

| Class | Fields | Used By |
|-------|--------|---------|
| `QueryRequest` | `question: String` | REST input from user |
| `QueryResponse` | `status`, `answer`, `sqlQuery`, `columns: List<String>`, `rows: List<List<Object>>`, `retries: int` | REST output to user |
| `TriageResult` | `category: String`, `reasoning: String` | TriageAgent output |
| `TableSelectionResult` | `inScope: boolean`, `selections: List<TableColumnSelection>`, `reasoning: String` | TableSelectorAgent output |
| `TableColumnSelection` | `tableName: String`, `columns: String` | Individual table pick within `TableSelectionResult` |
| `SQLGenerationResult` | `sqlQuery: String`, `explanation: String` | SQLGeneratorAgent output |
| `SQLRegenerateResult` | `correctedSqlQuery: String`, `explanation: String` | SQLRegeneratorAgent output |

---

### Services (`service/`)

#### `QueryPipeline.java` — _The Heart of the System_

This is the **orchestrator** that wires together all agents, the vector store, and the database into a single `execute(String question)` method. It implements the 5-phase agentic flow:

1. **Phase 2 — Triage**: Calls `TriageAgent.classify()`. Routes `general_question` → `GeneralAssistant`, `out_of_scope` → polite refusal, `data_question` → continue.
2. **Phase 3 — Schema Linker**: Calls `VectorIngestionService.querySchema()` to retrieve the top-3 most relevant schema chunks via vector similarity, then passes them to `TableSelectorAgent.selectTables()`. If `inScope=false`, returns an out-of-scope message.
3. **Phase 4 — SQL Generation**: Builds a text description of the selected tables/columns, passes it to `SQLGeneratorAgent.generateSQL()`. Strips any markdown code fences from the output.
4. **Phase 5 — Execute + Self-Correct + Format**: Runs the SQL against `DatabaseManager`. If it fails, enters a **retry loop** (max 3 attempts) using `SQLRegeneratorAgent.regenerate()`. On success, calls `FormatAnswerAgent.format()` to produce a markdown answer.

Every phase is rate-limited via Guava's `RateLimiter.acquire()` and traced via `LangfuseTracker`.

#### `VectorIngestionService.java` — _The RAG Engine_

Manages the **vector embedding** side of RAG:

- **Startup (`@PostConstruct`)**: Checks if `schema_embedding_store.json` exists on disk. If yes, loads it. If not, embeds all 5 table schema description chunks using `gemini-embedding-001` and persists them.
- **Query**: `querySchema(String queryText, int nResults)` — embeds the user's question, performs similarity search against the in-memory store, returns the top-N matching schema chunks as strings.

The 5 schema chunks are detailed, natural-language descriptions of each table (columns, types, constraints, usage hints). This helps the LLM understand the database structure contextually rather than just seeing raw DDL.

---

### Observability (`observability/`)

#### `LangfuseTracker.java`

A **no-op stub** for observability. Provides `Trace` and `Span` inner classes with empty `end()` methods. The `QueryPipeline` calls these throughout to mark spans (triage, schema-linker, sql-generation, retries, format). In production, you'd swap this with a real Langfuse SDK integration to get full pipeline traces.

---

### Tests

#### `QueryPipelineTest.java`

A **full Spring Boot integration test** that starts the real application context (with real Gemini API calls) and exercises 6 end-to-end scenarios:

| Test # | Scenario | Expected Status |
|--------|----------|-----------------|
| 1 | General conversational query (_"suggest algebra course topics"_) | `general_question` |
| 2 | Out-of-scope query (_"distance from Earth to Moon"_) | `out_of_scope` |
| 3 | Standard DB query (_"10th graders with GPA ≥ 3.0"_) | `success` — verifies ≥ 4 rows |
| 4 | Complex JOIN query (_"Who teaches Geometry and which students?"_) | `success` — verifies JOIN in SQL |
| 5 | Attendance query with date/case matching (_"absent on June 15, 2026"_) | `success` — verifies ≥ 3 rows |
| 6 | Untracked school data (_"teacher salaries and lunch budgets"_) | `out_of_scope` |

Each test has a 25-second sleep before execution to respect Gemini free-tier rate limits (5 RPM). Requires `GOOGLE_API_KEY` env variable.

---

### Resources

#### `application.properties`

```properties
server.port=8000                          # Server runs on port 8000
spring.application.name=school-rag

google.api.key=${GOOGLE_API_KEY:...}      # Gemini API key (env var or default)

langfuse.public.key=${LANGFUSE_PUBLIC_KEY:}   # Optional: Langfuse observability
langfuse.secret.key=${LANGFUSE_SECRET_KEY:}
langfuse.host=${LANGFUSE_HOST:https://cloud.langfuse.com}

logging.level.com.schoolrag=INFO
logging.level.dev.langchain4j=WARN
```

---

## Database Schema

### Entity-Relationship Overview

```
┌────────────┐        ┌────────────┐        ┌────────────┐
│  teachers  │        │   classes   │        │  students  │
│────────────│        │────────────│        │────────────│
│ teacher_id ├──1──┐  │ class_id   │  ┌──1──┤ student_id │
│ first_name │     │  │ class_name │  │     │ first_name │
│ last_name  │     └──┤ teacher_id │  │     │ last_name  │
│ department │        │ subject    │  │     │ grade_level│
└────────────┘        │ room_no    │  │     │ gpa        │
                      └─────┬──────┘  │     └──────┬─────┘
                            │         │            │
                         ┌──┴─────────┴──┐    ┌────┴────────┐
                         │  enrollments  │    │  attendance  │
                         │───────────────│    │─────────────│
                         │ enrollment_id │    │attendance_id│
                         │ student_id(FK)│    │student_id(FK│
                         │ class_id (FK) │    │ date        │
                         │ quarter_grade │    │ status      │
                         └───────────────┘    └─────────────┘
```

### Table Definitions

#### `students`
| Column | Type | Constraints |
|--------|------|-------------|
| `student_id` | INTEGER | PRIMARY KEY AUTOINCREMENT |
| `first_name` | TEXT | NOT NULL |
| `last_name` | TEXT | NOT NULL |
| `grade_level` | INTEGER | NOT NULL |
| `gpa` | REAL | NOT NULL, CHECK(0.0–4.0) |

#### `teachers`
| Column | Type | Constraints |
|--------|------|-------------|
| `teacher_id` | INTEGER | PRIMARY KEY AUTOINCREMENT |
| `first_name` | TEXT | NOT NULL |
| `last_name` | TEXT | NOT NULL |
| `department` | TEXT | NOT NULL |

#### `classes`
| Column | Type | Constraints |
|--------|------|-------------|
| `class_id` | INTEGER | PRIMARY KEY AUTOINCREMENT |
| `class_name` | TEXT | NOT NULL |
| `subject` | TEXT | NOT NULL |
| `teacher_id` | INTEGER | NOT NULL, FK → `teachers(teacher_id)` |
| `room_no` | TEXT | NOT NULL |

#### `enrollments`
| Column | Type | Constraints |
|--------|------|-------------|
| `enrollment_id` | INTEGER | PRIMARY KEY AUTOINCREMENT |
| `student_id` | INTEGER | NOT NULL, FK → `students(student_id)` |
| `class_id` | INTEGER | NOT NULL, FK → `classes(class_id)` |
| `quarter_grade` | TEXT | NULLABLE (e.g. "A", "B+", "C") |

#### `attendance`
| Column | Type | Constraints |
|--------|------|-------------|
| `attendance_id` | INTEGER | PRIMARY KEY AUTOINCREMENT |
| `student_id` | INTEGER | NOT NULL, FK → `students(student_id)` |
| `date` | TEXT | NOT NULL (format: `YYYY-MM-DD`) |
| `status` | TEXT | NOT NULL, CHECK IN (`'Present'`, `'Absent'`) |

### Seed Data Summary

| Table | Count | Details |
|-------|-------|---------|
| `teachers` | 6 | 2 Mathematics, 2 Science, 1 English, 1 History |
| `students` | 18 | Grades 9–12, GPAs 2.5–3.9 |
| `classes` | 8 | Algebra I/II, Geometry, Biology, Chemistry, Physics, English Lit, World History |
| `enrollments` | 30 | Each student enrolled in 1–2 classes with letter grades |
| `attendance` | 36 | 2 dates (2026-06-15, 2026-06-16), mix of Present/Absent |

---

## REST API Contract

### `POST /api/query`

**Request:**
```json
{
  "question": "List all students in 10th grade with GPA above 3.0"
}
```

**Response (success):**
```json
{
  "status": "success",
  "answer": "## 10th Grade Students with GPA Above 3.0\n\n| Name | GPA |\n|...",
  "sqlQuery": "SELECT first_name, last_name, gpa FROM students WHERE grade_level = 10 AND gpa > 3.0 LIMIT 1000",
  "columns": ["first_name", "last_name", "gpa"],
  "rows": [["Ethan", "Brown", 3.8], ["Sophia", "Davis", 3.2], ...],
  "retries": 0
}
```

**Response (general_question):**
```json
{
  "status": "general_question",
  "answer": "Here are some topics to cover in an introductory algebra course...",
  "sqlQuery": null,
  "columns": [],
  "rows": [],
  "retries": 0
}
```

**Response (out_of_scope):**
```json
{
  "status": "out_of_scope",
  "answer": "I'm sorry, this tool only answers school data queries...",
  "sqlQuery": null,
  "columns": [],
  "rows": [],
  "retries": 0
}
```

**Possible `status` values:** `success`, `general_question`, `out_of_scope`, `error`

### `GET /api/health`

Returns: `{"status": "ok", "service": "School RAG"}`

---

## Configuration & Environment Variables

| Variable | Required | Default | Description |
|----------|----------|---------|-------------|
| `GOOGLE_API_KEY` | **Yes** | Hardcoded fallback in properties | Google Gemini API key |
| `LANGFUSE_PUBLIC_KEY` | No | empty | Langfuse public key for observability |
| `LANGFUSE_SECRET_KEY` | No | empty | Langfuse secret key |
| `LANGFUSE_HOST` | No | `https://cloud.langfuse.com` | Langfuse host URL |

---

## How to Run

### Prerequisites
- Java 17+
- Maven 3.8+
- A Google Gemini API key

### Steps

```bash
# 1. Clone the project
git clone <repo-url>
cd rag_java

# 2. Set your API key
export GOOGLE_API_KEY=your-gemini-api-key      # Linux/Mac
set GOOGLE_API_KEY=your-gemini-api-key          # Windows CMD
$env:GOOGLE_API_KEY="your-gemini-api-key"       # PowerShell

# 3. Build
mvn clean package -DskipTests

# 4. Run
mvn spring-boot:run
# or
java -jar target/school-rag-1.0.0.jar
```

The server starts on **http://localhost:8000**.

### Quick Test

```bash
curl -X POST http://localhost:8000/api/query \
  -H "Content-Type: application/json" \
  -d '{"question": "Who are the students in 10th grade?"}'
```

---

## How to Test

```bash
# Run all 6 integration tests (requires GOOGLE_API_KEY, takes ~3 minutes due to rate limiting)
mvn test
```

> ⚠️ Tests call the real Gemini API. Each test sleeps 25 seconds to respect the free-tier rate limit of 5 requests per minute.

---

## Key Design Decisions

| Decision | Rationale |
|----------|-----------|
| **Multi-temperature LLM strategy** | Reasoning tasks (SQL generation, triage) use temp=0.0 for determinism. Formatting uses temp=0.2 for slight creativity. Conversational chat uses temp=0.7 for natural responses. |
| **LangChain4j AI Services (interfaces)** | Declarative agent design — just define an interface + annotations, and LangChain4j generates the LLM-calling implementation at runtime. Zero boilerplate. |
| **In-memory vector store persisted to JSON** | Avoids external vector DB dependency. Embeddings are computed once on first startup and loaded from disk afterwards, saving API calls and startup time. |
| **Schema-as-natural-language chunks** | Instead of raw DDL, schema chunks include descriptions, usage hints, and column semantics. This gives the LLM much richer context for accurate SQL generation. |
| **Self-correction loop (max 3 retries)** | LLMs occasionally generate invalid SQL. The SQLRegeneratorAgent receives the error message and fixes the query, significantly improving success rates. |
| **Guava RateLimiter** | Token-bucket rate limiting (5 req/min) ensures compliance with Gemini free-tier quotas without manual sleeps throughout the code. |
| **No-op LangfuseTracker** | Clean separation of observability concern. The pipeline always calls trace/span methods, but the no-op implementation means zero overhead when Langfuse isn't configured. Swappable for production. |
| **SQLite with JDBC** | Zero-infrastructure database. Auto-created, auto-seeded, file-based. Perfect for a demo/prototype that runs anywhere without external services. |
