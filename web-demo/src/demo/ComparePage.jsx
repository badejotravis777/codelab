import CodeColumn, { blockFinder } from '../components/CodeColumn.jsx';
import { demoHref } from '../lib/router.js';

export default function ComparePage({ demo, pairIndex }) {
  const { showcase } = demo;
  const pair = showcase.similarity.pairs[pairIndex];
  if (!pair) {
    return <p>That comparison does not exist. <a href={demoHref('/lecturer')}>Back to the lecturer view</a></p>;
  }
  const nameOf = (matric) => showcase.students.find((s) => s.matric === matric)?.name ?? matric;

  return (
    <>
      <a className="back" href={demoHref('/lecturer')}>← Lecturer view</a>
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
        <CodeColumn name={nameOf(pair.first)} detail={pair.first} code={showcase.sources[pair.first]}
          blockFor={blockFinder(pair.blocks, 'first')} />
        <CodeColumn name={nameOf(pair.second)} detail={pair.second} code={showcase.sources[pair.second]}
          blockFor={blockFinder(pair.blocks, 'second')} />
      </div>
    </>
  );
}
