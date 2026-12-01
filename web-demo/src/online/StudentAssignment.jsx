// A student working on an assignment: instructions, examples, the editor, practice runs
// (in the browser, sample tests only) and submissions (graded on the server, all tests).
import { useEffect, useRef, useState } from 'react';
import { supabase } from '../lib/supabase.js';
import { callApi, q, useLoad } from '../lib/db.js';
import { formatDate, relative, STATUS_LABELS } from '../lib/format.js';
import { grade } from '../lib/grade.js';
import { toGradable } from '../lib/gradable.js';
import { load, save } from '../lib/storage.js';
import CodeEditor from '../components/CodeEditor.jsx';
import { TestResult } from '../components/Results.jsx';
import { ErrorBox, useMe } from './ui.jsx';
import SubmissionResults from './SubmissionResults.jsx';

function DeadlineNotice({ assignment }) {
  if (!assignment.deadline) return null;
  const passed = new Date(assignment.deadline).getTime() < Date.now();
  if (!passed) return <p className="subtitle">Due {formatDate(assignment.deadline)} ({relative(assignment.deadline)})</p>;
  return (
    <div className="alert alert-warn">
      The deadline ({formatDate(assignment.deadline)}) has passed.{' '}
      {assignment.allow_late
        ? 'You can still submit, but your submission will be marked late.'
        : 'Submissions are closed. You can still run the sample tests to practise.'}
    </div>
  );
}

