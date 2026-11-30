# Learning Java with CodeLab

This guide turns CodeLab into a Java course. Instead of toy examples, you learn each idea in
code that does a real job, then change that code yourself.

**How to use it**

1. Set up the project (below) and make sure the tests pass.
2. Work through the stages **in order**. Each one points to a few files. Read the file top to
   bottom, then read the explanation here.
3. Do the "Try it" task at the end of each step. Breaking things on purpose is part of the plan:
   run the tests afterwards (`./mvnw test`, or `.\mvnw.cmd test` on Windows) and read what fails.
4. When a stage feels comfortable, try the exercises at the end.

Do not try to understand everything at once. Stages 1 to 3 are plain Java, the Java you are
being taught in class. Stage 4 adds Spring Boot, the framework most Java jobs use. It is fine to
spend weeks on stages 1 to 3.

---

## Setting up

You need two things: **Java (JDK 21)** and an editor. **VS Code** works well. IntelliJ IDEA is
another popular choice, but you do not need it. You do not need to install Maven: the project's
`mvnw` script downloads it for you.

**1. Install JDK 21**
- Go to <https://adoptium.net>, choose **Temurin 21 (LTS)** for your system and run the installer.
- On Windows, tick **"Set JAVA_HOME variable"** and **"Add to PATH"** during installation.
- Open a *new* terminal and check: `java -version` should print 21 (or newer).

**2. Set up VS Code**
- Install the **Extension Pack for Java** (by Microsoft) from the Extensions panel.
- Optional but helpful: **Spring Boot Extension Pack** (by VMware).
- *File → Open Folder* and choose the `codelab` folder. Wait for the Java extension to finish
  loading the project; the status bar shows its progress the first time.

**3. Run the tests**
- Open the **Testing** panel (the flask icon on the left) and press ▶ to run everything, or
  open a test file such as `src/test/java/com/codelab/grading/OutputComparatorTest.java` and
  click **Run Test** above a test.
- Or, in the VS Code terminal: `.\mvnw.cmd test` on Windows, `./mvnw test` on macOS/Linux.
  Green ticks / `BUILD SUCCESS` mean everything works.

**4. Run the app with the demo class**
- Windows: `.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=demo"` (keep the quotes:
  PowerShell needs them).
- macOS/Linux: `./mvnw spring-boot:run -Dspring-boot.run.profiles=demo`
- Open <http://localhost:8080>. Press **Ctrl+C** in the terminal to stop it.

Useful VS Code keys: **Ctrl+Click** (or F12) on a name jumps to where it is defined;
**Alt+Left** jumps back; **Ctrl+P** finds a file by name; **Ctrl+Shift+O** lists the methods in
the current file; **Shift+F12** shows everywhere a method is used.

---

## Stage 1: The basics, in small files

### 1.1 Enums: a fixed set of values
**Read:** `source/TokenType.java`, `grading/Verdict.java`, `grading/ComparisonMode.java`

An `enum` is a type with a fixed list of values. A variable of type `Verdict` can only be
`PASSED`, `WRONG_ANSWER`, `TIME_LIMIT_EXCEEDED`, `RUNTIME_ERROR` or `OUTPUT_LIMIT_EXCEEDED`, and
the compiler enforces it. That is much safer than using strings like `"passed"`, where a typo
compiles and then fails at run time.

`Verdict` shows that enums can have **fields and a constructor**, just like classes: each value
carries a label and an explanation, read with `verdict.label()`.

> **Try it:** add a constant to `ComparisonMode`, e.g. `IGNORE_CASE("Ignore upper/lower case")`.
> Compile (`./mvnw compile`, or `.\mvnw.cmd compile` on Windows). The compiler now complains in `OutputComparator`, because its
> `switch` no longer covers every case. That error is the compiler helping you.

### 1.2 Records: classes that carry data
**Read:** `source/Token.java`, `grading/TestSpec.java`, `grading/TestOutcome.java`

```java
public record Token(TokenType type, String text, int line) { ... }
```

This one line gives you a class with three private final fields, a constructor, accessor methods
(`token.text()`, not `getText()`), and `equals`, `hashCode` and `toString`. Records are
**immutable**: once made, they never change. That makes them easy to reason about and safe to
share.

