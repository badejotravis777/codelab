function CodeColumn({ name, matric, code, blockFor }) {
  const lines = code.split('\n');
  if (lines[lines.length - 1] === '') lines.pop();
  return (
    <section className="card">
      <h2>{name}</h2>
      <p className="small muted mono">{matric}</p>
      <div className="code-view">
        {lines.map((text, i) => {
          const block = blockFor(i + 1);
          return (
            <div key={i} className={`code-line ${block ? `block-${((block - 1) % 4) + 1}` : ''}`}>
              <span className="num">{i + 1}</span><span className="txt">{text}</span>
            </div>
          );
        })}
      </div>
    </section>
  );
}

export default function ComparePage({ demo, pairIndex }) {
  const { showcase } = demo;
  const pair = showcase.similarity.pairs[pairIndex];
  if (!pair) {
    return <p>That comparison does not exist. <a href="#/lecturer">Back to the lecturer view</a></p>;
  }
  const nameOf = (matric) => showcase.students.find((s) => s.matric === matric)?.name ?? matric;
  const find = (line, start, end) => pair.blocks.find((b) => line >= b[start] && line <= b[end])?.number ?? 0;

  return (
    <>
      <a className="back" href="#/lecturer">← Lecturer view</a>
      <div className="page-header">
        <div>
          <h1>Side-by-side comparison</h1>
          <p className="subtitle">Matching colours mark code that is the same apart from names, text, spacing and comments.</p>
        </div>
      </div>
      <div className="stats">
        <div className="stat"><div className="stat-value">{pair.firstPercent}%</div><div className="stat-label">of {nameOf(pair.first)}&rsquo;s code also appears in the other</div></div>
        <div className="stat"><div className="stat-value">{pair.secondPercent}%</div><div className="stat-label">of {nameOf(pair.second)}&rsquo;s code also appears in the other</div></div>
        <div className="stat"><div className="stat-value">{pair.blocks.length}</div><div className="stat-label">shared region{pair.blocks.length === 1 ? '' : 's'}</div></div>
      </div>
      <div className="grid grid-2">
        <CodeColumn name={nameOf(pair.first)} matric={pair.first} code={showcase.sources[pair.first]}
          blockFor={(line) => find(line, 'firstStart', 'firstEnd')} />
        <CodeColumn name={nameOf(pair.second)} matric={pair.second} code={showcase.sources[pair.second]}
          blockFor={(line) => find(line, 'secondStart', 'secondEnd')} />
      </div>
    </>
  );
}
