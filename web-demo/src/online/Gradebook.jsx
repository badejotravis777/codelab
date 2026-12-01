// The lecturer's gradebook for one assignment: every enrolled student's latest submission,
// a score chart, CSV export for the school portal, and re-grading after a test changes.
import { useState } from 'react';
import { supabase } from '../lib/supabase.js';
import { callApi, q, useLoad } from '../lib/db.js';
import { download, formatDate, STATUS_LABELS, toCsv } from '../lib/format.js';
import ScoreBars from '../components/ScoreBars.jsx';
import { ErrorBox, Loading } from './ui.jsx';

const GRADED = new Set(['COMPLETED', 'COMPILE_ERROR']);
const percentOf = (s) => (s.max_score ? Math.round((100 * s.score) / s.max_score) : 0);

/** Each enrolled student with their latest graded submission (or latest attempt) and attempt count. */
export function gradebookRows(enrollments, submissions) {
  const byStudent = new Map();
  for (const s of submissions) { // newest first
    if (!byStudent.has(s.student_id)) byStudent.set(s.student_id, []);
    byStudent.get(s.student_id).push(s);
  }
  return enrollments
    .filter((e) => e.profiles)
    .map((e) => {
      const attempts = byStudent.get(e.profiles.id) ?? [];
      return { student: e.profiles, latest: attempts.find((s) => GRADED.has(s.status)) ?? attempts[0] ?? null, attempts: attempts.length };
    })
    .sort((a, b) => (a.student.matric_number ?? '').localeCompare(b.student.matric_number ?? '') || a.student.full_name.localeCompare(b.student.full_name));
}

export default function Gradebook({ assignment, tests, teaching }) {
  const maxScore = tests.reduce((sum, t) => sum + t.points, 0);
  const [progress, setProgress] = useState(null); // { done, total, failed } while re-grading
  const [error, setError] = useState(null);
  const { data, error: loadError, loading, reload } = useLoad(async () => {
    const [enrollments, submissions] = await Promise.all([
      q(supabase.from('enrollments').select('profiles(id, full_name, matric_number)').eq('course_id', assignment.course_id)),
      q(supabase.from('submissions').select('id, student_id, status, score, max_score, tests_passed, tests_total, late, submitted_at')
        .eq('assignment_id', assignment.id).order('submitted_at', { ascending: false })),
    ]);
    return gradebookRows(enrollments, submissions);
  }, [assignment.id]);

  if (loading && !data) return <Loading />;
  if (loadError) return <ErrorBox error={loadError} onRetry={reload} />;

  const rows = data;
  const submitted = rows.filter((r) => r.latest && GRADED.has(r.latest.status));
  const average = submitted.length ? Math.round(submitted.reduce((sum, r) => sum + percentOf(r.latest), 0) / submitted.length) : 0;

  function exportCsv() {
    const lines = [['matric_number', 'full_name', 'score', 'max_score', 'percent', 'tests_passed', 'tests_total', 'status', 'submitted_at', 'late']];
    for (const { student, latest: s } of rows) {
      const graded = s && GRADED.has(s.status);
      lines.push([
        student.matric_number ?? '', student.full_name,
        graded ? s.score : 0, graded ? s.max_score : maxScore, graded ? percentOf(s) : 0,
        graded ? s.tests_passed : 0, graded ? s.tests_total : '',
        s ? STATUS_LABELS[s.status] : 'Not submitted',
        s ? new Date(s.submitted_at).toISOString().slice(0, 16).replace('T', ' ') : '',
        s?.late ? 'yes' : 'no',
      ]);
    }
    const name = `${assignment.courses.code}-${assignment.title}`.replace(/[^\w-]+/g, '_');
    download(`${name}-grades.csv`, toCsv(lines));
  }

  async function regradeAll() {
    const list = rows.filter((r) => r.latest && GRADED.has(r.latest.status)).map((r) => r.latest.id);
    if (!window.confirm(`Re-grade the latest submission of ${list.length} student(s) with the current tests? `
      + 'This takes a few seconds per student; keep this page open.')) return;
    setError(null);
    let failed = 0;
    for (let i = 0; i < list.length; i++) {
      setProgress({ done: i, total: list.length, failed });
      try {
        await callApi('/api/regrade', { submissionId: list[i] });
      } catch {
        failed++;
      }
    }
    setProgress(null);
    if (failed) setError(`${failed} submission(s) could not be re-graded. Press the button again to retry.`);
    reload();
  }

  return (
    <>
      <div className="stats">
        <div className="stat"><div className="stat-value">{rows.length}</div><div className="stat-label">Students</div></div>
        <div className="stat"><div className="stat-value">{submitted.length}</div><div className="stat-label">Submitted</div></div>
        <div className="stat"><div className="stat-value">{rows.length - submitted.length}</div><div className="stat-label">Not submitted</div></div>
        <div className="stat"><div className="stat-value">{average}%</div><div className="stat-label">Average score</div></div>
      </div>

      {submitted.length > 0 && (
        <section className="card">
          <h2>Score distribution</h2>
          <ScoreBars percents={submitted.map((r) => percentOf(r.latest))} />
        </section>
      )}

      <section className="card">
        <div className="card-header">
          <h2>Gradebook</h2>
          <div className="actions">
            <button type="button" className="btn btn-small" onClick={exportCsv} disabled={rows.length === 0}>Download CSV</button>
            {teaching && (
              <button type="button" className="btn btn-small" onClick={regradeAll} disabled={Boolean(progress) || submitted.length === 0}>
                {progress ? `Re-grading ${progress.done + 1} of ${progress.total}...` : 'Re-grade everyone'}
              </button>
            )}
          </div>
        </div>
        <p className="small muted">Each student&rsquo;s latest submission counts. The CSV opens in Excel and can be copied into the school portal.</p>
        <ErrorBox error={error} />
        {rows.length === 0 && <p className="muted">No students have joined this course yet.</p>}
        {rows.length > 0 && (
          <div className="table-wrap">
            <table className="data">
              <thead><tr><th>Matric number</th><th>Name</th><th>Score</th><th>Tests</th><th>Submitted</th><th>Attempts</th><th /></tr></thead>
              <tbody>
                {rows.map(({ student, latest: s, attempts }) => (
                  <tr key={student.id}>
                    <td className="mono">{student.matric_number}</td>
                    <td>{student.full_name}</td>
                    <td>
                      {!s && <span className="badge">Not submitted</span>}
                      {s?.status === 'COMPLETED' && <><strong>{s.score} / {s.max_score}</strong> <span className="small muted">({percentOf(s)}%)</span></>}
                      {s && s.status !== 'COMPLETED' && <span className="badge badge-bad">{STATUS_LABELS[s.status]}</span>}
                      {s?.late && <> <span className="badge badge-warn">Late</span></>}
                    </td>
                    <td className="small">{s?.status === 'COMPLETED' ? `${s.tests_passed}/${s.tests_total}` : ''}</td>
                    <td className="small">{s ? formatDate(s.submitted_at) : ''}</td>
                    <td className="small">{attempts || ''}</td>
                    <td className="right">{s && <a className="btn btn-small" href={`#/submission/${s.id}`}>View</a>}</td>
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