`TestSpec` shows a **compact constructor**, the block without parentheses. It runs before the
fields are set, so it can clean values (`input == null ? "" : input`) and reject bad ones by
throwing an exception.

> **Try it:** in a test, create `new TestSpec("x", "1", "1", -5)`. What happens and why?

### 1.3 Strings, lists, loops and `switch`
**Read:** `grading/OutputComparator.java` and its test `OutputComparatorTest.java`

This is the best first "real" file. It decides whether a program printed the right thing and
explains the first difference. Notice:
- `text.replace("\r\n", "\n")`: Windows and Linux end lines differently.
- `split("\n", -1)`: the `-1` keeps empty lines at the end. Without it, Java silently drops them.
- `List<String>`, `ArrayList`, `lines.get(i)`, `lines.size()`, and a classic `for` loop.
- A **switch expression** (`return switch (mode) { case EXACT -> ...; }`), which returns a value.
- A **nested record** (`Comparison`) with **static factory methods** (`Comparison.match()`).
- `private` helper methods that keep the public method short.

> **Try it:** make the hint for a wrong line also say *which character* differs first, e.g.
> `"(first difference at character 5)"`. Add a test for it in `OutputComparatorTest`.

### 1.4 Reading text character by character
**Read:** `source/JavaTokenizer.java` and `JavaTokenizerTest.java`

A tokenizer is the first stage of every compiler. It turns `int total = 0;` into the tokens
`int`, `total`, `=`, `0`, `;`. Study how it works:
- **Fields** (`pos`, `line`, `tokens`) hold the state while one tokenizer object works through
  the text.
- The constructor is `private`; you use the **static method** `JavaTokenizer.tokenize(source)`.
  Each call creates a fresh object behind the scenes.
- The main `while` loop looks at one `char` and decides what kind of token starts there.
- `Character.isDigit`, `Character.isJavaIdentifierStart` and `src.startsWith(text, pos)` are
  standard library helpers.
- `Set.of(...)` creates an unmodifiable set; `KEYWORDS.contains(word)` is fast.

Then read `UnicodeEscapes.java`. It handles a strange Java rule that a student could use to
sneak blocked code past the safety scanner: `Runtime` means `Runtime`, even in comments.

> **Try it:** add a test showing that `"a+=1"` produces the tokens `a`, `+=`, `1`. Then write a
> tiny `main` method that prints the tokens of a file you choose.

---

## Stage 2: Object-oriented design

### 2.1 One job per class
**Read:** the `grading` package, starting with `Grader.java`

The grading engine is split into small classes, each with one job:

| Class | Its one job |
| --- | --- |
| `SafetyScanner` | refuse code that uses blocked APIs |
| `EntryPointFinder` | find the class that has `main` |
| `JavaSourceCompiler` | compile the source |
| `ProgramRunner` | run the program with limits |
| `OutputComparator` | compare the output |
| `Grader` | run the steps in order and collect the results |

`Grader` *has* a compiler and a runner (it creates them in its constructor). This is called
**composition**: building a bigger object out of smaller ones. Because each piece is separate,
each can be tested on its own. Look at the test folder: almost every class has its own test.

Notice the `grading` package does not import anything from Spring or the database. It takes text
in and returns a `GradingReport`. Keeping the core free of frameworks is a professional habit: the
engine could be reused in a command-line tool unchanged.

### 2.2 Exceptions
**Read:** `Grader.grade(...)`, `EntryPointFinder.java`, `service/CodeLabException.java`

- `EntryPointFinder` declares its own **checked exception**, `NoEntryPointException extends
  Exception`. "Checked" means the compiler forces callers to handle it, and `Grader` does with
  `try { ... } catch (EntryPointFinder.NoEntryPointException e) { ... }`.
- `Grader.grade` uses `try / catch / finally`. The `finally` block deletes the temporary folder
  **whatever happens**, even if compiling throws.
- `CodeLabException extends RuntimeException` is **unchecked**. Services throw it when a rule is
  broken ("The deadline has passed"), and controllers catch it to show the message.

