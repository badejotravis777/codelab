// Run with: npm test   (uses Node's built-in test runner, no extra packages)
// The expected hints are the same strings the Java tests check in OutputComparatorTest.

import { test } from 'node:test';
import assert from 'node:assert/strict';
import { compareOutput, describeCrash } from './compare.js';
import { formatCompilerMessage } from './runner.js';
import { findMainClass, mapCode, prepareForHarness } from './harness.js';

test('lenient comparison ignores trailing spaces, blank lines and line endings', () => {
  assert.equal(compareOutput('15\nDone\n', '15   \r\nDone\n\n\n').matches, true);
});

test('explains the first different line', () => {
  assert.equal(compareOutput('1\n2\n3', '1\n2\n4').hint, 'Line 3: expected "3" but your program printed "4".');
});

test('points out spacing and case differences', () => {
  assert.match(compareOutput('Sum = 5', 'Sum=5', 'EXACT').hint, /the only difference is spacing/);
  assert.match(compareOutput('Grade: A', 'grade: a', 'EXACT').hint, /upper\/lower case/);
});

test('reports missing and extra lines', () => {
  assert.equal(compareOutput('a\nb\nc', 'a').hint,
    'Your program printed 1 line; the expected output has 3 lines. The first missing line is "b".');
  assert.match(compareOutput('a', 'a\nz').hint, /The first extra line is "z"/);
});

test('describes a crash with the exception and line', () => {
  const stderr = 'Exception in thread "main" java.lang.ArithmeticException: / by zero\n\tat Main.main(prog.java:4)\n';
  assert.equal(describeCrash(stderr, 1), 'ArithmeticException: / by zero (line 4)');
});

test('prepares code for the harness without moving lines or touching strings', () => {
  const code = [
    'package lab;',
    'import java.util.*;',
    'public class Main {',
    '  public static void main(String[] a) {',
    '    System.out.println("main( and System.exit( stay as they are"); // main( in a comment too',
    '    if (a.length > 5) System.exit(2);',
    '    main(new String[] {"again"});',
    '  }',
    '  public static class Inner {}',
    '}',
  ].join('\n');
  const prepared = prepareForHarness(code);
  assert.equal(prepared.split('\n').length, code.split('\n').length);
  assert.match(prepared, /^class Main \{/m);
  assert.doesNotMatch(prepared, /package lab/);
  assert.match(prepared, /public static void codelabMain\(String\[\] a\)/);
  assert.match(prepared, /"main\( and System\.exit\( stay as they are"/);
  assert.match(prepared, /\/\/ main\( in a comment too/);
  assert.match(prepared, /CodeLabTestHarness\.exit\(2\)/);
  assert.match(prepared, /codelabMain\(new String/);
  assert.match(prepared, /public static class Inner/);
});

test('finds the class with main, even after helper classes', () => {
  assert.equal(findMainClass('class Helper {}\nclass Solution {\n public static void main(String[] a) {}\n}'), 'Solution');
  assert.equal(findMainClass('class A { void run() {} }'), null);
});

test('mapCode leaves text blocks and char literals alone', () => {
  const upper = (piece) => piece.toUpperCase();
  assert.equal(mapCode('a """b c""" \'d\' e', upper), 'A """b c""" \'d\' E');
});

test('compiler messages point at "Line N"', () => {
  assert.equal(formatCompilerMessage("prog.java:3: error: ';' expected\n1 error\n"), "Line 3: error: ';' expected\n1 error");
});
