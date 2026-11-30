# Architecture

This document explains how CodeLab is put together and why. Read it with the code open.

## The big picture

CodeLab is a single Spring Boot application: one Java process that serves the web pages, talks
to the database and grades code. That keeps it easy to install on one school server, with no
message brokers or separate services to run.

```mermaid
flowchart LR
    B[Browser] -->|HTTP| C[Controllers<br/>web/]
    C --> S[Services<br/>service/]
    S --> R[Repositories<br/>repository/]
    R --> DB[(Database<br/>H2 or PostgreSQL)]
    S -->|event after commit| Q[Grading queue<br/>worker threads]
    Q --> G[Grader<br/>grading/]
    G -->|one JVM per test| P[Student program]
    S --> D[Similarity detector<br/>similarity/]
    G --> T[Tokenizer<br/>source/]
    D --> T
```

### Layers and the rules between them

| Layer | Package | Knows about | Never does |
| --- | --- | --- | --- |
| Web | `web`, `templates` | services, forms | talk to the database directly |
| Services | `service` | repositories, engines, `AccessPolicy` | build HTML |
| Data | `domain`, `repository` | JPA | contain web or grading logic |
| Engines | `grading`, `similarity`, `source` | only the JDK | depend on Spring or the database |

The engines are plain Java on purpose. They are the interesting, hard part of CodeLab, and
keeping them free of frameworks makes them easy to test, understand and reuse (for example in a
command-line tool for offline marking).

## What happens when a student submits

```mermaid
sequenceDiagram
    participant Br as Browser
    participant SC as SubmissionController
    participant SS as SubmissionService
    participant DB as Database
    participant Q as GradingQueue
    participant W as GradingWorker
    participant G as Grader

    Br->>SC: POST /assignments/7/submissions
    SC->>SS: submit(assignment, me, code, practice)
    SS->>SS: enrolled? published? deadline? size? cooldown?
    SS->>DB: save Submission (QUEUED)
    SS-->>Q: SubmissionQueuedEvent (delivered after commit)
    SC-->>Br: redirect to /submissions/42
    Br->>Br: page polls /submissions/42/status
    Q->>W: grade(42) on a worker thread
    W->>DB: short transaction: mark RUNNING, copy code and tests
    W->>G: grade(code, tests, limits) (no transaction open)
    G-->>W: GradingReport
    W->>DB: short transaction: save results (GRADED)
    Br->>Br: status says finished, so reload and show results
```

Key decisions:

- **Grading is asynchronous.** A submission is saved and the request returns at once. When a
  whole class submits five minutes before the deadline, requests stay fast and the fixed pool of
  workers (`codelab.grading.workers`) protects the server.
- **The event is delivered after commit.** `@TransactionalEventListener(AFTER_COMMIT)` ensures a
  worker never looks for a submission that is not saved yet.
- **No transaction during grading.** The worker uses two short transactions around the slow part,
  so a ten-second grading run never holds database locks.
- **Restarts are safe.** On start-up, `GradingQueue.resumeUnfinishedWork` re-queues anything left
  QUEUED or RUNNING, and an in-flight set stops the same submission being graded twice at once.
- **Results are snapshots.** `TestResult` copies the test's name, input and expected output. If a
  lecturer edits tests later, old results still show what the student was graded against.
  "Re-grade" applies the new tests deliberately.

## The grading engine (`grading/`)

```
Grader.grade(source, tests, timeLimit, mode)
  1. size check                       reject > 64 KB
  2. SafetyScanner.scan(tokens)       reject files/network/processes/reflection/threads
  3. EntryPointFinder.find(tokens)    which class has main? (handles packages, any class name)
  4. JavaSourceCompiler.compile       javax.tools compiler, in-process, -proc:none, timeout
  5. for each test:
       ProgramRunner.run              new JVM: -Xmx, --limit-modules java.base, empty env,
                                      stdin fed, stdout/stderr captured with limits, timeout
       OutputComparator.compare       exact / trailing spaces / all spacing, plus a hint
  6. delete the temporary folder      always (finally)
```