> **Rule of thumb in this codebase:** an exception's message is written for the person who will
> read it. Compare `"Your code is 70 KB; the limit is 64 KB."` with `"size > max"`.

### 2.3 Interfaces and `try`-with-resources
**Read:** `Grader implements AutoCloseable`, and `GraderTest.studentProgramCannotSee...`

An **interface** is a promise that a class has certain methods. `AutoCloseable` promises a
`close()` method, which lets you write:

```java
try (Grader grader = new Grader(settings)) {
    ...
} // grader.close() is called here automatically, even after an exception
```

You also see interfaces from the library: `List` (implemented by `ArrayList`), `Map`
(`HashMap`, `LinkedHashMap`), `Set` (`HashSet`). Code is written against the interface
(`List<String> lines = new ArrayList<>()`), so the implementation can change later.

### 2.4 Stacks, and working with structure
**Read:** `grading/EntryPointFinder.java`

To know which class a `main` method belongs to, we must know which `{ ... }` block we are in.
Blocks nest, so we use a **stack** (`Deque<Scope>`): `push` when a class body opens, `pop` when it
closes, and `peek` to see the innermost class. This is the same idea compilers use for nested
scopes. It is a good file for practising tracing an algorithm by hand. Pick a test case and write
down the stack after every `{` and `}`.

### 2.5 Processes and threads
**Read:** `grading/ProgramRunner.java`

This is the most advanced file in the engine, so read it last. It:
- starts another program with **`ProcessBuilder`**, setting its folder and environment;
- uses **threads** to read the program's output *while it runs*. Without that, the program blocks
  once the operating system's buffer fills. `Thread.ofVirtual().start(...)` creates a Java 21
  *virtual thread*, a very cheap thread;
- waits with a timeout (`process.waitFor(limit, MILLISECONDS)`) and kills the process if needed;
- uses `volatile` for a flag that one thread writes and another reads.

> **Try it:** in `GraderTest`, add a test with a program that prints `"hi"` and then exits with
> `System.exit(3)`. What verdict does it get? Look at `Grader.runTest` to see why.

---

## Stage 3: Algorithms and data structures

### 3.1 Hashing
**Read:** `similarity/Fingerprinter.java`

A **hash** turns any amount of data into a fixed-size number; the same input always gives the
same number. `fnv1a` hashes one token; `kGramHashes` combines 12 token hashes into one number per
12-token window. Comparing numbers is much faster than comparing text.

**Normalisation** is the trick that defeats disguised copying: before hashing, every name becomes
`$`, every number `0` and every string `""`. So `int mark = sc.nextInt();` and
`int score = input.nextInt();` hash to the same value.

### 3.2 Winnowing (the MOSS algorithm)
**Read:** `Fingerprinter.winnow` and the class comment

Keeping every 12-token hash would work, but it is wasteful. Winnowing slides a window over
consecutive hashes (CodeLab uses 6) and keeps only the smallest in each window, never keeping
the same position twice. That keeps about a third of the hashes, yet guarantees that any copied
stretch of at least 17 tokens leaves at least one shared fingerprint.

Here it is on paper with a window of 4 (positions 0 to 9; on a tie, the rightmost is kept):

```
position:   0   1   2   3   4   5   6   7   8   9
hash:      77  42  98  42  13  60  71  88  25  90

window 0-3: 77 42 98 42  -> smallest 42, rightmost at position 3  -> keep 42@3
window 1-4: 42 98 42 13  -> smallest 13 at position 4             -> keep 13@4
window 2-5: 98 42 13 60  -> 13@4 again                           -> already kept
window 3-6: 42 13 60 71  -> 13@4 again                           -> already kept
window 4-7: 13 60 71 88  -> 13@4 again                           -> already kept
window 5-8: 60 71 88 25  -> smallest 25 at position 8             -> keep 25@8
window 6-9: 71 88 25 90  -> 25@8 again                           -> already kept

fingerprints kept: 42@3, 13@4, 25@8   (3 of the 10 hashes)
```

