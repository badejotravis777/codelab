import { useEffect, useState } from 'react';
import CodeEditor from '../components/CodeEditor.jsx';
import { TestResult } from '../components/Results.jsx';
import { grade } from '../lib/grade.js';
import { load, save } from '../lib/storage.js';
import { demoHref } from '../lib/router.js';

export default function AssignmentPage({ assignment }) {
  const [code, setCode] = useState(() => load(`code:${assignment.id}`, assignment.starterCode));
  const [run, setRun] = useState(null); // { samplesOnly, tests, results, outcome }
  const busy = run !== null && run.outcome === undefined;
  const [slow, setSlow] = useState(false);
  useEffect(() => {
    // After a few seconds, explain the wait: usually a loop that never ends.
    setSlow(false);
    if (!busy) return undefined;
    const timer = setTimeout(() => setSlow(true), 6000);
    return () => clearTimeout(timer);
  }, [busy]);
  const samples = assignment.tests.filter((t) => !t.hidden);

  function changeCode(next) {
    setCode(next);
    save(`code:${assignment.id}`, next);
  }

  async function start(samplesOnly) {
    if (busy) return;
    const tests = samplesOnly ? samples : assignment.tests;
    const started = performance.now();
    setRun({ samplesOnly, tests, results: tests.map(() => null) });
    const outcome = await grade(assignment, code, { samplesOnly });
    outcome.seconds = ((performance.now() - started) / 1000).toFixed(1);
    setRun((current) => ({ ...current, results: outcome.results.length ? outcome.results : current.results, outcome }));
    if (!samplesOnly && outcome.status === 'COMPLETED') {
      save(`best:${assignment.id}`, Math.max(outcome.score, load(`best:${assignment.id}`, 0)));
    }
    document.getElementById('results')?.scrollIntoView({ behavior: 'smooth', block: 'start' });
  }

  function reset() {
    if (window.confirm('Replace your code with the starter code?')) {
      changeCode(assignment.starterCode);
      setRun(null);
    }
  }

  const outcome = run?.outcome;
  const passedCount = run ? run.results.filter((r) => r?.verdict === 'PASSED').length : 0;

  return (
    <>
      <a className="back" href={demoHref('/')}>← All assignments</a>
      <div className="page-header">
        <div>
          <h1>{assignment.title}</h1>
          <p className="subtitle">{assignment.maxScore} marks · {assignment.tests.length} tests ({samples.length} shown as examples)</p>
        </div>
      </div>

      <div className="grid grid-2">
        <section className="card">
          <h2>Instructions</h2>
          <div className="instructions">{assignment.instructions}</div>
        </section>
        <section className="card">
          <h2>Examples</h2>
          <p className="small muted">Your program reads the input (for example with <span className="mono">Scanner</span>) and
            must print exactly the expected output. More hidden tests run when you submit.</p>
          {samples.map((t) => (
            <div key={t.name} style={{ marginTop: 12 }}>
              <h3>{t.name}</h3>
              <div className="io-grid">
                <div><span className="label">Input</span><pre className="light">{t.input}</pre></div>
                <div><span className="label">Expected output</span><pre className="light">{t.expected}</pre></div>
              </div>
            </div>
          ))}
        </section>
      </div>

      <section className="card">
        <h2>Your code</h2>
        <CodeEditor value={code} onChange={changeCode} onRun={() => start(true)} label={`Java code for ${assignment.title}`} />
        <div className="editor-bar">
          <div className="actions">
            <button className="btn" type="button" disabled={busy} onClick={() => start(true)}>Run sample tests</button>
            <button className="btn btn-primary" type="button" disabled={busy} onClick={() => start(false)}>Submit (all tests)</button>
            <button className="btn" type="button" disabled={busy} onClick={reset}>Reset code</button>
          </div>
          <span className="small muted"><span className="kbd">Ctrl</span>+<span className="kbd">Enter</span> runs the samples · your code is saved in this browser</span>
        </div>
      </section>

      {run && (
        <section className="card" id="results">
          <div className="card-header">
            <div>
              <h2>{run.samplesOnly ? 'Sample tests' : 'Submission'}</h2>
              {busy && <p className="muted small"><span className="spinner" aria-hidden="true" /> Compiling and running your code on a free online server. This takes a few seconds.</p>}
              {busy && slow && <p className="small">Still running... If your code has a loop, check that it can end. A program that never stops is cut off after about 20 seconds.</p>}
            </div>
            {outcome?.status === 'COMPLETED' && (
              <div className="actions">
                {run.samplesOnly
                  ? <span className="score-big">{passedCount}<small> of {run.tests.length} passed</small></span>
                  : <span className="score-big">{outcome.score}<small> / {outcome.maxScore} marks</small></span>}
                <span className={`badge ${passedCount === run.tests.length ? 'badge-ok' : 'badge-bad'}`}>
                  {passedCount === run.tests.length ? 'All tests passed' : `${run.tests.length - passedCount} test(s) failed`}
                </span>
              </div>
            )}
          </div>

          {outcome?.status === 'COMPILE_ERROR' && (
            <>
              <p><strong>Your code did not compile.</strong> Fix the errors below and try again. The line numbers match the editor.</p>
              <pre className="dark wrap">{outcome.message}</pre>
            </>
          )}
          {outcome?.status === 'SERVICE_ERROR' && <div className="alert alert-error">{outcome.message}</div>}
          {outcome?.status !== 'COMPILE_ERROR' && outcome?.status !== 'SERVICE_ERROR' && (
            <div className="results">
              {run.tests.map((test, i) => <TestResult key={test.name} index={i} test={test} result={run.results[i]} />)}
            </div>
          )}
          {outcome?.status === 'COMPLETED' && (
            <p className="small muted" style={{ marginTop: 12 }}>
              Compiled and run by {outcome.runner} in {outcome.seconds} s.
              {!run.samplesOnly && ' In this demo the hidden tests are part of the page; in the full CodeLab they stay secret on the school\'s server.'}
            </p>
          )}
        </section>
      )}
    </>
  );
}
