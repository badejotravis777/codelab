// A course: its assignments, and for the lecturer the join code, the students and the settings.
import { useState } from 'react';
import { supabase } from '../lib/supabase.js';
import { callApi, q, useLoad } from '../lib/db.js';
import { formatDate, relative } from '../lib/format.js';
import { go } from '../lib/router.js';
import { ErrorBox, Field, Loading, NotFound, useMe } from './ui.jsx';
import demo from '../data/demo.json';
import { EXTRA_EXAMPLES } from '../data/examples.js';

const EXAMPLES = [...demo.assignments, ...EXTRA_EXAMPLES];

function deadlineText(assignment) {
  if (!assignment.deadline) return 'No deadline';
  const passed = new Date(assignment.deadline).getTime() < Date.now();
  return `${passed ? 'Closed' : 'Due'} ${formatDate(assignment.deadline)} (${relative(assignment.deadline)})`;
}

function StudentView({ data }) {
  const latest = new Map();
  for (const s of data.mine) if (!latest.has(s.assignment_id)) latest.set(s.assignment_id, s);
  return (
    <section className="card">
      <h2>Assignments</h2>
      {data.assignments.length === 0 && <p className="muted">Your lecturer has not published any assignments yet.</p>}
      <div className="grid grid-3">
        {data.assignments.map((a) => {
          const total = data.totals.get(a.id);
          const mine = latest.get(a.id);
          return (
            <a key={a.id} className="card assignment-card" href={`#/assignment/${a.id}`}>
              <span className="title">{a.title}</span>
              <span className="muted small">{deadlineText(a)}</span>
              <span className="small">
                {total ? `${total.max_score} marks` : ''}{' · '}
                {mine
                  ? <span className={`badge ${mine.status === 'COMPLETED' && mine.score === mine.max_score ? 'badge-ok' : ''}`}>
                      {mine.status === 'COMPLETED' ? `Submitted: ${mine.score}/${mine.max_score}` : 'Submitted'}
                    </span>
                  : <span className="badge badge-warn">Not submitted</span>}
              </span>
            </a>
          );
        })}
      </div>
    </section>
  );
}

function AddExample({ courseId }) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  async function add(example) {
    setBusy(true);
    setError(null);
    try {
      const id = await q(supabase.rpc('save_assignment', {
        p_course: courseId,
        p_assignment: null,
        p_fields: {
          title: example.title, instructions: example.instructions, starter_code: example.starterCode,
          time_limit_ms: example.timeLimitMs, comparison_mode: example.comparisonMode, published: false,
        },
        p_tests: example.tests.map((t) => ({ name: t.name, input: t.input, expected_output: t.expected, points: t.points, hidden: t.hidden })),
      }));
      go(`/assignment/${id}/edit`);
    } catch (failure) {
      setError(failure.message);
      setBusy(false);
    }
  }
  return (
    <details>
      <summary>Add a ready-made example assignment</summary>
      <p className="small muted" style={{ marginTop: 8 }}>A complete assignment with tests, saved as a draft so you can change it first.</p>
      <div className="actions">
        {EXAMPLES.map((example) => (
          <button key={example.id} type="button" className="btn btn-small" disabled={busy} onClick={() => add(example)}>{example.title}</button>
        ))}
      </div>
      <ErrorBox error={error} />
    </details>
  );
}

