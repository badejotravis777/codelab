// Grades code against an assignment's tests, like com.codelab.grading.Grader. The difference is
// where the code runs: here, on a free online code runner (see runner.js), in a single request.

import { compareOutput, describeCrash } from './compare.js';
import { MAX_OUTPUT_CHARS, runTests } from './runner.js';

function judge(test, result, assignment) {
  const seconds = assignment.timeLimitMs / 1000;
  if (!result) {
    return { test, timeMs: assignment.timeLimitMs, actual: '', errorOutput: '', verdict: 'TIME_LIMIT_EXCEEDED',
      hint: 'The program never finished this test.' };
  }
  const base = { test, timeMs: result.timeMs, actual: result.stdout, errorOutput: result.stderr };
  if (result.status === 'TIMEOUT') {
    return { ...base, verdict: 'TIME_LIMIT_EXCEEDED', hint: `Stopped after ${seconds} second${seconds === 1 ? '' : 's'}.` };
  }
  if (result.status === 'OUTPUT' || result.stdout.length > MAX_OUTPUT_CHARS) {
    return { ...base, verdict: 'OUTPUT_LIMIT_EXCEEDED', hint: 'Stopped after printing more than 64 KB.' };
  }
  if (result.status === 'CRASH') {
    return { ...base, verdict: 'RUNTIME_ERROR', hint: describeCrash(result.stderr, 1) };
  }
  if (result.status.startsWith('EXIT:')) {
    return { ...base, verdict: 'RUNTIME_ERROR', hint: `Your program stopped with exit code ${result.status.slice(5)}.` };
  }
  const comparison = compareOutput(test.expected, result.stdout, assignment.comparisonMode);
  return { ...base, verdict: comparison.matches ? 'PASSED' : 'WRONG_ANSWER', hint: comparison.hint };
}

/**
 * Runs the tests (all of them, or only the sample ones) and resolves to
 * { status, message, results, score, maxScore, runner } with status
 * 'COMPLETED', 'COMPILE_ERROR' or 'SERVICE_ERROR'. `deadline` is passed on to runTests.
 */
export async function grade(assignment, code, { samplesOnly = false, deadline } = {}) {
  const tests = samplesOnly ? assignment.tests.filter((t) => !t.hidden) : assignment.tests;
  const maxScore = tests.reduce((sum, t) => sum + t.points, 0);
  const run = await runTests(code, tests.map((t) => t.input), assignment.timeLimitMs, { deadline });
  if (run.kind === 'compile') {
    return { status: 'COMPILE_ERROR', message: run.message, results: [], score: 0, maxScore };
  }
  if (run.kind === 'service') {
    return { status: 'SERVICE_ERROR', message: run.message, results: [], score: 0, maxScore };
  }
  const results = tests.map((test, i) => judge(test, run.results[i], assignment));
  const score = results.reduce((sum, r) => sum + (r.verdict === 'PASSED' ? r.test.points : 0), 0);
  return { status: 'COMPLETED', message: '', results, score, maxScore, runner: run.runner };
}
