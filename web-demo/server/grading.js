// Grades a saved submission and stores the result. Used by api/submit.js and api/regrade.js.

import { grade } from '../src/lib/grade.js';
import { toGradable } from '../src/lib/gradable.js';
import { must } from './supabase.js';

/**
 * Vercel's free plan stops a server function after 60 seconds. Grading gives up after 50, so there
 * is always time left to save the result.
 */
export const GRADING_BUDGET_MS = 50_000;

const MAX_STORED_OUTPUT = 8 * 1024;

function clip(text) {
  if (!text) return '';
  return text.length > MAX_STORED_OUTPUT ? `${text.slice(0, MAX_STORED_OUTPUT)}\n... (cut off)` : text;
}

/**
 * What gets saved for each test, and therefore what the student can read back. For a hidden test
 * only the verdict is kept: its input, expected output and the program's output would give the
 * test away.
 */
export function storedResults(results) {
  return results.map(({ test, verdict, timeMs, hint, actual, errorOutput }) => {
    const entry = { name: test.name, hidden: test.hidden, points: test.points, verdict, timeMs: Math.round(timeMs) };
    if (test.hidden) return entry;
    return { ...entry, hint: hint ?? '', input: test.input, expected: test.expected, actual: clip(actual), errorOutput: clip(errorOutput) };
  });
}

/** Grades `submission` against `tests` and saves the outcome on the same row. Returns the saved row. */
export async function gradeAndSave(db, submission, assignment, tests, startedAt) {
  let update;
  try {
    const outcome = await grade(toGradable(assignment, tests), submission.code, { deadline: startedAt + GRADING_BUDGET_MS });
    update = {
      status: outcome.status,
      score: outcome.score,
      max_score: outcome.maxScore,
      tests_passed: outcome.results.filter((r) => r.verdict === 'PASSED').length,
      tests_total: tests.length,
      message: outcome.message ?? '',
      results: storedResults(outcome.results),
      runner: outcome.runner ?? null,
    };
  } catch (error) {
    console.error('Grading failed', error);
    update = { status: 'SERVICE_ERROR', message: 'Grading failed unexpectedly. Please submit again.', results: [] };
  }
  update.graded_at = new Date().toISOString();
  return must(await db.from('submissions').update(update).eq('id', submission.id).select().single());
}
