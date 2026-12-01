// Runs Java code without a server of our own, using free public "online compiler" services.
//
// The student's code and a small Java test harness (harness.js) are sent together, once per
// submission: the harness runs every test inside that single request and reports each result.
//
//   1. Compiler Explorer (godbolt.org) is tried first: it is usually fast.
//   2. Wandbox (wandbox.org) is the backup if Compiler Explorer cannot be reached.
//
// The full CodeLab app runs code on its own server instead, in locked-down containers, which is
// what a school should use for graded work.

import {
  HARNESS_SOURCE, findMainClass, harnessInput, parseHarnessOutput, prepareForHarness, restoreNames,
} from './harness.js';

const COMPILER_EXPLORER_URL = 'https://godbolt.org/api/compiler/java2100/compile';
const WANDBOX_URL = 'https://wandbox.org/api/compile.json';
const WANDBOX_COMPILER = 'openjdk-jdk-21+35';

/** Programs printing more than this per test are reported as printing too much. */
export const MAX_OUTPUT_CHARS = 64 * 1024;

class ServiceError extends Error {}

async function postJson(url, body, timeoutMs) {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  try {
    const response = await fetch(url, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
      body: JSON.stringify(body),
      signal: controller.signal,
    });
    if (!response.ok) {
      throw new ServiceError(`HTTP ${response.status}`);
    }
    return await response.json();
  } catch (error) {
    throw error instanceof ServiceError ? error : new ServiceError(error.name === 'AbortError' ? 'timed out' : error.message);
  } finally {
    clearTimeout(timer);
  }
}

/** Turns "prog.java:3: error: ';' expected" into "Line 3: error: ';' expected". */
export function formatCompilerMessage(text) {
  return restoreNames(text)
    .replace(/(?:prog\.java|<source>):(\d+): /g, 'Line $1: ')
    .trim();
}

/** Each runner answers { compileErrors } or { output, killed }. */
const RUNNERS = [
  {
    name: 'Compiler Explorer',
    async run(source, stdin, timeoutMs) {
      const data = await postJson(COMPILER_EXPLORER_URL, {
        source,
        options: {
          userArguments: '',
          executeParameters: { args: [], stdin },
          compilerOptions: { executorRequest: true },
          filters: { execute: true },
        },
      }, timeoutMs);
      const join = (lines) => (lines ?? []).map((line) => line.text).join('\n');
      if (!data.didExecute) {
        const errors = join(data.buildResult?.stderr) || join(data.stderr);
        if (/: error: /.test(errors)) return { compileErrors: errors };
        throw new ServiceError('did not run the program');
      }
      return { output: join(data.stdout), killed: Boolean(data.timedOut) };
    },
  },
  {
    name: 'Wandbox',
    async run(source, stdin, timeoutMs) {
      const data = await postJson(WANDBOX_URL, { compiler: WANDBOX_COMPILER, code: source, stdin, save: false }, timeoutMs);
      const output = data.program_output ?? '';
      if (/: error: /.test(data.compiler_error ?? '') && output === '') {
        return { compileErrors: data.compiler_error };
      }
      return { output, killed: data.status === '137' || data.signal === 'Killed' };
    },
  },
];

/**
 * Compiles the code once and runs it against every input.
 * `options.deadline` (a Date.now() time) makes it give up in time, for the grading function on the
 * server, which must answer within the hosting plan's time limit.
 * Resolves to one of:
 *   { kind: 'compile', message }                       the code did not compile
 *   { kind: 'results', results: [...], runner }        results[i] is { status, timeMs, stdout, stderr } or null
 *                                                      if test i never reported (the program never finished)
 *   { kind: 'service', message }                       no code runner could be reached
 */
export async function runTests(code, inputs, limitMillis, options = {}) {
  const mainClass = findMainClass(code);
  if (!mainClass) {
    return {
      kind: 'compile',
      message: 'No main method found. Add this inside your class:\npublic static void main(String[] args) { ... }',
    };
  }
  const prepared = prepareForHarness(code);
  const source = `${prepared}\n${HARNESS_SOURCE}`;
  const stdin = harnessInput(mainClass, limitMillis, inputs);
  const studentLines = prepared.split('\n').length;
  // Compiler Explorer stops a program after about 20 seconds; wait a little longer than that, so
  // a program stuck in a loop gets its proper answer instead of looking like a network problem.
  const fullTimeoutMs = 40_000 + inputs.length * (limitMillis + 500);
  const deadline = options.deadline ?? Infinity;
  const timeout = () => {
    const left = Math.min(fullTimeoutMs, deadline - Date.now());
    if (left < 3000) throw new ServiceError('out of time');
    return left;
  };

  for (const runner of RUNNERS) {
    try {
      const answer = await runner.run(source, stdin, timeout());
      if (answer.compileErrors !== undefined) {
        // Errors beyond the student's last line come from an unclosed { in their code running
        // into the harness. Compile their code alone to get messages about their own lines.
        const lines = [...answer.compileErrors.matchAll(/(?:prog\.java|<source>):(\d+):/g)].map((m) => Number(m[1]));
        if (lines.some((line) => line > studentLines)) {
          const alone = await Promise.resolve().then(() => runner.run(prepared, '', timeout())).catch(() => null);
          if (alone?.compileErrors) return { kind: 'compile', message: formatCompilerMessage(alone.compileErrors) };
        }
        return { kind: 'compile', message: formatCompilerMessage(answer.compileErrors) };
      }
      const { results, finished } = parseHarnessOutput(answer.output, inputs.length);
      if (!finished && results.every((r) => r === null) && !answer.killed) {
        throw new ServiceError('the test harness did not start');
      }
      // On a runner without threads, a program stuck in a loop is stopped by the runner itself,
      // so the tests after it never ran. If earlier tests finished, the program does not loop on
      // every input: run the remaining tests once more instead of failing them all.
      const hung = results.indexOf(null);
      if (answer.killed && hung > 0 && hung < inputs.length - 1) {
        const rest = inputs.slice(hung + 1);
        const again = await Promise.resolve().then(() => runner.run(source, harnessInput(mainClass, limitMillis, rest), timeout()))
          .catch(() => null);
        if (again?.output !== undefined) {
          parseHarnessOutput(again.output, rest.length).results.forEach((result, i) => {
            results[hung + 1 + i] = result;
          });
        }
      }
      return { kind: 'results', results, runner: runner.name };
    } catch (error) {
      if (!(error instanceof ServiceError)) throw error;
      // Try the next runner.
    }
  }
  return {
    kind: 'service',
    message: 'The free code runners could not be reached. Check your internet connection and try again in a minute.',
  };
}
