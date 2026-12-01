// #/assignment/:id[/grades|/copies|/compare/:a/:b|/edit]
// Students get the page to write and submit code; the course's lecturer gets the gradebook,
// the copy check and the editor. (An administrator can look at the gradebook of any course.)
import { supabase } from '../lib/supabase.js';
import { q, useLoad } from '../lib/db.js';
import { ErrorBox, Loading, NotFound, useMe } from './ui.jsx';
import StudentAssignment from './StudentAssignment.jsx';
import AssignmentEditor from './AssignmentEditor.jsx';
import Gradebook from './Gradebook.jsx';
import { ComparePair, Similarity } from './Similarity.jsx';

const TABS = [['grades', 'Gradebook'], ['copies', 'Copy check'], ['edit', 'Edit']];

export default function AssignmentRoute({ assignmentId, view }) {
  const { profile } = useMe();
  const { data, error, loading, reload } = useLoad(async () => {
    const assignment = await q(supabase.from('assignments')
      .select('*, courses(id, code, title, lecturer_id)').eq('id', assignmentId).maybeSingle());
    if (!assignment) return null;
    // The database only returns hidden tests to the lecturer; students get the sample tests.
    const tests = await q(supabase.from('test_cases').select('*').eq('assignment_id', assignmentId).order('position'));
    return { assignment, tests };
  }, [assignmentId]);

  if (loading && !data) return <Loading />;
  if (error) return <ErrorBox error={error} onRetry={reload} />;
  if (!data) return <NotFound what="assignment" />;

  const { assignment, tests } = data;
  const teaching = assignment.courses.lecturer_id === profile.id;
  if (!teaching && profile.role !== 'admin') return <StudentAssignment assignment={assignment} samples={tests} />;

  const tab = view[0] === 'compare' ? 'copies' : (TABS.some(([key]) => key === view[0]) ? view[0] : 'grades');
  let page;
  if (tab === 'edit') {
    page = teaching
      ? <AssignmentEditor key={assignment.id} courseId={assignment.course_id} assignment={assignment} tests={tests} onSaved={reload} />
      : <p className="muted">Only the course&rsquo;s lecturer can edit this assignment.</p>;
  } else if (view[0] === 'compare') {
    page = <ComparePair assignment={assignment} first={view[1]} second={view[2]} />;
  } else if (tab === 'copies') {
    page = <Similarity assignment={assignment} />;
  } else {
    page = <Gradebook assignment={assignment} tests={tests} teaching={teaching} />;
  }

  return (
    <>
      <a className="back" href={`#/course/${assignment.course_id}`}>← {assignment.courses.code}: {assignment.courses.title}</a>
      <div className="page-header">
        <div>
          <h1>{assignment.title} {assignment.published ? <span className="badge badge-ok">Published</span> : <span className="badge">Draft</span>}</h1>
          <p className="subtitle">{tests.length} tests · {tests.reduce((sum, t) => sum + t.points, 0)} marks</p>
        </div>
      </div>
      <nav className="tabs" aria-label="Assignment">
        {TABS.filter(([key]) => key !== 'edit' || teaching).map(([key, label]) => (
          <a key={key} href={`#/assignment/${assignment.id}/${key}`} className={tab === key ? 'active' : ''}
            aria-current={tab === key ? 'page' : undefined}>{label}</a>
        ))}
      </nav>
      {page}
    </>
  );
}