function Students({ courseId, students, reload }) {
  const [message, setMessage] = useState(null);
  const [error, setError] = useState(null);
  async function resetPassword(student) {
    if (!window.confirm(`Give ${student.full_name} a temporary password? Their current password will stop working.`)) return;
    setError(null);
    try {
      const { password } = await callApi('/api/reset-password', { userId: student.id });
      setMessage({ name: student.full_name, password });
    } catch (failure) {
      setError(failure.message);
    }
  }
  async function remove(student) {
    if (!window.confirm(`Remove ${student.full_name} from this course? Their submissions are kept.`)) return;
    setError(null);
    try {
      await q(supabase.from('enrollments').delete().eq('course_id', courseId).eq('student_id', student.id));
      reload();
    } catch (failure) {
      setError(failure.message);
    }
  }
  return (
    <section className="card">
      <h2>Students ({students.length})</h2>
      {message && (
        <div className="alert alert-warn" role="status">
          <p>Temporary password for <strong>{message.name}</strong>: <span className="mono big-code">{message.password}</span></p>
          <p className="small">Give it to them privately. They will choose a new password when they sign in.</p>
          <button type="button" className="btn btn-small" onClick={() => setMessage(null)}>Done</button>
        </div>
      )}
      <ErrorBox error={error} />
      {students.length === 0 && <p className="muted">No students yet. Share the join code above.</p>}
      {students.length > 0 && (
        <div className="table-wrap">
          <table className="data">
            <thead><tr><th>Matric number</th><th>Name</th><th>Email</th><th>Joined</th><th /></tr></thead>
            <tbody>
              {students.map((s) => (
                <tr key={s.id}>
                  <td className="mono">{s.matric_number}</td>
                  <td>{s.full_name}</td>
                  <td className="small">{s.email}</td>
                  <td className="small muted">{formatDate(s.joined_at)}</td>
                  <td className="right">
                    <div className="actions" style={{ justifyContent: 'flex-end' }}>
                      <button type="button" className="btn btn-small" onClick={() => resetPassword(s)}>Reset password</button>
                      <button type="button" className="btn btn-small" onClick={() => remove(s)}>Remove</button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}

function CourseSettings({ course, reload }) {
  const [form, setForm] = useState({ code: course.code, title: course.title, session: course.session });
  const [error, setError] = useState(null);
  const [saved, setSaved] = useState(false);
  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value });
  async function save(event) {
    event.preventDefault();
    setError(null);
    setSaved(false);
    try {
      await q(supabase.from('courses').update({ code: form.code.trim(), title: form.title.trim(), session: form.session.trim() }).eq('id', course.id));
      setSaved(true);
      reload();
    } catch (failure) {
      setError(failure.message);
    }
  }
  async function remove() {
    const typed = window.prompt(`This deletes ${course.code} with all its assignments and submissions, for good. Type the course code to confirm:`);
    if (typed === null) return;
    if (typed.trim() !== course.code) {
      setError('The course code did not match, so nothing was deleted.');
      return;
    }
    try {
      await q(supabase.from('courses').delete().eq('id', course.id));
      go('/');
    } catch (failure) {
      setError(failure.message);
    }
  }
  return (
    <section className="card">
      <h2>Course details</h2>
      <form onSubmit={save} className="form">
        <div className="form-row">
          <Field label="Course code"><input type="text" required maxLength={20} value={form.code} onChange={set('code')} /></Field>
          <Field label="Session"><input type="text" maxLength={20} value={form.session} onChange={set('session')} /></Field>
        </div>
        <Field label="Course title"><input type="text" required maxLength={120} value={form.title} onChange={set('title')} /></Field>
        <ErrorBox error={error} />
        {saved && <div className="alert alert-info" role="status">Saved.</div>}
        <div className="actions">
          <button className="btn btn-primary" type="submit">Save</button>
          <button className="btn btn-danger" type="button" onClick={remove}>Delete course</button>
        </div>
      </form>
    </section>
  );
}

function LecturerView({ data, reload }) {
  const { course } = data;
  const [code, setCode] = useState(course.join_code);
  const [copied, setCopied] = useState(false);
  async function newCode() {
    if (!window.confirm('Make a new join code? The old one stops working; students who already joined stay in the course.')) return;
    setCode(await q(supabase.rpc('new_course_join_code', { p_course: course.id })));
  }
  async function copy() {
    try {
      await navigator.clipboard.writeText(code);
      setCopied(true);
      setTimeout(() => setCopied(false), 2000);
    } catch {
      // Copying is not allowed here; the code is on screen anyway.
    }
  }
  return (
    <>
      <section className="card join-card">
        <div>
          <span className="label">Join code</span>
          <span className="join-code mono">{code}</span>
        </div>
        <p className="small">Students create a CodeLab account, then enter this code on their home page to join {course.code}.</p>
        <div className="actions">
          <button type="button" className="btn btn-small" onClick={copy}>{copied ? 'Copied' : 'Copy'}</button>
          <button type="button" className="btn btn-small" onClick={newCode}>New code</button>
        </div>
      </section>

      <section className="card">
        <div className="card-header">
          <h2>Assignments</h2>
          <a className="btn btn-primary" href={`#/course/${course.id}/new`}>New assignment</a>
        </div>
        {data.assignments.length === 0 && <p className="muted">No assignments yet.</p>}
        {data.assignments.length > 0 && (
          <div className="table-wrap">
            <table className="data">
              <thead><tr><th>Assignment</th><th>Status</th><th>Deadline</th><th>Tests</th><th /></tr></thead>
              <tbody>
                {data.assignments.map((a) => {
                  const total = data.totals.get(a.id);
                  return (
                    <tr key={a.id}>
                      <td><a href={`#/assignment/${a.id}`}><strong>{a.title}</strong></a></td>
                      <td>{a.published ? <span className="badge badge-ok">Published</span> : <span className="badge">Draft</span>}</td>
                      <td className="small">{a.deadline ? formatDate(a.deadline) : <span className="muted">None</span>}</td>
                      <td className="small">{total ? `${total.tests_total} tests · ${total.max_score} marks` : ''}</td>
                      <td className="right">
                        <div className="actions" style={{ justifyContent: 'flex-end' }}>
                          <a className="btn btn-small" href={`#/assignment/${a.id}`}>Gradebook</a>
                          <a className="btn btn-small" href={`#/assignment/${a.id}/edit`}>Edit</a>
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
        <AddExample courseId={course.id} />
      </section>

      <Students courseId={course.id} students={data.students} reload={reload} />
      <CourseSettings course={course} reload={reload} />
    </>
  );
}

export default function CoursePage({ courseId }) {
  const { profile } = useMe();
  const { data, error, loading, reload } = useLoad(async () => {
    const course = await q(supabase.from('courses').select('*, lecturer:profiles!lecturer_id(full_name)').eq('id', courseId).maybeSingle());
    if (!course) return { course: null };
    const teaching = course.lecturer_id === profile.id;
    const [assignments, totals] = await Promise.all([
      q(supabase.from('assignments').select('*').eq('course_id', courseId).order('created_at')),
      q(supabase.rpc('assignment_totals', { p_course: courseId })),
    ]);
    const ids = assignments.map((a) => a.id);
    const [mine, enrollments] = await Promise.all([
      teaching || ids.length === 0 ? [] : q(supabase.from('submissions').select('assignment_id, status, score, max_score, submitted_at')
        .eq('student_id', profile.id).in('assignment_id', ids).order('submitted_at', { ascending: false })),
      teaching ? q(supabase.from('enrollments').select('joined_at, profiles(id, full_name, matric_number, email)').eq('course_id', courseId)) : [],
    ]);
    const students = enrollments.filter((e) => e.profiles).map((e) => ({ ...e.profiles, joined_at: e.joined_at }))
      .sort((a, b) => (a.matric_number ?? '').localeCompare(b.matric_number ?? '') || a.full_name.localeCompare(b.full_name));
    return { course, teaching, assignments, totals: new Map(totals.map((t) => [t.assignment_id, t])), mine, students };
  }, [courseId, profile.id]);

  if (loading && !data) return <Loading />;
  if (error) return <ErrorBox error={error} onRetry={reload} />;
  if (!data?.course) return <NotFound what="course" />;
  const { course } = data;
  return (
    <>
      <a className="back" href="#/">← My courses</a>
      <div className="page-header">
        <div>
          <h1>{course.code}: {course.title}</h1>
          <p className="subtitle">{[course.session, course.lecturer?.full_name].filter(Boolean).join(' · ')}</p>
        </div>
      </div>
      {data.teaching ? <LecturerView data={data} reload={reload} /> : <StudentView data={data} />}
    </>
  );
}
