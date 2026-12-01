// Run with: npm test
// demo.json was produced by CodeLab's Java engine (WebDemoExport), so these tests check that the
// JavaScript copy detector finds exactly what the Java one found.

import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { analyze } from './similarity.js';
import { tokenize, translateUnicodeEscapes } from './tokenizer.js';

const demo = JSON.parse(readFileSync(new URL('../data/demo.json', import.meta.url), 'utf8'));
const { showcase } = demo;
const starter = demo.assignments.find((a) => a.id === showcase.assignmentId).starterCode;
const sources = Object.entries(showcase.sources).map(([id, code]) => ({ id, code }));

test('finds the same suspicious pairs, percentages and regions as the Java engine', () => {
  const report = analyze(sources, starter);
  const pairs = report.matches.filter((m) => m.score >= 0.3).map((m) => {
    const { blocks } = report.detail(m.first, m.second);
    return {
      first: m.first,
      second: m.second,
      percent: m.percent,
      firstPercent: Math.round(m.firstShare * 100),
      secondPercent: Math.round(m.secondShare * 100),
      level: m.level,
      blocks,
    };
  });
  assert.deepEqual(pairs, showcase.similarity.pairs);
  assert.deepEqual(report.identicalGroups, showcase.similarity.identical);
  assert.equal(report.programCount, showcase.similarity.compared);
});

test('renaming variables and reformatting does not hide a copy', () => {
  const original = `import java.util.Scanner;
public class Main {
  public static void main(String[] args) {
    Scanner in = new Scanner(System.in);
    int n = in.nextInt();
    int total = 0;
    for (int i = 1; i <= n; i++) {
      if (i % 3 == 0 || i % 5 == 0) total += i;
    }
    System.out.println("Total: " + total);
  }
}`;
  const disguised = original
    .replaceAll('total', 'sum').replaceAll('in.', 'sc.').replace('Scanner in', 'Scanner sc')
    .replace('"Total: "', '"The answer is "').replace(/\n {4}/g, '\n\t\t');
  const report = analyze([{ id: 'a', code: original }, { id: 'b', code: disguised }]);
  assert.equal(report.matches[0].percent, 100);
  assert.deepEqual(report.identicalGroups, [['a', 'b']]);
});

test('unrelated programs are not matched', () => {
  const report = analyze([
    { id: 'a', code: 'class A { void f() { int x = 1; while (x < 100) { x = x * 2; } System.out.println(x); } }' },
    { id: 'b', code: 'class B { String g(String s) { return s.isEmpty() ? "empty" : s.substring(1).toUpperCase(); } }' },
  ]);
  assert.deepEqual(report.matches, []);
});

test('the tokenizer reads Java the way the compiler does', () => {
  assert.equal(translateUnicodeEscapes('\\u0041 \\\\u0041 \\uuu0042'), 'A \\\\u0041 B');
  const tokens = tokenize('int x = 1e-5 + 0x1p-3; // comment\nString s = "a\\"b"; char c = \'\\n\';');
  assert.deepEqual(tokens.map((t) => t.text), ['int', 'x', '=', '1e-5', '+', '0x1p-3', ';', 'String', 's', '=', '"a\\"b"', ';', 'char', 'c', '=', "'\\n'", ';']);
  assert.deepEqual(tokens.map((t) => t.type).slice(0, 4), ['KEYWORD', 'IDENTIFIER', 'SYMBOL', 'NUMBER']);
  assert.equal(tokens.at(-1).line, 2);
  assert.deepEqual(tokenize('a >>>= b').map((t) => t.text), ['a', '>>>=', 'b']);
});
