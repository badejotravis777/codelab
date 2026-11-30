# Security

CodeLab runs code written by students on the school's server. That is the hard problem, and this
document is honest about what CodeLab protects against on its own, and what a production server
must add.

## Threat model

| Threat | Example | Protection |
| --- | --- | --- |
| Accidental runaway code | infinite loop, huge recursion, printing forever | time limit, `-Xmx`, output limit, process killed |
| Snooping on the server | reading the database file or `/etc/passwd`, reading environment variables | safety scan, empty environment, **container (recommended)** |
| Attacking the network | opening sockets, calling other machines | safety scan, `--limit-modules`, **container with `--network=none`** |
| Escaping the program | starting a shell, loading native code | safety scan, **container** |
| Cheating | printing hidden test answers, reading another student's code | hidden tests never revealed; strict access rules |
| Web attacks | XSS, CSRF, session theft, guessing IDs in URLs | escaping, CSP, CSRF tokens, secure cookies, ownership checks |
| Weak or reused passwords | default admin password | BCrypt, first-start random admin password, forced change of temporary passwords |

## Running untrusted code

### What CodeLab does by itself

1. **Safety scan before compiling** (`SafetyScanner`). It refuses code that uses files
   (`File`, `FileReader`, `java.nio.file`, ...), the network (`java.net`), processes (`Runtime`,
   `ProcessBuilder`), reflection and class loading, server settings (`System.getenv`,
   `System.getProperty`), threads and native code. It works on tokens, after translating Unicode
   escapes exactly as the compiler does, so `Runtime` is still caught and words inside
   strings or comments are not. The student gets a clear message naming the line.
2. **Compile safely.** Annotation processing is disabled, the class path is only the submission's
   own folder, and compiling has a time limit.
3. **Run in a separate JVM** per test, with:
   - a wall-clock time limit (plus a start-up allowance), after which the process tree is killed;
   - a heap limit (`-Xmx`, default 128 MB) and a fixed stack size;
   - an output limit (default 64 KB), enforced while the program runs;
   - `--limit-modules java.base`: no HTTP client, SQL, GUI, scripting or compiler modules;
   - an **empty environment**: database passwords and other secrets in environment variables
     are not passed on (tested in `GraderTest`);
   - a fresh temporary working folder, deleted afterwards.
4. **Limit load**: a fixed number of grading workers, a cooldown between submissions, and a
   source size limit.

### What it cannot do by itself

Since Java 18 the Security Manager is deprecated, and it has been removed in recent Java
versions. There is no longer any way for a Java program to restrict what *another* Java program
may do. The safety scan is a strong first filter, but a blocklist can never be complete. The
programs still run as the same operating-system user as CodeLab.

**So, on any server shared by many students, run student programs in a container.**

### Recommended: run each program in a container

CodeLab can put any command in front of `java`. With Docker installed on the server:

```properties
codelab.grading.command-prefix=docker,run,--rm,-i,--network=none,--memory=256m,--pids-limit=64,--cpus=1,--read-only,--tmpfs,/tmp:size=16m,--user,65534:65534,-v,{workdir}:/work:ro,-w,/work,eclipse-temurin:21-jre
codelab.grading.java-command=java
```

Each test then runs in a throw-away container with no network, a memory and process limit, a
read-only file system, an unprivileged user, and access only to its own compiled classes.
`{workdir}` is replaced by the submission's folder. Notes:

- The Java version in the image must be at least the version of the JDK running CodeLab, because
  the classes are compiled by CodeLab's JDK.
- Starting a container adds about a quarter to half a second per test, depending on the
  machine. Raise `codelab.grading.startup-allowance` (for example to `3s`) and keep the number of
  tests modest.
- The user running CodeLab needs permission to use Docker. Treat that account as privileged.

**How it was tested.** With Docker 29 and the `eclipse-temurin:21-jre` image, and with the safety
scan deliberately switched *off*, so the container alone had to stop each program:

| The program tried to... | Result |
| --- | --- |
| print the right answer | passed |
| open a network connection | `SocketException: Network is unreachable` |
| read a file on the server (`/home/.../pom.xml`) | `NoSuchFileException`: it cannot see the server's files |
| write a file into its own folder | `Read-only file system` |
| find out which user it runs as | `uid=65534(nobody)` |

That test also found a bug, now fixed: temporary folders were readable by their owner only, so
the unprivileged container user could not load the program (`GraderTest` now guards against it).
Repeat a quick check on your own server after setting it up.

Other options: run the whole of CodeLab in its own virtual machine, or use `nsjail` or
`firejail` through the same prefix setting.

### Minimum for a small pilot without containers

For a pilot with one class, on a machine that holds nothing else:
- run CodeLab under a dedicated, unprivileged user account (never root or Administrator);
- keep the safety scan on (`codelab.grading.safety-scan=true`);
- use the default H2 database inside CodeLab's own folder, or PostgreSQL with a password that
  only CodeLab knows (environment variables are not passed to student programs);
- do not store anything else on that machine.

## The web application

- **Passwords** are hashed with BCrypt (via Spring Security's delegating encoder), never stored
  as text. Temporary passwords are random, shown once, and must be changed at first sign-in.
- **First administrator**: if `CODELAB_ADMIN_PASSWORD` is not set, a random password is written
  to the log once. There is no default password.
- **CSRF**: every form carries a token; forged cross-site form posts are rejected (tested).
- **XSS**: Thymeleaf escapes all text by default. A strict Content-Security-Policy allows only
  CodeLab's own scripts and styles, with no inline scripts, so injected markup cannot run.
  Clickjacking is blocked (`frame-ancestors 'none'`).
- **Access control**: every service checks `AccessPolicy` before returning data, so changing an
  ID in the URL does not reveal other courses or submissions (tested).
- **Hidden tests**: their input, expected output and hints are never sent to students (tested),
  because the hint would reveal the expected answer.
- **Sessions**: HTTP-only, SameSite=Lax cookies; Spring Security changes the session ID at login.
  Serve CodeLab over **HTTPS** in production (see DEPLOYMENT.md) so cookies are also `Secure`.
- **CSV export** defuses spreadsheet formula injection (a name like `=HYPERLINK(...)`).
- **Errors** never show stack traces to users (`server.error.include-stacktrace=never`).

## Known gaps (good next steps)

- No limit on login attempts yet (put a reverse proxy rate limit in front, or add one).
- No audit log of administrator actions.
- Students cannot reset their own passwords. An admin does it, which is deliberate for now.

## Reporting a problem

If you find a security problem, please do not open a public issue. Contact the maintainer
directly first, so it can be fixed before it is widely known.
