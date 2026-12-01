import { VERDICTS } from '../lib/compare.js';

function Output({ label, text }) {
  return (
    <div>
      <span className="label">{label}</span>
      <pre className="light">{text}</pre>
      {text === '' && <span className="empty-io">(nothing)</span>}
    </div>
  );
}

/**
 * One test's outcome. A hidden test only shows its verdict, because its input, expected output and
 * hints would give the test away; `reveal` shows everything (for the lecturer).
 */
export function TestResult({ index, test, result, reveal = false }) {
  const secret = test.hidden && !reveal;
  if (!result) {
    return (
      <div className="result">
        <div className="result-head">
          <span className="result-name">{index + 1}. {test.name} {test.hidden && <span className="badge">Hidden</span>}</span>
          <span className="muted small"><span className="spinner" aria-hidden="true" /> Running...</span>
        </div>
      </div>
    );
  }
  const passed = result.verdict === 'PASSED';
  const verdict = VERDICTS[result.verdict];
  return (
    <div className={`result ${passed ? 'passed' : 'failed'}`}>
      <div className="result-head">
        <span className="result-name">{index + 1}. {test.name} {test.hidden && <span className="badge">Hidden</span>}</span>
        <span className="actions">
          <span className="muted small">{result.timeMs} ms</span>
          <span className="muted small">{passed ? test.points : 0}/{test.points} pts</span>
          <span className={`badge ${passed ? 'badge-ok' : 'badge-bad'}`}>{verdict.label}</span>
        </span>
      </div>
      {/* Hints for hidden tests would reveal the expected answer, so they only get the general explanation. */}
      {!passed && !secret && result.hint && <p className="result-hint">{result.hint}</p>}
      {!passed && (secret || result.verdict !== 'WRONG_ANSWER') && <p className="result-hint muted small">{verdict.explanation}</p>}
      {!secret && (
        <details open={!passed}>
          <summary>Input and output</summary>
          <div className="io-grid" style={{ marginTop: 10 }}>
            <Output label="Input" text={test.input} />
            <Output label="Expected output" text={test.expected} />
            <Output label="Your program printed" text={result.actual} />
          </div>
          {result.errorOutput && (
            <div style={{ marginTop: 10 }}>
              <span className="label">Error output</span>
              <pre className="dark wrap">{result.errorOutput}</pre>
            </div>
          )}
        </details>
      )}
    </div>
  );
}
