// How CodeLab decides whether a program printed the right thing, and explains the first
// difference in plain English. This is a line-by-line port of the Java class
// com.codelab.grading.OutputComparator, so the website gives exactly the same hints as CodeLab.

export function compareOutput(expected, actual, mode = 'IGNORE_TRAILING_SPACES') {
  if (mode === 'IGNORE_ALL_SPACING') {
    return compareWords(expected, actual);
  }
  const lenient = mode !== 'EXACT';
  return compareLines(lines(expected, lenient), lines(actual, lenient));
}

/** Splits text into lines. When lenient, trailing spaces and trailing blank lines are dropped. */
function lines(text, lenient) {
  const list = text.replace(/\r\n/g, '\n').replace(/\r/g, '\n').split('\n');
  if (lenient) {
    for (let i = 0; i < list.length; i++) {
      list[i] = list[i].replace(/\s+$/, '');
    }
    while (list.length > 0 && list[list.length - 1] === '') {
      list.pop();
    }
  } else if (list.length > 0 && list[list.length - 1] === '') {
    list.pop(); // "a\nb\n" ends with a newline, not with an empty line.
  }
  return list;
}

function compareLines(expected, actual) {
  const shared = Math.min(expected.length, actual.length);
  for (let i = 0; i < shared; i++) {
    if (expected[i] !== actual[i]) {
      return mismatch(`Line ${i + 1}: expected ${quote(expected[i])} but your program printed ${quote(actual[i])}`
        + describeSpacing(expected[i], actual[i]));
    }
  }
  if (actual.length < expected.length) {
    return mismatch(`Your program printed ${plural(actual.length, 'line')}; the expected output has `
      + `${plural(expected.length, 'line')}. The first missing line is ${quote(expected[actual.length])}.`);
  }
  if (actual.length > expected.length) {
    return mismatch(`Your program printed ${plural(actual.length, 'line')}; the expected output has only `
      + `${plural(expected.length, 'line')}. The first extra line is ${quote(actual[expected.length])}.`);
  }
  return { matches: true, hint: '' };
}

function compareWords(expected, actual) {
  const want = words(expected);
  const got = words(actual);
  const shared = Math.min(want.length, got.length);
  for (let i = 0; i < shared; i++) {
    if (want[i] !== got[i]) {
      return mismatch(`Word ${i + 1}: expected ${quote(want[i])} but your program printed ${quote(got[i])}.`);
    }
  }
  if (want.length !== got.length) {
    return mismatch(`Your program printed ${plural(got.length, 'word')}; the expected output has ${plural(want.length, 'word')}.`);
  }
  return { matches: true, hint: '' };
}

function words(text) {
  const trimmed = text.trim();
  return trimmed === '' ? [] : trimmed.split(/\s+/);
}

/** Points out differences students cannot see, such as a missing space. */
function describeSpacing(expected, actual) {
  if (expected.replaceAll(' ', '') === actual.replaceAll(' ', '')) {
    return ' (the only difference is spacing).';
  }
  if (expected.toLowerCase() === actual.toLowerCase()) {
    return ' (the only difference is upper/lower case).';
  }
  return '.';
}

function quote(text) {
  const shown = text.length > 120 ? `${text.slice(0, 117)}...` : text;
  return `"${shown}"`;
}

function plural(count, noun) {
  return `${count} ${noun}${count === 1 ? '' : 's'}`;
}

function mismatch(hint) {
  return { matches: false, hint };
}

/**
 * Turns a stack trace such as
 *   Exception in thread "main" java.lang.ArithmeticException: / by zero
 *       at Main.main(prog.java:7)
 * into "ArithmeticException: / by zero (line 7)". A port of Grader.describeCrash.
 */
export function describeCrash(stderr, exitCode) {
  if (stderr.includes('java.lang.OutOfMemoryError')) {
    return 'Your program ran out of memory.';
  }
  if (stderr.includes('java.lang.StackOverflowError')) {
    return 'Your program recursed too deeply (StackOverflowError). Check that your recursion has a base case.';
  }
  if (stderr.includes('java.util.NoSuchElementException') && stderr.includes('Scanner')) {
    return 'Your program tried to read more input than the test provides (NoSuchElementException).';
  }
  let exception = null;
  let lineNumber = null;
  for (const raw of stderr.split('\n')) {
    const line = raw.trim();
    if (exception === null && line.startsWith('Exception in thread')) {
      exception = line.replace(/^Exception in thread "[^"]*" /, '').replace(/^java\.(lang|util|io)\./, '');
    } else if (exception !== null && lineNumber === null && line.startsWith('at ') && line.includes('.java:')) {
      const match = line.match(/\.java:(\d+)\)/);
      if (match) {
        lineNumber = match[1];
      }
    }
  }
  if (exception === null) {
    return `Your program stopped with exit code ${exitCode}.`;
  }
  return lineNumber ? `${exception} (line ${lineNumber})` : exception;
}

/** What happened in a test; the same labels and explanations as com.codelab.grading.Verdict. */
export const VERDICTS = {
  PASSED: { label: 'Passed', explanation: 'Correct output.' },
  WRONG_ANSWER: { label: 'Wrong answer', explanation: 'The program ran, but printed something different from what was expected.' },
  TIME_LIMIT_EXCEEDED: { label: 'Too slow', explanation: 'The program took too long. Check for a loop that never ends, or one waiting for input that never comes.' },
  RUNTIME_ERROR: { label: 'Crashed', explanation: 'The program stopped with an error (an exception) before finishing.' },
  OUTPUT_LIMIT_EXCEEDED: { label: 'Too much output', explanation: 'The program printed far more than expected, usually because of a loop that never ends.' },
};
