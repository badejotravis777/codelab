# CodeLab

**Auto-grading and copy detection for university programming courses.**

Students write Java in the browser and get feedback in seconds. Lecturers get a gradebook, a
grade export for the school portal, and a similarity report that sees through renamed variables
and reformatted code.

![A student working on an assignment](docs/images/student-assignment.png)

> **Use it online for free:** the [web version](web-demo/) runs on Vercel and Supabase (free plans,
> no card) with real accounts, courses, hidden tests and saved grades, plus a demo that needs no
> account. Setup takes about 15 minutes: see [web-demo/SETUP.md](web-demo/SETUP.md).

## Why CodeLab

In many programming courses, students write code on paper and wait weeks for it to be marked.
They rarely find out *why* an answer was wrong, and no lecturer can check 200 scripts against
each other for copying. CodeLab fixes that:

| Today | With CodeLab |
| --- | --- |
| Code is written on paper and never run | Code is compiled and run against real tests |
| Feedback arrives weeks later | Feedback arrives in seconds, with the exact line that differs |
| Marking 200 scripts takes days | Marking is automatic; grades export to CSV for the portal |
| Copying is noticed only by chance | Every pair of submissions is compared automatically |

CodeLab adds to the school portal; it does not replace it. It only needs a server, and
a single lecturer can start using it for a single assignment.

## Features

**For students**
- Join a course with a six-letter code from the lecturer.
- Write code in a browser editor (line numbers, Tab, auto-indent), or load a `.java` file.
- **Run sample tests** as often as they like, then **Submit for grading**.
- Plain-English feedback: *"Line 3: expected "Grade: A" but your program printed "Grade: B"."*,
  compiler errors that point at the line, and crash messages like
  *"ArithmeticException: / by zero (line 7)"*.

**For lecturers**
- Create assignments with instructions, starter code, a deadline and tests.
- **Sample** tests are shown to students; **hidden** tests only run on real submissions, and their
  answers are never revealed.
- Check the tests with a model answer before publishing.
- Gradebook with score distribution, late flags and attempts, plus **CSV export** for the portal.
- **Similarity check**: ranks every pair of submissions by shared code, ignoring the starter code
  and boilerplate the whole class shares, and shows suspicious pairs side by side.
- Re-grade everyone after fixing a wrong test.

**For administrators**
- Create lecturer accounts and reset forgotten passwords (one-time temporary passwords).

| Gradebook | Similarity check |
| --- | --- |
| ![Gradebook](docs/images/lecturer-gradebook.png) | ![Similarity check](docs/images/lecturer-similarity.png) |

| Test results | Side-by-side comparison |
| --- | --- |
| ![Test results](docs/images/student-result.png) | ![Comparison](docs/images/lecturer-compare.png) |

## Try it in two minutes

You only need **JDK 21 or newer** (the Java Development Kit, not just a JRE, because CodeLab uses
the Java compiler). You do **not** need to install Maven: the project includes the Maven wrapper
(`mvnw`), which downloads the right Maven version the first time you use it.

```bash
git clone https://github.com/badejotravis777/codelab.git
```

```bash
cd codelab
```

On Windows (PowerShell or the VS Code terminal):

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=demo"
```

On macOS or Linux:

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=demo
```

The first run takes a few minutes while Maven and the libraries download.

**Prefer a link to installing anything?** [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md) shows how to put
the demo online on a container host such as Hugging Face Spaces in about ten minutes.

Open <http://localhost:8080>. The demo profile loads an example class into a temporary database.
Everything is invented and disappears when you stop the app.

| Role | Username | Password |
| --- | --- | --- |
| Lecturer | `LECT001` | `lecturer-demo` |
| Student | `DEMO/24/CSC/001` (up to `012`) | `student-demo` |
| Admin | `admin` | `admin-demo` |

Things to look at: sign in as the lecturer, open **CSC 201 → Grade calculator**, then open the
**Gradebook** and the **Similarity check**. Two students in the demo copied from classmates, one
with renamed variables and changed formatting. Then sign in as a student and submit an answer.