> **Try it:** write a test for `winnow` with `new long[]{5, 3, 8, 3, 9}` and window 2. Work out
> the expected answer on paper first. (Remember: on a tie, the rightmost smallest is kept.)

### 3.3 From fingerprints to evidence
**Read:** `similarity/SimilarityDetector.java`, `SimilarityDetectorTest.java`

The detector works like a search engine. It finds candidate pairs fast, using the winnowed
fingerprints, then measures each candidate pair exactly:
- `Map<Long, List<Integer>>` records where each hash occurs in program B.
- `regions(...)` walks through program A and grows **paired regions**: stretches that are the
  same code, in the same order, in both programs.
- Regions shorter than 30 tokens are dropped as coincidence.

The test `neighbouringCoincidencesDoNotAddUpToAMatch` documents a real bug found while building
CodeLab: two short coincidences sitting side by side in one program were once counted as one long
match. A good test names the bug it prevents.

Also notice the `Set`, `Map` and `merge` operations in `commonHashes`. They count how many
programs contain each hash, so code most of the class shares can be ignored.

---

## Stage 4: The web application (Spring Boot)

Spring Boot is a **framework**: instead of your code calling it, it calls your code. You write
small classes with annotations, and Spring connects them. Follow one request from start to end,
for example a student pressing **Submit**:

```
POST /assignments/7/submissions
  -> SecurityConfig          (is the person signed in? is the CSRF token valid?)
  -> SubmissionController.submit(...)          web/
       -> SubmissionService.submit(...)        service/   (rules: enrolled? deadline? size?)
            -> SubmissionRepository.save(...)  repository/ (Hibernate writes the SQL)
            -> publishes SubmissionQueuedEvent
  <- redirect to /submissions/42
...after the database transaction commits...
  GradingQueue -> GradingWorker.grade(42) -> Grader (stage 2) -> results saved
```

### 4.1 Dependency injection
**Read:** any service, e.g. `service/CourseService.java`

Classes never create their collaborators with `new`. They ask for them in the constructor:

```java
public CourseService(CourseRepository courses, EnrollmentRepository enrollments, ...) {
```

At start-up Spring creates one of each `@Service`, `@Component`, `@Repository` and `@Controller`
class and passes them to each other. In tests, you can pass in fake versions instead.

### 4.2 Entities: Java objects saved in a database
**Read:** `domain/User.java`, `domain/Submission.java`, `resources/db/migration/V1__create_tables.sql`

`@Entity` classes map to tables, and fields map to columns. Compare `Submission.java` with the
`submission` table in the SQL file, line by line. Things to notice:
- `@ManyToOne` (many submissions belong to one assignment) and `@OneToMany` (one submission has
  many test results).
- The constructor JPA needs is `protected` and empty. Our own constructor sets real values.
- **State changes go through methods** (`startGrading()`, `recordResult(...)`, `requeue()`), not
  setters. This is **encapsulation**: the class protects its own rules, so a score can never be
  set without the results that justify it.
- `equals` and `hashCode` compare by id, because an entity is "the same" if it is the same row.

### 4.3 Repositories: queries without SQL
**Read:** the `repository` package

These are interfaces only. Spring Data writes the code by reading method names:
`findByAssignmentAndStudentOrderBySubmittedAtDesc` becomes the SQL query you would expect. For
harder queries, `@Query` lets you write JPQL. The comments in `AssignmentRepository` explain
`@EntityGraph`: loading related data in the same query, so pages do not fail later with
`LazyInitializationException`. That bug happened while building CodeLab and the comment records
the fix.

### 4.4 Services: rules and transactions
**Read:** `service/SubmissionService.java`, `service/AccessPolicy.java`, `service/GradingWorker.java`

- `@Transactional` means "all of this method's database changes are saved together, or none are".
- `AccessPolicy` holds every "who may see this?" rule in one place. Services call it before
  returning data, so no page can forget the check.
- `GradingWorker` shows **explicit transactions** (`TransactionTemplate`): short transactions
  around a long, slow grading step, so the database is never locked for seconds.
- `GradingQueue` uses an **`ExecutorService`** (a thread pool) and a
  `ConcurrentHashMap`-backed set, which is safe to use from many threads at once.

