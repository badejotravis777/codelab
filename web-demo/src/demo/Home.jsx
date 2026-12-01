import { load } from '../lib/storage.js';
import { REPO_URL } from '../lib/links.js';
import { demoHref } from '../lib/router.js';
import { isOnline } from '../lib/config.js';

export default function Home({ demo }) {
  return (
    <>
      <section className="hero">
        <span className="hero-tag">{demo.course.code} · Java</span>
        <h1>Write Java. Get feedback in seconds.</h1>
        <p>CodeLab compiles and tests your code the moment you press Run, and tells you exactly what went wrong,
          like <em>"Line 3: expected Grade: A but your program printed Grade: B"</em>. Nothing to install: try it right here.</p>
        <div className="actions">
          <a className="btn btn-primary btn-big" href={demoHref(`/a/${demo.assignments[1].id}`)}>Start coding</a>
          <a className="btn btn-big" href={demoHref('/lecturer')}>See the lecturer's view</a>
        </div>
      </section>

      <section className="card">
        <div className="card-header">
          <h2>Assignments</h2>
          <span className="muted small">{demo.course.code}: {demo.course.title}</span>
        </div>
        <div className="grid grid-3">
          {demo.assignments.map((a) => {
            const best = load(`best:${a.id}`, null);
            return (
              <a key={a.id} className="card assignment-card" href={demoHref(`/a/${a.id}`)}>
                <span className="title">{a.title}</span>
                <span className="muted small">{a.instructions.split('\n')[0]}</span>
                <span className="small">
                  {a.tests.length} test{a.tests.length === 1 ? '' : 's'} · {a.maxScore} marks
                  {best !== null && <> · <span className={best === a.maxScore ? 'badge badge-ok' : 'badge'}>Your best: {best}/{a.maxScore}</span></>}
                </span>
              </a>
            );
          })}
        </div>
      </section>

      <section className="card">
        <h2>How it works</h2>
        <ol className="steps">
          <li><strong>Write</strong> your Java in the editor, or start from the code that is already there.</li>
          <li><strong>Run the sample tests</strong> as often as you like. You see the input, the expected output and what your program printed.</li>
          <li><strong>Submit</strong> to run every test, including hidden ones, and get your score.</li>
        </ol>
      </section>

      <section className="grid grid-2">
        <div className="card">
          <h2>For lecturers</h2>
          <ul className="check-list">
            <li>Automatic marking with tests they write once</li>
            <li>A gradebook with a score chart and CSV export for the school portal</li>
            <li>A copy check that sees through renamed variables and reformatting</li>
          </ul>
          <a className="btn" href={demoHref('/lecturer')}>Open the lecturer view</a>
        </div>
        <div className="card">
          <h2>This is a demo</h2>
          <p className="small">The full CodeLab app adds sign-in with matric numbers, courses with join codes, deadlines,
            hidden tests that stay secret on the server, and safe grading on the school's own server.</p>
          <p className="small">It is open source and built in Java with Spring Boot, with a step-by-step learning guide
            that explains every part of the code.</p>
          <div className="actions">
            {isOnline && <a className="btn btn-primary" href="#/">Sign in to the real CodeLab</a>}
            <a className="btn" href={REPO_URL} target="_blank" rel="noreferrer">Source code</a>
            <a className="btn" href={`${REPO_URL}/blob/main/docs/LEARNING_JAVA.md`} target="_blank" rel="noreferrer">Learning guide</a>
          </div>
        </div>
      </section>
    </>
  );
}
