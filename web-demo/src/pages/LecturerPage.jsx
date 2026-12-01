const BANDS = [[70, '70-100%'], [60, '60-69%'], [50, '50-59%'], [40, '40-49%'], [0, '0-39%']];
const STATUS_LABELS = { COMPILE_ERROR: 'Did not compile', REJECTED: 'Not accepted', SYSTEM_ERROR: 'Grading failed' };

export default function LecturerPage({ demo }) {
  const { showcase, course } = demo;
  const assignment = demo.assignments.find((a) => a.id === showcase.assignmentId);
  const students = showcase.students;
  const submitted = students.filter((s) => s.submitted);
  const average = submitted.length ? Math.round(submitted.reduce((sum, s) => sum + s.percent, 0) / submitted.length) : 0;
  const bands = BANDS.map(([floor, label], i) => {
    const ceiling = i === 0 ? 101 : BANDS[i - 1][0];
    const count = submitted.filter((s) => s.percent >= floor && s.percent < ceiling).length;
    return { label, count, percent: submitted.length ? Math.round((100 * count) / submitted.length) : 0 };
  });
  const nameOf = (matric) => students.find((s) => s.matric === matric)?.name ?? matric;
  const { similarity } = showcase;

  return (
    <>
      <div className="page-header">
        <div>
          <h1>Lecturer view</h1>
          <p className="subtitle">{course.code} · {assignment.title} · {course.lecturer} · an invented class of {students.length}</p>
        </div>
      </div>
      <div className="alert alert-info">
        <p>This is what a lecturer sees after the class submits. Every result here was computed by CodeLab's real Java
          engine: each program was compiled and run against all {assignment.tests.length} tests, and the whole class was
          checked for copying.</p>
      </div>

      <div className="stats">
        <div className="stat"><div className="stat-value">{students.length}</div><div className="stat-label">Students</div></div>
        <div className="stat"><div className="stat-value">{submitted.length}</div><div className="stat-label">Submitted</div></div>
        <div className="stat"><div className="stat-value">{students.length - submitted.length}</div><div className="stat-label">Not submitted</div></div>
        <div className="stat"><div className="stat-value">{average}%</div><div className="stat-label">Average score</div></div>
      </div>

      <section className="card">
        <h2>Score distribution</h2>
        <div className="bars">
          {bands.map((band) => (
            <div className="bar-row" key={band.label}>
              <span>{band.label}</span>
              <span className="bar-track"><span className="bar-fill" style={{ width: `${band.percent}%` }} /></span>
              <span className="small muted">{band.count} student{band.count === 1 ? '' : 's'}</span>
            </div>
          ))}
        </div>
      </section>

      <section className="card">
        <div className="card-header">
          <h2>Gradebook</h2>
          <span className="small muted">In the full app: one click downloads this as a CSV for the school portal.</span>
        </div>
        <div className="table-wrap">
          <table className="data">
            <thead><tr><th>Matric number</th><th>Name</th><th>Score</th><th>Tests</th></tr></thead>
            <tbody>
              {students.map((s) => (
                <tr key={s.matric}>
                  <td className="mono">{s.matric}</td>
                  <td>{s.name}</td>
                  <td>
                    {!s.submitted && <span className="badge">Not submitted</span>}
                    {s.submitted && <><strong>{s.score} / {s.maxScore}</strong> <span className="small muted">({s.percent}%)</span></>}
                    {s.submitted && STATUS_LABELS[s.status] && <> <span className="badge badge-bad">{STATUS_LABELS[s.status]}</span></>}
                  </td>
                  <td>{s.submitted ? `${s.testsPassed}/${s.testsTotal}` : ''}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>

      <section className="card">
        <h2>Similarity check</h2>
        <p className="small muted">Compared the latest submission of {similarity.compared} students, pair by pair. CodeLab ignores
          the starter code and sees through renamed variables, changed comments and reformatting.
          A high score is a reason to look closer, not proof of copying.</p>
        {similarity.identical.length > 0 && (
          <div className="alert alert-warn">
            <strong>Identical submissions:</strong>{' '}
            {similarity.identical.map((group) => group.map(nameOf).join(' and ')).join('; ')}
            {' '}(the same once names, text, spacing and comments are ignored).
          </div>
        )}
        <div className="table-wrap">
          <table className="data">
            <thead><tr><th>Student</th><th>Student</th><th>Shared code</th><th>Level</th><th /></tr></thead>
            <tbody>
              {similarity.pairs.map((pair, i) => (
                <tr key={`${pair.first}-${pair.second}`}>
                  <td>{nameOf(pair.first)}<br /><span className="small muted mono">{pair.first}</span></td>
                  <td>{nameOf(pair.second)}<br /><span className="small muted mono">{pair.second}</span></td>
                  <td>
                    <div className="meter">
                      <span className="bar-track"><span className={`bar-fill ${pair.level}`} style={{ width: `${pair.percent}%` }} /></span>
                      <strong>{pair.percent}%</strong>
                    </div>
                  </td>
                  <td><span className={`badge ${pair.level === 'HIGH' ? 'badge-bad' : 'badge-warn'}`}>{pair.level === 'HIGH' ? 'High' : 'Medium'}</span></td>
                  <td className="right"><a className="btn btn-small" href={`#/compare/${i}`}>Compare</a></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>
    </>
  );
}