## Running it for real

```bash
./mvnw package
```

```bash
CODELAB_ADMIN_PASSWORD='choose-a-strong-one' java -jar target/codelab.jar
```

(On Windows use `.\mvnw.cmd package`.)

On first start CodeLab creates the database (in `./data/`) and the `admin` account. Sign in as
admin, create lecturer accounts, and you are ready. For a shared server, use PostgreSQL and run
student code in containers: see **[docs/DEPLOYMENT.md](docs/DEPLOYMENT.md)** and
**[docs/SECURITY.md](docs/SECURITY.md)**.

## How it works

```
 Browser ──► Spring MVC controllers ──► services (rules, permissions) ──► database (JPA)
                                             │
                                             ▼
                                   grading queue (background threads)
                                             │
                     ┌───────────────────────┴───────────────────────┐
                     ▼                                               ▼
     Grader: scan ► compile ► run each test               Similarity detector:
     in a separate, limited JVM ► compare output          tokens ► fingerprints ► paired regions
```

- **Grading** compiles the code with the JDK's built-in compiler, then runs every test in a
  separate Java process with time, memory and output limits and an empty environment.
- **Copy detection** uses *winnowing*, the fingerprinting algorithm behind the MOSS plagiarism
  detector, to find candidate pairs quickly, then measures shared code exactly.

The full explanation is in **[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)**.

## Project layout

```
src/main/java/com/codelab/
├── source/       Java tokenizer shared by the grader and the copy detector
├── grading/      the grading engine (plain Java, no Spring)
├── similarity/   the copy detector (plain Java, no Spring)
├── domain/       database entities: User, Course, Assignment, TestCase, Submission, ...
├── repository/   database queries (Spring Data JPA)
├── service/      business rules, permissions, grading queue, demo data
├── security/     login, roles, password hashing
├── web/          controllers and form classes
└── config/       settings and engine set-up
src/main/resources/
├── templates/    HTML pages (Thymeleaf)
├── static/       CSS and JavaScript
└── db/migration/ database schema (Flyway)
```

## Tests

```bash
./mvnw test
```

There are 53 automated Java tests:
- **Grading engine:** real student programs are compiled and run, including infinite loops,
  crashes, output floods and attempts to bypass the safety checks.
- **Copy detector:** disguised copies, starter code, boilerplate and coincidences.
- **Web application:** registration, grading, deadlines, CSRF, and who can see what.

The web version has its own tests (`npm test` and `npm run test:db` in `web-demo/`).

## Documentation

| Document | For |
| --- | --- |
| [Learning Java with CodeLab](docs/LEARNING_JAVA.md) | Anyone learning Java: a guided tour of the code, plus exercises |
| [Architecture](docs/ARCHITECTURE.md) | How the parts fit together, and why |
| [Security](docs/SECURITY.md) | What is protected, how, and what to add on a shared server |
| [Deployment](docs/DEPLOYMENT.md) | Installing on a school server with PostgreSQL |
| [Free server on Oracle Cloud](docs/ORACLE_CLOUD.md) | Putting CodeLab online for free, step by step, with a one-command installer |
| [Pilot plan](docs/PILOT_PLAN.md) | Proposing CodeLab to a department and running a first pilot |
| [Web version](web-demo/README.md) | The free online app (Vercel + Supabase) and the no-install demo: how they work |
| [Online setup](web-demo/SETUP.md) | Putting the online app on Vercel + Supabase, click by click |

## Built with

Java 21, Spring Boot 4 (Spring MVC, Spring Security, Spring Data JPA), Thymeleaf, Flyway,
H2 / PostgreSQL, JUnit 5. No JavaScript framework; the pages work without JavaScript.

## Status

Version 0.1: complete enough for a pilot with one course. Tested on Linux with H2 and
PostgreSQL 16. See the roadmap in [docs/PILOT_PLAN.md](docs/PILOT_PLAN.md).
