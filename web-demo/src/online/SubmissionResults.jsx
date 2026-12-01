// The outcome of a saved submission: score, compile errors, or each test's result.
import { TestResult } from '../components/Results.jsx';
import { formatDate, STATUS_LABELS } from '../lib/format.js';

export default function SubmissionResults({ submission }) {
  const s = submission;
  const allPassed = s.tests_passed === s.tests_total;
  return (
    <>
      <div className="card-header">
        <div>
          <h2>Submission</h2>
          <p className="muted small">
            {formatDate(s.submitted_at)}
            {s.late && <> · <span className="badge badge-warn">Late</span></>}
          </p>
        </div>
        {s.status === 'COMPLETED' && (
          <div className="actions">
            <span className="score-big">{s.score}<small> / {s.max_score} marks</small></span>
            <span className={`badge ${allPassed ? 'badge-ok' : 'badge-bad'}`}>
              {allPassed ? 'All tests passed' : `${s.tests_total - s.tests_passed} test(s) failed`}
            </span>
          </div>
        )}
        {s.status !== 'COMPLETED' && <span className={`badge ${s.status === 'GRADING' ? 'badge-info' : 'badge-bad'}`}>{STATUS_LABELS[s.status]}</span>}
      </div>
      {s.status === 'COMPILE_ERROR' && (
        <>
          <p><strong>The code did not compile</strong>, so it scored 0. The line numbers match the editor.</p>
          <pre className="dark wrap">{s.message}</pre>
        </>
      )}
      {s.status === 'SERVICE_ERROR' && <div className="alert alert-error">{s.message || 'Grading failed. Please submit again.'}</div>}
      {s.status === 'GRADING' && <p className="muted"><span className="spinner" aria-hidden="true" /> This submission is still being graded.</p>}
      {s.status === 'COMPLETED' && (
        <div className="results">
          {s.results.map((entry, i) => <TestResult key={`${i}-${entry.name}`} index={i} test={entry} result={entry} />)}
        </div>
      )}
    </>
  );
}