### 4.5 Controllers, forms and templates
**Read:** `web/AuthController.java`, `web/form/RegistrationForm.java`, `templates/auth/register.html`

- `@GetMapping("/register")` shows the form; `@PostMapping("/register")` receives it.
- The form class uses **validation annotations** (`@NotBlank`, `@Size`). `@Valid` checks them, and
  `BindingResult` collects the problems, which the template shows next to each field.
- After a successful POST we **redirect** (the "Post/Redirect/Get" pattern), so refreshing the
  page does not submit the form twice.
- In templates, `th:text` inserts text **safely**. It escapes `<` and `>`, so a student named
  `<script>` cannot attack other users. `th:field` binds an input to a form field.

### 4.6 Security
**Read:** `security/SecurityConfig.java`, `security/CurrentUser.java`, then `docs/SECURITY.md`

Passwords are stored as BCrypt hashes, not as text. Every form carries a hidden CSRF token.
The Content-Security-Policy header stops injected scripts from running. Read `SECURITY.md` to
see why running untrusted student code is the hardest problem in this project.

---

## Testing: how professionals know their code works

**Read:** `GraderTest.java`, `SimilarityDetectorTest.java`, `web/CodeLabWebTest.java`

- Each test has three parts: **arrange** (set up), **act** (do one thing) and **assert** (check
  the result). Look for them in `wrongProgramGetsAHelpfulHint`.
- Test names are sentences: `infiniteLoopIsStoppedByTheTimeLimit`. When one fails, the name
  tells you what broke.
- `assertThat(...).isEqualTo(...)` comes from AssertJ and reads like English.
- `CodeLabWebTest` tests the whole app through MockMvc: real security, real database (in memory),
  real grading.

Habit to build: **when you fix a bug, first write a test that fails because of it**, then fix
the code and watch the test pass.

---

## Exercises

Each exercise is a real improvement CodeLab could ship. Work on a branch:
`git checkout -b exercise-ignore-case`.

### Beginner
1. **"Ignore case" comparison mode.** Add the enum value, implement it in `OutputComparator`, and
   add tests. It appears in the lecturer's drop-down automatically. Why does it?
2. **Show attempts on the student's course page.** The course page shows a student's latest score
   per assignment. Also show how many times they submitted.
3. **Friendlier crash hints.** In `Grader.describeCrash`, add special messages for
   `ArrayIndexOutOfBoundsException` and `NullPointerException`, with tests in `GraderTest`.

### Intermediate
4. **Maximum number of submissions.** Let lecturers limit submissions per student (e.g. 5). You
   will touch the entity, a new Flyway migration (`V2__...sql`), the form, the service rule and
   the template.
5. **Course-wide grade export.** One CSV with a column per assignment, for the whole course.
6. **Remove a student from a course** (lecturer only), with a confirmation.

### Advanced
7. **Run student code in Docker by default** when Docker is available (see `SECURITY.md`).
8. **A REST API** (`@RestController`) so the school portal could fetch grades directly.
9. **Support Python submissions.** Design how `Grader` could support more than one language
   without becoming a mess. Hint: an interface such as `LanguageRunner`.

---

## Words you will meet

| Word | Meaning | Where to see it |
| --- | --- | --- |
| class / object | a blueprint / one thing built from it | everywhere |
| record | a short class for immutable data | `Token`, `TestSpec` |
| enum | a fixed set of values | `Verdict`, `Role` |
| interface | a promise of methods | `AutoCloseable`, repositories |
| generic | a type with a type parameter, like `List<String>` | `Map<Long, List<Integer>>` |
| checked / unchecked exception | must be handled / need not be | `NoEntryPointException` / `CodeLabException` |
| immutable | cannot change after creation | records, `List.of(...)` |
| annotation | a label that tools read, like `@Entity` | domain, services |
| dependency injection | receiving collaborators instead of creating them | service constructors |
| transaction | a group of database changes saved all together | `@Transactional` |
| thread | a path of execution running at the same time as others | `GradingQueue`, `ProgramRunner` |
| hash | a number that summarises data | `Fingerprinter` |
