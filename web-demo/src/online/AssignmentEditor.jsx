// Creating or editing an assignment: the text, the starter code, the rules and the tests.
// "Check with a model answer" runs the unsaved tests in the browser, so mistakes in a test
// (a missing space in an expected output, say) are caught before any student sees them.
import { useState } from 'react';
import { supabase } from '../lib/supabase.js';
import { q } from '../lib/db.js';
import { fromLocalInput, toLocalInput } from '../lib/format.js';
import { grade } from '../lib/grade.js';
import { toGradable } from '../lib/gradable.js';
import { go } from '../lib/router.js';
import { load, save } from '../lib/storage.js';
import CodeEditor from '../components/CodeEditor.jsx';
import { TestResult } from '../components/Results.jsx';
import { ErrorBox, Field } from './ui.jsx';

const STARTER = `import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        // Write your solution here
    }
}
`;

let nextKey = 1;
const blankTest = (number, hidden) => ({ key: nextKey++, name: hidden ? `Hidden test ${number}` : `Example ${number}`, input: '', expected_output: '', points: 1, hidden });

export default function AssignmentEditor({ courseId, assignment = null, tests = [], onSaved }) {
  const [fields, setFields] = useState(() => ({
    title: assignment?.title ?? '',
    instructions: assignment?.instructions ?? '',
    starter_code: assignment?.starter_code ?? STARTER,
    deadline: toLocalInput(assignment?.deadline),
    allow_late: assignment?.allow_late ?? false,
    time_limit: (assignment?.time_limit_ms ?? 2000) / 1000,
    comparison_mode: assignment?.comparison_mode ?? 'IGNORE_TRAILING_SPACES',
    published: assignment?.published ?? false,
  }));
  const [rows, setRows] = useState(() => (tests.length
    ? tests.map((t) => ({ key: nextKey++, name: t.name, input: t.input, expected_output: t.expected_output, points: t.points, hidden: t.hidden }))
    : [blankTest(1, false), blankTest(1, true)]));
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const [saved, setSaved] = useState(false);
  const modelKey = `model:${assignment?.id ?? `new-${courseId}`}`;
  const [model, setModel] = useState(() => load(modelKey, assignment?.starter_code ?? STARTER));
  const [check, setCheck] = useState(null); // { running } or the grade() outcome

  const set = (key) => (e) => setFields({ ...fields, [key]: e.target.type === 'checkbox' ? e.target.checked : e.target.value });
  const setRow = (key, change) => setRows(rows.map((r) => (r.key === key ? { ...r, ...change } : r)));
  const maxScore = rows.reduce((sum, r) => sum + (Number(r.points) || 0), 0);

  function validate() {
    if (!fields.title.trim()) return 'Please give the assignment a title.';
    const seconds = Number(fields.time_limit);
    if (!(seconds >= 0.5 && seconds <= 5)) return 'The time limit must be between 0.5 and 5 seconds.';
    if (rows.some((r) => !(Number.isInteger(Number(r.points)) && Number(r.points) >= 0))) return 'Points must be whole numbers, 0 or more.';
    if (fields.published && rows.length === 0) return 'Add at least one test before publishing.';
    if (fields.published && !rows.some((r) => !r.hidden)) return 'Add at least one example (not hidden) test, so students can try their code before submitting.';
    return null;
  }

  async function submit(event) {
    event.preventDefault();
    setSaved(false);
    const problem = validate();
    if (problem) {
      setError(problem);
      return;
    }
    setBusy(true);
    setError(null);
    try {
      const id = await q(supabase.rpc('save_assignment', {
        p_course: courseId,
        p_assignment: assignment?.id ?? null,
        p_fields: {
          title: fields.title.trim(),
          instructions: fields.instructions,
          starter_code: fields.starter_code,
          deadline: fromLocalInput(fields.deadline),
          allow_late: fields.allow_late,
          time_limit_ms: Math.round(Number(fields.time_limit) * 1000),
          comparison_mode: fields.comparison_mode,
          published: fields.published,
        },
        p_tests: rows.map((r) => ({ name: r.name, input: r.input, expected_output: r.expected_output, points: Number(r.points), hidden: r.hidden })),
      }));
      if (!assignment) {
        save(`model:${id}`, model);
        go(`/assignment/${id}/edit`);
        return;
      }
      setSaved(true);
      onSaved?.();
    } catch (failure) {
      setError(failure.message);
    } finally {
      setBusy(false);
    }
  }

  async function remove() {
    if (!window.confirm(`Delete "${assignment.title}" and all its submissions? This cannot be undone.`)) return;
    try {
      await q(supabase.from('assignments').delete().eq('id', assignment.id));
      go(`/course/${courseId}`);
    } catch (failure) {
      setError(failure.message);
    }
  }

  async function checkModel() {
    setCheck({ running: true });
    const gradable = toGradable(
      { time_limit_ms: Math.round(Number(fields.time_limit) * 1000) || 2000, comparison_mode: fields.comparison_mode },
      rows.map((r) => ({ ...r, points: Number(r.points) || 0 })),
    );
    setCheck(await grade(gradable, model));
  }

  return (
    <form onSubmit={submit}>
      {!assignment && (
        <>
          <a className="back" href={`#/course/${courseId}`}>← Course</a>
          <div className="page-header"><h1>New assignment</h1></div>
        </>
      )}

      <section className="card form">
        <h2>The assignment</h2>
        <Field label="Title"><input type="text" required maxLength={120} value={fields.title} onChange={set('title')} /></Field>
        <Field label="Instructions" hint="What the program must do, what it reads and what it prints. Plain text; line breaks are kept.">
          <textarea rows={8} maxLength={20000} value={fields.instructions} onChange={set('instructions')} />
        </Field>
        <div>
          <span className="field-label">Starter code</span>
          <span className="field-hint">What students see in the editor at first. The copy check ignores it.</span>
          <CodeEditor value={fields.starter_code} onChange={(value) => setFields((f) => ({ ...f, starter_code: value }))} label="Starter code" />
        </div>
      </section>

      <section className="card form">
        <h2>Rules</h2>
        <div className="form-row">
          <Field label="Deadline" hint="Leave empty for no deadline.">
            <input type="datetime-local" value={fields.deadline} onChange={set('deadline')} />
          </Field>
          <Field label="Time limit per test (seconds)" hint="Between 0.5 and 5.">
            <input type="number" min="0.5" max="5" step="0.5" required value={fields.time_limit} onChange={set('time_limit')} />
          </Field>
          <Field label="Compare output">
            <select value={fields.comparison_mode} onChange={set('comparison_mode')}>
              <option value="IGNORE_TRAILING_SPACES">Ignore trailing spaces and blank lines at the end (recommended)</option>
              <option value="EXACT">Exact: every character must match</option>
              <option value="IGNORE_ALL_SPACING">Ignore all spacing</option>
            </select>
          </Field>
        </div>
        <label className="check"><input type="checkbox" checked={fields.allow_late} onChange={set('allow_late')} /> Accept late submissions (they are marked late)</label>
        <label className="check"><input type="checkbox" checked={fields.published} onChange={set('published')} /> <strong>Published</strong>: students can see and submit it</label>
      </section>

      <section className="card">
        <div className="card-header">
          <h2>Tests ({rows.length} · {maxScore} marks)</h2>
          <div className="actions">
            <button type="button" className="btn btn-small" onClick={() => setRows([...rows, blankTest(rows.filter((r) => !r.hidden).length + 1, false)])}>Add example test</button>
            <button type="button" className="btn btn-small" onClick={() => setRows([...rows, blankTest(rows.filter((r) => r.hidden).length + 1, true)])}>Add hidden test</button>
          </div>
        </div>
        <p className="small muted">Each test gives the program some input and checks what it prints. Students see example tests;
          hidden tests only run when they submit, and their answers are never shown.</p>
        {assignment && <p className="small alert alert-info">Changed a test after students submitted? Save, then press <strong>Re-grade everyone</strong> in the gradebook.</p>}
        <div className="test-list">
          {rows.map((row, i) => (
            <fieldset key={row.key} className={`test-editor ${row.hidden ? 'hidden-test' : ''}`}>
              <legend>Test {i + 1}</legend>
              <div className="form-row">
                <Field label="Name"><input type="text" maxLength={80} value={row.name} onChange={(e) => setRow(row.key, { name: e.target.value })} /></Field>
                <Field label="Points"><input type="number" min="0" max="1000" step="1" value={row.points} onChange={(e) => setRow(row.key, { points: e.target.value })} /></Field>
              </div>
              <div className="form-row">
                <Field label="Input"><textarea className="mono" rows={4} value={row.input} onChange={(e) => setRow(row.key, { input: e.target.value })} /></Field>
                <Field label="Expected output"><textarea className="mono" rows={4} value={row.expected_output} onChange={(e) => setRow(row.key, { expected_output: e.target.value })} /></Field>
              </div>
              <div className="actions">
                <label className="check"><input type="checkbox" checked={row.hidden} onChange={(e) => setRow(row.key, { hidden: e.target.checked })} /> Hidden</label>
                <button type="button" className="btn btn-small" disabled={i === 0} onClick={() => setRows([...rows.slice(0, i - 1), row, rows[i - 1], ...rows.slice(i + 1)])}>Move up</button>
                <button type="button" className="btn btn-small" onClick={() => setRows(rows.filter((r) => r.key !== row.key))}>Remove</button>
              </div>
            </fieldset>
          ))}
        </div>
      </section>

      <section className="card">
        <h2>Check with a model answer</h2>
        <p className="small muted">Paste a correct solution and run every test against it, hidden ones included. If a test fails here,
          the test itself is probably wrong. Nothing is saved or shown to students.</p>
        <CodeEditor value={model} onChange={(value) => { setModel(value); save(modelKey, value); }} onRun={checkModel} label="Model answer" />
        <div className="editor-bar">
          <button type="button" className="btn" disabled={check?.running || rows.length === 0} onClick={checkModel}>
            {check?.running ? 'Running every test...' : 'Run all tests on the model answer'}
          </button>
        </div>
        {check && !check.running && (
          <div style={{ marginTop: 16 }}>
            {check.status === 'COMPILE_ERROR' && <pre className="dark wrap">{check.message}</pre>}
            {check.status === 'SERVICE_ERROR' && <div className="alert alert-error">{check.message}</div>}
            {check.status === 'COMPLETED' && (
              <>
                <p><strong>{check.score} / {check.maxScore} marks.</strong>{' '}
                  {check.score === check.maxScore ? 'Every test passes: the tests look right.' : 'Some tests fail: check their expected output.'}</p>
                <div className="results">
                  {check.results.map((r, i) => <TestResult key={i} index={i} test={r.test} result={r} reveal />)}
                </div>
              </>
            )}
          </div>
        )}
      </section>

      <div className="card sticky-bar">
        <ErrorBox error={error} />
        {saved && <div className="alert alert-info" role="status">Saved.</div>}
        <div className="actions">
          <button type="submit" className="btn btn-primary" disabled={busy}>{busy ? 'Saving...' : assignment ? 'Save changes' : 'Create assignment'}</button>
          {assignment && <button type="button" className="btn btn-danger" onClick={remove}>Delete assignment</button>}
        </div>
      </div>
    </form>
  );
}
