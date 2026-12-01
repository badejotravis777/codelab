// Splits Java source code into tokens. A line-by-line port of CodeLab's JavaTokenizer.java and
// UnicodeEscapes.java, so the copy check here finds exactly what the Java app finds.
// (Read the Java version, src/main/java/com/codelab/source/, for the full explanations.)

const KEYWORDS = new Set([
  'abstract', 'assert', 'boolean', 'break', 'byte', 'case', 'catch', 'char', 'class',
  'const', 'continue', 'default', 'do', 'double', 'else', 'enum', 'extends', 'final',
  'finally', 'float', 'for', 'goto', 'if', 'implements', 'import', 'instanceof', 'int',
  'interface', 'long', 'native', 'new', 'package', 'private', 'protected', 'public',
  'return', 'short', 'static', 'strictfp', 'super', 'switch', 'synchronized', 'this',
  'throw', 'throws', 'transient', 'try', 'void', 'volatile', 'while',
  'true', 'false', 'null',
]);

/** Longest first, so that ">>>=" wins over ">>" and ">". */
const LONG_SYMBOLS = [
  '>>>=', '<<=', '>>=', '>>>', '...', '->', '::', '++', '--', '&&', '||', '==', '!=',
  '<=', '>=', '+=', '-=', '*=', '/=', '%=', '&=', '|=', '^=', '<<', '>>',
];

// Java's Character.isWhitespace, isDigit, isLetterOrDigit, isJavaIdentifierStart and
// isJavaIdentifierPart, written as Unicode regular expressions.
const WHITESPACE = /^(?:[\t\n\u000B\f\r\u001C-\u001F]|(?![   ])[\p{Zs}\p{Zl}\p{Zp}])$/u;
const DIGIT = /^\p{Nd}$/u;
const LETTER_OR_DIGIT = /^[\p{L}\p{Nd}]$/u;
const IDENTIFIER_START = /^[\p{L}\p{Nl}\p{Sc}\p{Pc}]$/u;
const IDENTIFIER_PART = /^[\p{L}\p{Nl}\p{Sc}\p{Pc}\p{Nd}\p{Mn}\p{Mc}\p{Cf}\u0000-\u0008\u000E-\u001B\u007F-\u009F]$/u;

/** Translates Unicode escapes such as A exactly the way the Java compiler does (JLS 3.3). */
export function translateUnicodeEscapes(source) {
  if (!source.includes('\\u')) return source;
  let out = '';
  let backslashesInARow = 0;
  let i = 0;
  while (i < source.length) {
    const c = source[i];
    if (c !== '\\') {
      out += c;
      backslashesInARow = 0;
      i++;
      continue;
    }
    const eligible = backslashesInARow % 2 === 0;
    let afterUs = i + 1;
    while (afterUs < source.length && source[afterUs] === 'u') afterUs++;
    const hex = source.slice(afterUs, afterUs + 4);
    if (eligible && afterUs > i + 1 && /^[0-9a-fA-F]{4}$/.test(hex)) {
      out += String.fromCharCode(parseInt(hex, 16));
      backslashesInARow = 0;
      i = afterUs + 4;
    } else {
      out += c;
      backslashesInARow++;
      i++;
    }
  }
  return out;
}

/** Returns [{ type, text, line }], type being IDENTIFIER, KEYWORD, NUMBER, STRING, CHAR or SYMBOL. */
export function tokenize(source) {
  const src = translateUnicodeEscapes(source);
  const tokens = [];
  let pos = 0;
  let line = 1;
  const peek = (offset) => src[pos + offset] ?? '\0';
  const lookingAt = (text) => src.startsWith(text, pos);
  const add = (type, start, startLine) => tokens.push({ type, text: src.slice(start, pos), line: startLine });

  while (pos < src.length) {
    const c = src[pos];
    if (c === '\n') {
      line++;
      pos++;
    } else if (WHITESPACE.test(c)) {
      pos++;
    } else if (lookingAt('//')) {
      while (pos < src.length && src[pos] !== '\n') pos++;
    } else if (lookingAt('/*')) {
      pos += 2;
      while (pos < src.length && !lookingAt('*/')) {
        if (src[pos] === '\n') line++;
        pos++;
      }
      pos = Math.min(src.length, pos + 2);
    } else if (lookingAt('"""')) {
      const start = pos;
      const startLine = line;
      pos += 3;
      while (pos < src.length && !lookingAt('"""')) {
        if (src[pos] === '\\') {
          if (peek(1) === '\n') line++;
          pos += 2;
          continue;
        }
        if (src[pos] === '\n') line++;
        pos++;
      }
      pos = Math.min(src.length, pos + 3);
      add('STRING', start, startLine);
    } else if (c === '"' || c === "'") {
      // An unclosed literal stops at the end of the line, like javac.
      const start = pos;
      pos++;
      while (pos < src.length) {
        const d = src[pos];
        if (d === '\\') {
          pos = Math.min(src.length, pos + 2);
        } else if (d === c) {
          pos++;
          break;
        } else if (d === '\n') {
          break;
        } else {
          pos++;
        }
      }
      add(c === '"' ? 'STRING' : 'CHAR', start, line);
    } else if (DIGIT.test(c) || (c === '.' && DIGIT.test(peek(1)))) {
      const start = pos;
      const hex = lookingAt('0x') || lookingAt('0X');
      while (pos < src.length) {
        const d = src[pos];
        const previous = pos > start ? src[pos - 1] : '\0';
        // The sign in 1e-5 (or 0x1p-3) belongs to the number; in 1-5 it does not.
        const exponentSign = (d === '+' || d === '-')
          && (hex ? (previous === 'p' || previous === 'P') : (previous === 'e' || previous === 'E'));
        if (LETTER_OR_DIGIT.test(d) || d === '_' || d === '.' || exponentSign) pos++;
        else break;
      }
      add('NUMBER', start, line);
    } else if (IDENTIFIER_START.test(c)) {
      const start = pos;
      while (pos < src.length && IDENTIFIER_PART.test(src[pos])) pos++;
      const word = src.slice(start, pos);
      tokens.push({ type: KEYWORDS.has(word) ? 'KEYWORD' : 'IDENTIFIER', text: word, line });
    } else {
      const start = pos;
      const symbol = LONG_SYMBOLS.find((s) => lookingAt(s));
      pos += symbol ? symbol.length : 1;
      add('SYMBOL', start, line);
    }
  }
  return tokens;
}