- **Compiling in-process** with `ToolProvider.getSystemJavaCompiler()` avoids starting `javac` for
  every submission. Compiling does not run student code. Annotation processing, the one compiler
  feature that could, is disabled.
- **Running out-of-process** isolates crashes, infinite loops and memory exhaustion. Each test
  starts a fresh JVM (about 0.1 s with the start-up flags used), so tests cannot affect each other.
- Every limit lives in `SandboxSettings`, which is filled from `application.properties`.

See [SECURITY.md](SECURITY.md) for what this protects against, and what it does not.

## The copy detector (`similarity/`)

1. **Tokenize** each program and **normalise** it: names become `$`, numbers `0`, strings `""`.
   Comments and spacing were already dropped by the tokenizer.
2. **Hash every 12-token window** (k-gram), and **winnow** to a sample of fingerprints
   (Schleimer, Wilkerson & Aiken, *Winnowing: Local Algorithms for Document Fingerprinting*,
   SIGMOD 2003, the algorithm behind MOSS).
3. **Ignore innocent code**: the lecturer's starter code, and fragments found in more than half
   of the class.
4. **Candidates**: only pairs that share at least one fingerprint are examined further.
5. **Paired regions**: walk through program A's k-grams and grow regions that continue in the same
   order in program B. Regions shorter than 30 tokens (about three lines) are dropped.
6. **Score** = the share of each program's own code (excluding starter code) covered by the
   regions. The page shows the larger of the two, because a short program copied entirely into a
   longer one matters.
7. **Identical groups** are reported separately. They catch a leaked solution copied by most of
   the class, which step 3 would otherwise hide.

The same regions drive both the percentages and the side-by-side colours, so the two views can
never disagree. Performance: 200 students give 19,900 pairs, which takes well under a second
because most pairs are rejected at step 4.

**Limits, stated honestly:** a determined student who restructures a program by hand (reorders
methods, rewrites loops) can lower the score. No tool catches everything, which is why the page
says a high score is a reason to look closer, never proof.

## Data model

```mermaid
erDiagram
    APP_USER ||--o{ COURSE : teaches
    APP_USER ||--o{ ENROLLMENT : has
    COURSE ||--o{ ENROLLMENT : has
    COURSE ||--o{ ASSIGNMENT : contains
    ASSIGNMENT ||--o{ TEST_CASE : "is checked by"
    ASSIGNMENT ||--o{ SUBMISSION : receives
    APP_USER ||--o{ SUBMISSION : makes
    SUBMISSION ||--o{ TEST_RESULT : "is graded as"
```

- The schema is owned by **Flyway** (`src/main/resources/db/migration`). Hibernate only
  *validates* that the entities match (`ddl-auto=validate`). Schema changes are new numbered
  migration files, never edits to old ones.
- The SQL is portable between H2 (default, zero set-up) and PostgreSQL (production).
- `spring.jpa.open-in-view=false`: all database work happens inside services. Repositories use
  `@EntityGraph(type = LOAD)` to load what each page needs in one query.

## Permissions

Coarse rules are in `SecurityConfig` (signed in? admin?). Fine rules are in `AccessPolicy`, and
every service calls it before returning or changing data:

| Action | Who |
| --- | --- |
| See a course and its published assignments | its lecturer, admins, enrolled students |
| See drafts, gradebook, similarity, CSV; edit; re-grade | its lecturer, admins |
| See a submission | the student who made it, the course lecturer, admins |
| See a hidden test's input or expected output | the course lecturer and admins only |
| Create lecturer accounts, reset passwords | admins |

Putting the rules in the service layer means a new page cannot forget them: the data simply is
not returned.

## Configuration

Everything school-specific is in `application.properties` and can be overridden with environment
variables or a `config/application.properties` file next to the jar. Examples: the institution
name, time zone (default `Africa/Lagos`), grading limits, the container prefix and the database.
The `demo` profile switches to an in-memory database with example data.

## Front end

Server-rendered HTML (Thymeleaf), one stylesheet and one small script. No build step and no
JavaScript framework. Pages work without JavaScript, which only adds conveniences (editor keys,
adding test rows, auto-refreshing results). A strict Content-Security-Policy forbids inline
scripts and styles, so all JavaScript lives in `static/js/app.js`.
