// The database stores an assignment and its tests with column names like "time_limit_ms";
// the grader (grade.js) uses the same shape as the demo data. This converts one to the other.
// Used both in the browser (practice runs) and by the grading function on the server.

export function toGradable(assignment, tests) {
  return {
    timeLimitMs: assignment.time_limit_ms,
    comparisonMode: assignment.comparison_mode,
    tests: tests.map((t) => ({
      name: t.name,
      input: t.input,
      expected: t.expected_output,
      points: t.points,
      hidden: t.hidden,
    })),
  };
}
