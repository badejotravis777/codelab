// The copy check: a port of CodeLab's Fingerprinter.java and SimilarityDetector.java.
// It uses the same 64-bit hashes (with JavaScript BigInt), so it reports exactly the same
// percentages and shared regions as the Java app. The Java files explain the algorithm in detail;
// in short:
//
//   1. Tokenize each program and normalise it: every name becomes $, every number 0, every
//      string "". Renaming variables or reformatting therefore changes nothing.
//   2. Hash every run of k = 12 tokens, and keep a "winnowed" sample of those hashes (the
//      algorithm behind the MOSS plagiarism detector) to find candidate pairs quickly.
//   3. For candidate pairs, find the stretches of code that appear in the same order in both,
//      ignoring the starter code and code that most of the class shares.

import { tokenize } from './tokenizer.js';

const MASK = (1n << 64n) - 1n;
const encoder = new TextEncoder();

/** FNV-1a over the UTF-8 bytes, like Java's (where a byte is signed, hence the sign extension). */
function fnv1a(text) {
  let hash = 0xcbf29ce484222325n;
  for (const byte of encoder.encode(text)) {
    hash ^= BigInt.asUintN(64, BigInt((byte << 24) >> 24));
    hash = (hash * 0x100000001b3n) & MASK;
  }
  return hash;
}

/** MurmurHash3's finaliser. Returns a signed 64-bit value, because Java compares them as signed. */
function mix(value) {
  let h = value & MASK;
  h ^= h >> 33n;
  h = (h * 0xff51afd7ed558ccdn) & MASK;
  h ^= h >> 33n;
  h = (h * 0xc4ceb9fe1a85ec53n) & MASK;
  h ^= h >> 33n;
  return BigInt.asIntN(64, h);
}

function normalize(token) {
  switch (token.type) {
    case 'IDENTIFIER': return '$';
    case 'NUMBER': return '0';
    case 'STRING': return '""';
    case 'CHAR': return "''";
    default: return token.text;
  }
}

function combine(hashes, from, to) {
  let hash = 17n;
  for (let i = from; i < to; i++) hash = (hash * 1_000_003n + hashes[i]) & MASK;
  return mix(hash);
}

function fingerprint(id, source, k, window) {
  const tokens = tokenize(source);
  const tokenHashes = tokens.map((t) => fnv1a(normalize(t)));
  const kGrams = [];
  for (let start = 0; start + k <= tokens.length; start++) kGrams.push(combine(tokenHashes, start, start + k));

  // Winnowing: the smallest hash of each window (the rightmost one on ties), without repeats.
  const kept = new Set();
  const size = Math.min(window, kGrams.length);
  let lastKept = -1;
  for (let start = 0; kGrams.length > 0 && start + size <= kGrams.length; start++) {
    let smallest = start;
    for (let i = start; i < start + size; i++) {
      if (kGrams[i] <= kGrams[smallest]) smallest = i;
    }
    if (smallest !== lastKept) {
      kept.add(kGrams[smallest]);
      lastKept = smallest;
    }
  }
  return { id, tokens, kGrams, allHashes: new Set(kGrams), hashes: kept, shapeHash: combine(tokenHashes, 0, tokens.length) };
}

export function levelOf(score) {
  if (score >= 0.7) return 'HIGH';
  return score >= 0.4 ? 'MEDIUM' : 'LOW';
}

/**
 * Compares every pair of programs.
 * @param sources      [{ id, code }]
 * @param starterCode  the code the lecturer handed out (ignored), or ''
 * @returns {{ programCount, matches, identicalGroups, detail(firstId, secondId) }}
 *   matches: [{ first, second, firstShare, secondShare, score, percent, level }], most similar first
 */
