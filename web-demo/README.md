# CodeLab on the web

The CodeLab website, hosted **for free** on Vercel. It is two things in one:

1. **The online app** (once connected to a free Supabase project): accounts, courses with join
   codes, assignments with deadlines and hidden tests, automatic grading, a gradebook with CSV
   export, a copy check, password resets and an administrator page.
   **To set it up, follow [SETUP.md](SETUP.md)** (about 15 minutes, no card needed).
2. **The demo** (always available, at `#/demo` once the app is online): an invented class to try
   without an account. Students can write and run code; the lecturer side is a showcase.

> **A note for Java learners.** CodeLab's main project, in the folder above this one, is written in
> Java, and that is where the learning guide is. This website is written in JavaScript (React), because
> Vercel cannot run a Java server. Its grading feedback and copy check are line-by-line ports of the
> Java classes (`OutputComparator`, `JavaTokenizer`, `SimilarityDetector`), and tests check that they
> give the same answers. Reading a Java class next to its JavaScript port is a good way to see what
> the two languages have in common.

## How the online app works

```
 Browser (React)  ───── publishable key (public) ─────►  Supabase: logins + Postgres database
   │   │                                                     ▲   the rules (Row Level Security)
   │   │ practice runs: sample tests only                    │   live inside the database
   │   ▼                                                     │
   │  Compiler Explorer (Wandbox as backup)                  │ secret key
   │                                                         │
   │ "Submit": the code + the person's login token           │
   ▼                                                         │
 Vercel function api/submit.js ──────────────────────────────┘
   checks who it is, the enrolment and the deadline, reads ALL tests (hidden ones too),
   grades the code on Compiler Explorer, and saves the score and results
```

- **Practice runs** ("Run sample tests") go straight from the browser to the code runner, using only
  the sample tests the student can already see. Nothing is saved.
- **Submissions** go through the server function, the only place that can read hidden tests and
  write scores. It saves each test's result; for hidden tests only the verdict (passed, wrong answer,
  crash...), never the input or expected output.
- **The copy check** runs in the lecturer's browser: it downloads the latest submission of each
  student and compares every pair (`src/lib/similarity.js`).

### What stops cheating

The website talks to the database directly with a public key, so every rule is enforced by the
database itself ([`supabase/schema.sql`](supabase/schema.sql)), not by the website:

| A student cannot... | Because |
| --- | --- |
| see hidden tests | the rule on `test_cases` only returns hidden rows to the course's lecturer |
| give themselves a score | nobody on the website may insert or change `submissions`; only the server function (secret key) can |
| make themselves a lecturer or administrator | the `role` column cannot be updated from the website; only `set_role()`, which checks for an administrator |
| see other students' work or courses they have not joined | the rules on `submissions`, `courses` and `profiles` |
| flood the grader | one submission at a time, and 10 seconds between submissions |

These rules are tested with real accounts against a real Supabase: `supabase/rls.test.js` (11
checks) and `supabase/api.test.js` (8 checks, including real grading).

### Honest limits

- **The Java runs on free public services** (Compiler Explorer, Wandbox). Hidden test inputs are sent
  to them as part of a run, they can be busy, and a whole department using them at once may hit their
  fair-use limits. That is fine for coursework and a pilot.
- **Not for exams.** The student's program runs in the same Java process as the test harness, so a
  determined student could interfere with how results are reported (they would still need their
  program to print the right answers). For high-stakes work, use the full Java app on a school server,
  where every test runs in its own locked-down container (see `../docs/SECURITY.md`).
- **Free plans:** Supabase pauses a free project after about a week without use (one click restores
  it), and Vercel's free Hobby plan is for non-commercial use.

## The demo

The demo's lecturer data, `src/data/demo.json`, is produced by CodeLab's **real Java engine**: the
`WebDemoExport` tool grades every example program with the real grader and checks the class with the
real copy detector. After changing the demo class (`../src/main/java/com/codelab/service/DemoContent.java`),
regenerate it from the repository root:

```bash
./mvnw -q compile && java -cp target/classes com.codelab.tools.WebDemoExport web-demo/src/data/demo.json
```

### How Java runs without a server of our own

The code is sent to Compiler Explorer (godbolt.org), with Wandbox (wandbox.org) as the backup. To
keep that to **one request per run**, the student's code is sent together with a small Java test
harness (`src/lib/harness.js`) that runs the program once per test, with fresh classes, its own
`System.in` and `System.out`, and a time limit; it reports each test separately (correct, wrong,
crash, `System.exit`, too much output, too slow). The student's code is adjusted without moving any
line: `public` is dropped from top-level classes, `main` becomes `codelabMain` and `System.exit`
becomes `CodeLabTestHarness.exit`. Nothing inside strings or comments is changed.

## Folder layout

```
web-demo/
├── SETUP.md              how to put the online app online (Supabase + Vercel)
├── vercel.json           function time limit and security headers
├── api/                  server functions (Vercel runs each file): submit, regrade, reset-password
├── server/               code shared by those functions, and dev-server.js to run them locally
├── supabase/
│   ├── schema.sql        tables, rules (Row Level Security) and database functions
│   └── *.test.js         tests of the rules and the server functions against a real Supabase
└── src/
    ├── App.jsx           shows the online app, or the demo if Supabase is not configured
    ├── online/           the online app's pages
    ├── demo/             the demo's pages
    ├── components/       code editor, test results, charts, side-by-side code
    ├── lib/              grading (harness, runner, compare), copy check, database helpers
    └── data/demo.json    the demo class, exported by the Java engine
```

## Run it and test it on your computer

Needs Node.js 20 or newer. From this folder:

```bash
npm install
```

```bash
npm test
```

```bash
npm run dev
```

`npm test` runs the unit tests (feedback, harness, copy check). `npm run dev` starts the site at the
address it prints: the demo, or the online app if `.env.local` exists (see [SETUP.md](SETUP.md); the
server functions then need `npm run dev:api` in a second terminal).

To run the database tests, start a local Supabase with the [Supabase CLI](https://supabase.com/docs/guides/local-development)
(`npx supabase start`, which needs Docker), apply `supabase/schema.sql` to it, and run
`npm run test:db` with `SUPABASE_URL`, `SUPABASE_PUBLISHABLE_KEY` and `SUPABASE_SECRET_KEY` set to
the values `supabase start` prints. Never point these tests at a real school project: they create
test accounts.

## Hosting only the demo

Without the Supabase variables the site is just the demo, which any static host can serve: on
Vercel, import the repository with **Root Directory** `web-demo`; on Netlify, base directory
`web-demo` and publish directory `web-demo/dist`.
