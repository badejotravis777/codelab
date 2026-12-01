# CodeLab web demo

A no-install version of CodeLab that anyone can open in a browser, on a phone or a laptop, and that
can be hosted **for free** on Vercel, Netlify or GitHub Pages. Use it to let classmates and
lecturers try CodeLab before a school sets up the full app.

- **Student side, fully working:** pick an assignment, write Java, press Run, get CodeLab's feedback
  ("Line 3: expected ... but your program printed ...", compile errors, crashes, loops that never end).
- **Lecturer side, as a showcase:** the gradebook, score chart, copy check and side-by-side
  comparison of an invented example class.

## How it runs Java without a server

The code is sent to free public "online compiler" services: **Compiler Explorer** (godbolt.org)
first, **Wandbox** (wandbox.org) as a backup. To keep that to **one request per submission**, the
student's code is sent together with a small Java test harness (`src/lib/harness.js`) that:

- runs the student's program once per test, loading its classes fresh each time (so `static`
  variables start clean), with each test's own `System.in` and `System.out`;
- reports every test separately: correct output, wrong output, crash, `System.exit`, too much
  output, or still running after the time limit;
- works whether or not the service allows extra threads (Compiler Explorer does not).

The student's code is adjusted without moving any line: `public` is dropped from top-level classes
(the services use a fixed file name), `main` becomes `codelabMain` and `System.exit` becomes
`CodeLabTestHarness.exit`. Nothing inside strings or comments is changed.

The feedback text is a line-by-line port of CodeLab's Java `OutputComparator` and crash explainer
(`src/lib/compare.js`), so the demo and the app say exactly the same things.

**Limits of a demo:** hidden tests are part of the page (in the full app they stay secret on the
server), there are no accounts, and code runs on third-party services, so nothing private should be
pasted. For graded work a school runs the full CodeLab app (see `../docs/DEPLOYMENT.md`).

## The lecturer showcase data

`src/data/demo.json` is produced by CodeLab's **real Java engine**: the `WebDemoExport` tool grades
every example program with the real grader and checks the class with the real copy detector. After
changing the demo class (`src/main/java/com/codelab/service/DemoContent.java`), regenerate it from
the repository root:

```bash
./mvnw -q compile && java -cp target/classes com.codelab.tools.WebDemoExport web-demo/src/data/demo.json
```

## Run it on your computer

Needs Node.js 20 or newer. From this `web-demo` folder:

```bash
npm install
```

```bash
npm run dev
```

Then open the address it prints (usually http://localhost:5173). `npm test` runs the JavaScript
tests and `npm run build` makes the files to host, in `dist/`.

## Put it online for free with Vercel

1. Go to <https://vercel.com/new> and sign in with GitHub.
2. **Import** the `codelab` repository.
3. Next to **Root Directory**, click **Edit** and choose **`web-demo`**. Vercel then detects Vite by
   itself (build command `npm run build`, output folder `dist`).
4. Click **Deploy**. After about a minute you get a link like `https://codelab-demo.vercel.app`.

Every push to GitHub updates the site automatically. Netlify works the same way (base directory
`web-demo`, publish directory `web-demo/dist`).