export default function StudentAssignment({ assignment, samples }) {
  const { profile } = useMe();
  const draftKey = `draft:${profile.id}:${assignment.id}`;
  const history = useLoad(() => q(supabase.from('submissions')
    .select('id, code, status, score, max_score, tests_passed, tests_total, late, submitted_at, message, results')
    .eq('assignment_id', assignment.id).eq('student_id', profile.id).order('submitted_at', { ascending: false })), [assignment.id, profile.id]);
  const totals = useLoad(async () => (await q(supabase.rpc('assignment_totals', { p_course: assignment.course_id })))
    .find((t) => t.assignment_id === assignment.id), [assignment.id]);

  const [code, setCode] = useState(() => load(draftKey, null) ?? assignment.starter_code);
  const [practice, setPractice] = useState(null); // { results, outcome } of a sample-test run
  const [submitted, setSubmitted] = useState(null); // the submission just graded
  const [busy, setBusy] = useState(null); // 'practice' | 'submit' | null
  const [slow, setSlow] = useState(false);
  const [error, setError] = useState(null);

  // Without a draft in this browser, continue from the latest submission (for example on another computer).
  const restored = useRef(false);
  useEffect(() => {
    if (restored.current || !history.data) return;
    restored.current = true;
    if (load(draftKey, null) === null && history.data[0]) setCode(history.data[0].code);
  }, [history.data, draftKey]);

  useEffect(() => {
    setSlow(false);
    if (!busy) return undefined;
    const timer = setTimeout(() => setSlow(true), 6000);
    return () => clearTimeout(timer);
  }, [busy]);

  const closed = assignment.deadline && !assignment.allow_late && new Date(assignment.deadline).getTime() < Date.now();

  function changeCode(next) {
    setCode(next);
    save(draftKey, next);
  }

  function showResults() {
    setTimeout(() => document.getElementById('results')?.scrollIntoView({ behavior: 'smooth', block: 'start' }), 50);
  }

  async function runSamples() {
    if (busy) return;
    setBusy('practice');
    setError(null);
    setSubmitted(null);
    setPractice({ results: samples.map(() => null) });
    showResults();
    const outcome = await grade(toGradable(assignment, samples), code, { samplesOnly: true });
    setPractice({ results: outcome.results.length ? outcome.results : samples.map(() => null), outcome });
    setBusy(null);
  }

  async function submit() {
    if (busy) return;
    if (!window.confirm('Submit this code for grading? Your latest submission is the one your lecturer sees.')) return;
    setBusy('submit');
    setError(null);
    setPractice(null);
    setSubmitted(null);
    showResults();
    try {
      const { submission } = await callApi('/api/submit', { assignmentId: assignment.id, code });
      setSubmitted(submission);
      history.reload();
    } catch (failure) {
      setError(failure.message);
    } finally {
      setBusy(null);
    }
  }

  function reset() {
    if (window.confirm('Replace your code with the starter code?')) {
      changeCode(assignment.starter_code);
      setPractice(null);
    }
  }

  const practiceOutcome = practice?.outcome;
  const passedCount = practice ? practice.results.filter((r) => r?.verdict === 'PASSED').length : 0;
  const total = totals.data;

  return (
    <>
      <a className="back" href={`#/course/${assignment.course_id}`}>← {assignment.courses.code}: {assignment.courses.title}</a>
      <div className="page-header">
        <div>
          <h1>{assignment.title}</h1>
          <p className="subtitle">{total ? `${total.max_score} marks · ${total.tests_total} tests (${samples.length} shown as examples)` : ' '}</p>
        </div>
      </div>
      <DeadlineNotice assignment={assignment} />

      <div className="grid grid-2">
        <section className="card">
          <h2>Instructions</h2>
          <div className="instructions">{assignment.instructions || <span className="muted">No instructions.</span>}</div>
        </section>
        <section className="card">
          <h2>Examples</h2>
          <p className="small muted">Your program reads the input (for example with <span className="mono">Scanner</span>) and
            must print exactly the expected output. More hidden tests run when you submit.</p>
          {samples.length === 0 && <p className="small muted">This assignment has no example tests.</p>}
          {samples.map((t) => (
            <div key={t.id} style={{ marginTop: 12 }}>
              <h3>{t.name}</h3>
              <div className="io-grid">
                <div><span className="label">Input</span><pre className="light">{t.input}</pre></div>
                <div><span className="label">Expected output</span><pre className="light">{t.expected_output}</pre></div>
              </div>
            </div>
          ))}
        </section>
      </div>

      <section className="card">
        <h2>Your code</h2>
        <CodeEditor value={code} onChange={changeCode} onRun={runSamples} label={`Java code for ${assignment.title}`} />
        <div className="editor-bar">
          <div className="actions">
            <button className="btn" type="button" disabled={Boolean(busy) || samples.length === 0} onClick={runSamples}>Run sample tests</button>
            <button className="btn btn-primary" type="button" disabled={Boolean(busy) || closed} onClick={submit}>Submit for grading</button>
            <button className="btn" type="button" disabled={Boolean(busy)} onClick={reset}>Reset code</button>
          </div>
          <span className="small muted"><span className="kbd">Ctrl</span>+<span className="kbd">Enter</span> runs the samples · your code is saved in this browser</span>
        </div>
      </section>

      {(busy || practice || submitted || error) && (
        <section className="card" id="results">
          {busy && (
            <p className="muted small" role="status"><span className="spinner" aria-hidden="true" />{' '}
              {busy === 'submit' ? 'Grading your submission against every test. This takes a few seconds.' : 'Running the sample tests...'}
            </p>
          )}
          {busy && slow && <p className="small">Still running... If your code has a loop, check that it can end. A program that never stops is cut off after about 20 seconds.</p>}
          <ErrorBox error={error} />
          {submitted && <SubmissionResults submission={submitted} />}
          {practice && (
            <>
              <div className="card-header">
                <h2>Sample tests</h2>
                {practiceOutcome?.status === 'COMPLETED' && (
                  <span className={`badge ${passedCount === samples.length ? 'badge-ok' : 'badge-bad'}`}>{passedCount} of {samples.length} passed</span>
                )}
              </div>
              {practiceOutcome?.status === 'COMPILE_ERROR' && (
                <>
                  <p><strong>Your code did not compile.</strong> Fix the errors below and try again. The line numbers match the editor.</p>
                  <pre className="dark wrap">{practiceOutcome.message}</pre>
                </>
              )}
              {practiceOutcome?.status === 'SERVICE_ERROR' && <div className="alert alert-error">{practiceOutcome.message}</div>}
              {practiceOutcome?.status !== 'COMPILE_ERROR' && practiceOutcome?.status !== 'SERVICE_ERROR' && (
                <div className="results">
                  {samples.map((test, i) => (
                    <TestResult key={test.id} index={i} test={{ ...test, expected: test.expected_output }} result={practice.results[i]} />
                  ))}
                </div>
              )}
              {practiceOutcome?.status === 'COMPLETED' && (
                <p className="small muted" style={{ marginTop: 12 }}>Practice runs are not saved. When you are happy, press <strong>Submit for grading</strong>.</p>
              )}
            </>
          )}
        </section>
      )}

      <section className="card">
        <h2>Your submissions</h2>
        <ErrorBox error={history.error} onRetry={history.reload} />
        {history.data?.length === 0 && <p className="muted">You have not submitted yet.</p>}
        {history.data?.length > 0 && (
          <div className="table-wrap">
            <table className="data">
              <thead><tr><th>Submitted</th><th>Result</th><th>Tests passed</th><th /></tr></thead>
              <tbody>
                {history.data.map((s, i) => (
                  <tr key={s.id}>
                    <td className="small">{formatDate(s.submitted_at)} {i === 0 && <span className="badge badge-info">Latest</span>} {s.late && <span className="badge badge-warn">Late</span>}</td>
                    <td>{s.status === 'COMPLETED' ? <strong>{s.score} / {s.max_score}</strong> : <span className="badge badge-bad">{STATUS_LABELS[s.status]}</span>}</td>
                    <td className="small">{s.status === 'COMPLETED' ? `${s.tests_passed}/${s.tests_total}` : ''}</td>
                    <td className="right"><a className="btn btn-small" href={`#/submission/${s.id}`}>View</a></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </>
  );
}
