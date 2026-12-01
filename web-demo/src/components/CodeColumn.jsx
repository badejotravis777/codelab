// One program in a side-by-side comparison. Lines inside shared region n get colour n.

export default function CodeColumn({ name, detail, code, blockFor }) {
  const lines = code.split('\n');
  if (lines[lines.length - 1] === '') lines.pop();
  return (
    <section className="card">
      <h2>{name}</h2>
      {detail && <p className="small muted mono">{detail}</p>}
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

/** The number of the shared block covering `line`, or 0. `side` is 'first' or 'second'. */
export function blockFinder(blocks, side) {
  return (line) => blocks.find((b) => line >= b[`${side}Start`] && line <= b[`${side}End`])?.number ?? 0;
}
