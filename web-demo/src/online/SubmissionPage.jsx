// One saved submission: its results and its code. Students see their own; lecturers their students'.
import { useState } from 'react';
import { supabase } from '../lib/supabase.js';
import { callApi, q, useLoad } from '../lib/db.js';
import CodeColumn from '../components/CodeColumn.jsx';
import { ErrorBox, Loading, NotFound, useMe } from './ui.jsx';
import SubmissionResults from './SubmissionResults.jsx';

export default function SubmissionPage({ submissionId }) {
  const { profile } = useMe();
  const [regrading, setRegrading] = useState(false);
  const [error, setError] = useState(null);
  const { data, error: loadError, loading, reload } = useLoad(() => q(supabase.from('submissions')
    .select('*, profiles(full_name, matric_number), assignments(id, title, course_id, courses(code, lecturer_id))')
    .eq('id', submissionId).maybeSingle()), [submissionId]);

  if (loading && !data) return <Loading />;
  if (loadError) return <ErrorBox error={loadError} onRetry={reload} />;
  if (!data) return <NotFound what="submission" />;

  const teaching = data.assignments.courses.lecturer_id === profile.id;
  const own = data.student_id === profile.id;

  async function regrade() {
    setRegrading(true);
    setError(null);
    try {
      await callApi('/api/regrade', { submissionId });
      await reload();
    } catch (failure) {
      setError(failure.message);
    } finally {
      setRegrading(false);
    }
  }

  return (
    <>
      <a className="back" href={own ? `#/assignment/${data.assignment_id}` : `#/assignment/${data.assignment_id}/grades`}>
        ← {data.assignments.title}
      </a>
      <div className="page-header">
        <div>
          <h1>{own ? 'Your submission' : data.profiles?.full_name}</h1>
          <p className="subtitle">{data.assignments.courses.code} · {data.assignments.title}{!own && data.profiles?.matric_number ? ` · ${data.profiles.matric_number}` : ''}</p>
        </div>
        {teaching && (
          <button type="button" className="btn" disabled={regrading} onClick={regrade}>
            {regrading ? 'Re-grading...' : 'Re-grade with the current tests'}
          </button>
        )}
      </div>
      <ErrorBox error={error} />
      <section className="card"><SubmissionResults submission={data} /></section>
      <CodeColumn name="Code" code={data.code} blockFor={() => 0} />
    </>
  );
}
