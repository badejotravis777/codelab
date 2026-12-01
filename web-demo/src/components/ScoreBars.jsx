// The score distribution chart of a gradebook: how many students scored in each band.

const BANDS = [[70, '70-100%'], [60, '60-69%'], [50, '50-59%'], [40, '40-49%'], [0, '0-39%']];

/** `percents`: one score percentage per student who submitted. */
export default function ScoreBars({ percents }) {
  return (
    <div className="bars">
      {BANDS.map(([floor, label], i) => {
        const ceiling = i === 0 ? 101 : BANDS[i - 1][0];
        const count = percents.filter((p) => p >= floor && p < ceiling).length;
        const width = percents.length ? Math.round((100 * count) / percents.length) : 0;
        return (
          <div className="bar-row" key={label}>
            <span>{label}</span>
            <span className="bar-track"><span className="bar-fill" style={{ width: `${width}%` }} /></span>
            <span className="small muted">{count} student{count === 1 ? '' : 's'}</span>
          </div>
        );
      })}
    </div>
  );
}
