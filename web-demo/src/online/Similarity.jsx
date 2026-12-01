// The copy check: compares the latest submission of every student, pair by pair, in the
// lecturer's browser (see ../lib/similarity.js), and shows suspicious pairs side by side.
import { supabase } from '../lib/supabase.js';
import { q, useLoad } from '../lib/db.js';
import { analyze } from '../lib/similarity.js';
import CodeColumn, { blockFinder } from '../components/CodeColumn.jsx';
import { ErrorBox, Loading } from './ui.jsx';

/** Pairs below this share are not listed: some overlap between short programs is normal. */
const SHOW_FROM = 0.3;

async function loadClass(assignment) {
  const [submissions, enrollments] = await Promise.all([
    q(supabase.from('submissions').select('student_id, code').eq('assignment_id', assignment.id)
      .in('status', ['COMPLETED', 'COMPILE_ERROR']).order('submitted_at', { ascending: false })),
    q(supabase.from('enrollments').select('profiles(id, full_name, matric_number)').eq('course_id', assignment.course_id)),
  ]);
  const people = new Map(enrollments.filter((e) => e.profiles).map((e) => [e.profiles.id, e.profiles]));
  const latest = new Map();
  for (const s of submissions) if (!latest.has(s.student_id) && people.has(s.student_id)) latest.set(s.student_id, s.code);
  const report = analyze([...latest].map(([id, code]) => ({ id, code })), assignment.starter_code);
  return { report, people, code: latest };
}

function Person({ person }) {
  return <>{person?.full_name ?? 'Unknown'}<br /><span className="small muted mono">{person?.matric_number}</span></>;
}

export function Similarity({ assignment }) {
  const { data, error, loading, reload } = useLoad(() => loadClass(assignment), [assignment.id]);
  if (loading && !data) return <Loading text="Comparing every pair of submissions..." />;
  if (error) return <ErrorBox error={error} onRetry={reload} />;
  const { report, people } = data;
  const pairs = report.matches.filter((m) => m.score >= SHOW_FROM);
  const nameOf = (id) => people.get(id)?.full_name ?? 'Unknown';

  return (
    <section className="card">
      <h2>Similarity check</h2>
      <p className="small muted">Compared the latest submission of {report.programCount} student{report.programCount === 1 ? '' : 's'}, pair by pair.
        CodeLab ignores the starter code and code most of the class shares, and sees through renamed variables, changed
        comments and reformatting. A high score is a reason to look closer, not proof of copying.</p>
      {report.identicalGroups.length > 0 && (
        <div className="alert alert-warn">
          <strong>Identical submissions:</strong>{' '}
          {report.identicalGroups.map((group) => group.map(nameOf).join(' and ')).join('; ')}
          {' '}(the same once names, text, spacing and comments are ignored).
        </div>
      )}
      {report.programCount < 2 && <p className="muted">The check needs at least two submissions.</p>}
      {report.programCount >= 2 && pairs.length === 0 && <p>No pair of submissions shares a worrying amount of code.</p>}
      {pairs.length > 0 && (
        <div className="table-wrap">
          <table className="data">
            <thead><tr><th>Student</th><th>Student</th><th>Shared code</th><th>Level</th><th /></tr></thead>
            <tbody>
              {pairs.map((pair) => (
                <tr key={`${pair.first}-${pair.second}`}>
                  <td><Person person={people.get(pair.first)} /></td>
                  <td><Person person={people.get(pair.second)} /></td>
                  <td>
                    <div className="meter">
                      <span className="bar-track"><span className={`bar-fill ${pair.level}`} style={{ width: `${pair.percent}%` }} /></span>
                      <strong>{pair.percent}%</strong>
                    </div>
                  </td>
                  <td><span className={`badge ${pair.level === 'HIGH' ? 'badge-bad' : pair.level === 'MEDIUM' ? 'badge-warn' : ''}`}>
                    {{ HIGH: 'High', MEDIUM: 'Medium', LOW: 'Low' }[pair.level]}</span></td>
                  <td className="right"><a className="btn btn-small" href={`#/assignment/${assignment.id}/compare/${pair.first}/${pair.second}`}>Compare</a></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}

export function ComparePair({ assignment, first, second }) {
  const { data, error, loading, reload } = useLoad(() => loadClass(assignment), [assignment.id]);
  if (loading && !data) return <Loading />;
  if (error) return <ErrorBox error={error} onRetry={reload} />;
  const detail = data.report.detail(first, second);
  if (!detail) return <p>That comparison is not available. <a href={`#/assignment/${assignment.id}/copies`}>Back to the copy check</a></p>;
  const [a, b] = [data.people.get(first), data.people.get(second)];

  return (
    <>
      <a className="back" href={`#/assignment/${assignment.id}/copies`}>← Copy check</a>
      <p className="muted">Matching colours mark code that is the same apart from names, text, spacing and comments.</p>
      <div className="stats">
        <div className="stat"><div className="stat-value">{Math.round(detail.match.firstShare * 100)}%</div><div className="stat-label">of {a?.full_name}&rsquo;s code also appears in the other</div></div>
        <div className="stat"><div className="stat-value">{Math.round(detail.match.secondShare * 100)}%</div><div className="stat-label">of {b?.full_name}&rsquo;s code also appears in the other</div></div>
        <div className="stat"><div className="stat-value">{detail.blocks.length}</div><div className="stat-label">shared region{detail.blocks.length === 1 ? '' : 's'}</div></div>
      </div>
      <div className="grid grid-2">
        <CodeColumn name={a?.full_name} detail={a?.matric_number} code={data.code.get(first)} blockFor={blockFinder(detail.blocks, 'first')} />
        <CodeColumn name={b?.full_name} detail={b?.matric_number} code={data.code.get(second)} blockFor={blockFinder(detail.blocks, 'second')} />
      </div>
    </>
  );
}
