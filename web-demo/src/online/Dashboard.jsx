// The home page after signing in: your courses, joining a course, and (for lecturers) creating one.
import { useState } from 'react';
import { supabase } from '../lib/supabase.js';
import { q, useLoad } from '../lib/db.js';
import { formatDate, relative } from '../lib/format.js';
import { go } from '../lib/router.js';
import { ErrorBox, Field, Loading, firstName, useMe } from './ui.jsx';

function CourseCard({ course, note }) {
  return (
    <a className="card assignment-card" href={`#/course/${course.id}`}>
      <span className="title">{course.code}: {course.title}</span>
      <span className="muted small">{[course.session, note].filter(Boolean).join(' · ')}</span>
    </a>
  );
}

function JoinCourse() {
  const [code, setCode] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  async function join(event) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    try {
      const courseId = await q(supabase.rpc('join_course', { p_join_code: code }));
      go(`/course/${courseId}`);
    } catch (failure) {
      setError(failure.message);
      setBusy(false);
    }
  }
  return (
    <form onSubmit={join} className="form">
      <Field label="Join code" hint="Six letters and numbers from your lecturer, for example K7QM2X.">
        <input type="text" required maxLength={12} autoCapitalize="characters" className="mono" value={code} onChange={(e) => setCode(e.target.value)} />
      </Field>
      <ErrorBox error={error} />
      <div className="actions"><button className="btn btn-primary" type="submit" disabled={busy}>{busy ? 'Joining...' : 'Join course'}</button></div>
    </form>
  );
}

function CreateCourse() {
  const [form, setForm] = useState({ code: '', title: '', session: '' });
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value });
  async function create(event) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    try {
      const course = await q(supabase.from('courses')
        .insert({ code: form.code.trim(), title: form.title.trim(), session: form.session.trim() }).select().single());
      go(`/course/${course.id}`);
    } catch (failure) {
      setError(failure.message);
      setBusy(false);
    }
  }
  return (
    <form onSubmit={create} className="form">
      <div className="form-row">
        <Field label="Course code"><input type="text" required maxLength={20} placeholder="COS 201" value={form.code} onChange={set('code')} /></Field>
        <Field label="Session"><input type="text" maxLength={20} placeholder="2026/2027" value={form.session} onChange={set('session')} /></Field>
      </div>
      <Field label="Course title"><input type="text" required maxLength={120} placeholder="Computer Programming I" value={form.title} onChange={set('title')} /></Field>
      <ErrorBox error={error} />
      <div className="actions"><button className="btn btn-primary" type="submit" disabled={busy}>{busy ? 'Creating...' : 'Create course'}</button></div>
    </form>
  );
}

export default function Dashboard() {
  const { profile } = useMe();
  const canTeach = profile.role === 'lecturer' || profile.role === 'admin';
  const { data, error, loading, reload } = useLoad(async () => {
    const [teaching, enrollments, due, submitted] = await Promise.all([
      canTeach ? q(supabase.from('courses').select('*').eq('lecturer_id', profile.id).order('created_at')) : [],
      q(supabase.from('enrollments').select('courses(*, lecturer:profiles!lecturer_id(full_name))').eq('student_id', profile.id).order('joined_at')),
      q(supabase.from('assignments').select('id, title, deadline, course_id, courses(code)')
        .gt('deadline', new Date().toISOString()).order('deadline').limit(20)),
      q(supabase.from('submissions').select('assignment_id').eq('student_id', profile.id)),
    ]);
    const joined = enrollments.map((e) => e.courses).filter(Boolean);
    const joinedIds = new Set(joined.map((c) => c.id));
    const done = new Set(submitted.map((s) => s.assignment_id));
    const dueSoon = due.filter((a) => joinedIds.has(a.course_id) && !done.has(a.id)).slice(0, 5);
    return { teaching, joined, dueSoon };
  }, [profile.id, canTeach]);

  return (
    <>
      <div className="page-header">
        <div>
          <h1>Welcome, {firstName(profile)}</h1>
          <p className="subtitle">{canTeach ? 'Your courses, and the ones you have joined.' : 'Your courses and assignments.'}</p>
        </div>
      </div>
      {profile.role === 'student' && profile.requested_lecturer && (
        <div className="alert alert-info">You asked for a lecturer account. The administrator has not given you lecturer access yet;
          you can use CodeLab as a student until then.</div>
      )}
      <ErrorBox error={error} onRetry={reload} />
      {loading && !data && <Loading />}
      {data && (
        <>
          {data.dueSoon.length > 0 && (
            <section className="card">
              <h2>Due soon</h2>
              <ul className="plain-list">
                {data.dueSoon.map((a) => (
                  <li key={a.id}>
                    <a href={`#/assignment/${a.id}`}><strong>{a.title}</strong></a>{' '}
                    <span className="muted small">{a.courses?.code} · due {formatDate(a.deadline)} ({relative(a.deadline)})</span>
                  </li>
                ))}
              </ul>
            </section>
          )}

          {canTeach && (
            <section className="card">
              <h2>Courses you teach</h2>
              {data.teaching.length === 0 && <p className="muted">None yet. Create your first course below.</p>}
              <div className="grid grid-3">
                {data.teaching.map((course) => <CourseCard key={course.id} course={course} note={`Join code ${course.join_code}`} />)}
              </div>
            </section>
          )}

          {(data.joined.length > 0 || !canTeach) && (
            <section className="card">
              <h2>{canTeach ? 'Courses you have joined' : 'Your courses'}</h2>
              {data.joined.length === 0 && <p className="muted">You have not joined a course yet. Enter the join code from your lecturer below.</p>}
              <div className="grid grid-3">
                {data.joined.map((course) => <CourseCard key={course.id} course={course} note={course.lecturer?.full_name} />)}
              </div>
            </section>
          )}

          <div className="grid grid-2">
            {canTeach && (
              <section className="card">
                <h2>Create a course</h2>
                <CreateCourse />
              </section>
            )}
            <section className="card">
              <h2>Join a course</h2>
              <JoinCourse />
            </section>
          </div>
        </>
      )}
    </>
  );
}