export function analyze(sources, starterCode = '', { k = 12, window = 6, commonFraction = 0.5, minMatchTokens = 30 } = {}) {
  const programs = new Map(sources.map((s) => [s.id, fingerprint(s.id, s.code, k, window)]));
  const starter = starterCode && starterCode.trim() ? fingerprint('starter', starterCode, k, window).allHashes : new Set();

  // Fragments found in most programs are standard code (Scanner set-up and so on), not copying.
  const ignored = new Set(starter);
  const programsContaining = new Map();
  for (const program of programs.values()) {
    for (const hash of program.allHashes) programsContaining.set(hash, (programsContaining.get(hash) ?? 0) + 1);
  }
  const limit = Math.max(3, Math.ceil(programs.size * commonFraction));
  for (const [hash, seenIn] of programsContaining) {
    if (seenIn > limit) ignored.add(hash);
  }

  function shareAFingerprint(a, b) {
    const [smaller, larger] = a.hashes.size <= b.hashes.size ? [a.hashes, b.hashes] : [b.hashes, a.hashes];
    for (const hash of smaller) {
      if (larger.has(hash) && !ignored.has(hash)) return true;
    }
    return false;
  }

  function closestAfter(positions, last, expected) {
    let best = null;
    for (const position of positions) {
      if (position > last && position <= last + k && (best === null || Math.abs(position - expected) < Math.abs(best - expected))) {
        best = position;
      }
    }
    return best;
  }

  /** The stretches of code both programs share, in the same order in both ("paired regions"). */
  function regions(a, b) {
    const positionsInB = new Map();
    b.kGrams.forEach((hash, j) => {
      if (!positionsInB.has(hash)) positionsInB.set(hash, []);
      positionsInB.get(hash).push(j);
    });
    const open = []; // [aFirst, aLast, bFirst, bLast]
    a.kGrams.forEach((hash, i) => {
      const positions = positionsInB.get(hash);
      if (!positions || ignored.has(hash) || starter.has(hash)) return;
      const current = open.length ? open[open.length - 1] : null;
      const continuation = current === null || i > current[1] + k ? null
        : closestAfter(positions, current[3], current[3] + (i - current[1]));
      if (continuation !== null) {
        current[1] = i;
        current[3] = continuation;
      } else {
        open.push([i, i, positions[0], positions[0]]);
      }
    });
    return open
      .map(([aFirst, aLast, bFirst, bLast]) => ({ aFirst, aLast, bFirst, bLast, tokens: aLast - aFirst + k }))
      .filter((r) => r.tokens >= minMatchTokens);
  }

  /** The fraction of a program's own tokens (not from the starter code) inside shared regions. */
  function coverage(program, found, firstProgram) {
    const size = program.tokens.length;
    const fromStarter = new Array(size).fill(false);
    program.kGrams.forEach((hash, start) => {
      if (starter.has(hash)) for (let i = start; i < start + k; i++) fromStarter[i] = true;
    });
    const shared = new Array(size).fill(false);
    for (const r of found) {
      const first = firstProgram ? r.aFirst : r.bFirst;
      const last = (firstProgram ? r.aLast : r.bLast) + k - 1;
      for (let i = first; i <= last && i < size; i++) shared[i] = true;
    }
    let own = 0;
    let sharedCount = 0;
    for (let i = 0; i < size; i++) {
      if (!fromStarter[i]) {
        own++;
        if (shared[i]) sharedCount++;
      }
    }
    return own === 0 ? 0 : sharedCount / own;
  }

  function compare(a, b) {
    const found = shareAFingerprint(a, b) ? regions(a, b) : [];
    const firstShare = found.length ? coverage(a, found, true) : 0;
    const secondShare = found.length ? coverage(b, found, false) : 0;
    const score = Math.max(firstShare, secondShare);
    return { first: a.id, second: b.id, firstShare, secondShare, score, percent: Math.round(score * 100), level: levelOf(score) };
  }

  const list = [...programs.values()];
  const matches = [];
  for (let i = 0; i < list.length; i++) {
    for (let j = i + 1; j < list.length; j++) {
      const match = compare(list[i], list[j]);
      if (match.score > 0) matches.push(match);
    }
  }
  matches.sort((x, y) => y.score - x.score);

  // Programs identical apart from names, literals, spacing and comments. This catches a solution
  // copied by most of the class, which the common-code filter above would otherwise hide.
  const byShape = new Map();
  for (const program of list) {
    if (program.tokens.length === 0) continue;
    if (!byShape.has(program.shapeHash)) byShape.set(program.shapeHash, []);
    byShape.get(program.shapeHash).push(program.id);
  }
  const identicalGroups = [...byShape.values()].filter((g) => g.length > 1).sort((x, y) => y.length - x.length);

  return {
    programCount: programs.size,
    matches,
    identicalGroups,
    /** The shared regions of two programs, largest first, as line ranges for a side-by-side view. */
    detail(firstId, secondId) {
      const a = programs.get(firstId);
      const b = programs.get(secondId);
      if (!a || !b || firstId === secondId) return null;
      const found = shareAFingerprint(a, b) ? regions(a, b) : [];
      const blocks = [...found].sort((x, y) => y.tokens - x.tokens).map((r, i) => ({
        number: i + 1,
        firstStart: a.tokens[r.aFirst].line,
        firstEnd: a.tokens[r.aLast + k - 1].line,
        secondStart: b.tokens[r.bFirst].line,
        secondEnd: b.tokens[r.bLast + k - 1].line,
        tokens: r.tokens,
      }));
      return { match: compare(a, b), blocks };
    },
  };
}
