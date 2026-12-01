// A small Java program that runs ALL of an assignment's tests in one go, so a submission needs a
// single request to the online code runner instead of one request per test.
//
// It is appended to the student's code (so the student's line numbers stay the same), and it:
//   * loads the student's classes fresh for every test, so static variables start clean;
//   * gives every test its own System.in / System.out / System.err (routed per thread), so a
//     program stuck in a loop cannot leak output into the next test;
//   * stops waiting for a test after the time limit, and catches crashes, System.exit and
//     runaway printing, reporting each test separately.
// Some runners (Compiler Explorer) do not allow extra threads. The harness then runs the tests
// one after another on its own thread; a test that never ends is stopped by the runner itself.
//
// prepareForHarness() renames the student's main to codelabMain (so the harness is the only main
// in the file, whichever class a runner would pick) and System.exit to CodeLabTestHarness.exit.
// Because it comes after the student's imports, it only uses fully qualified class names.
//
// Output, one line per test:  @@CODELAB|index|status|milliseconds|base64(stdout)|base64(stderr)
// where status is OK, CRASH, TIMEOUT, OUTPUT or EXIT:<code>, then a final @@CODELAB-END line.

export const STUDENT_MAIN = 'codelabMain';

export const HARNESS_CLASS = 'CodeLabTestHarness';

export const HARNESS_SOURCE = `
class CodeLabTestHarness {
    static final java.io.PrintStream REAL_OUT = System.out;
    static final InheritableThreadLocal<Box> BOX = new InheritableThreadLocal<>();
    static final int OUTPUT_LIMIT = 64 * 1024;
    static final int ERROR_LIMIT = 16 * 1024;

    static final class Box {
        final java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        final java.io.ByteArrayOutputStream err = new java.io.ByteArrayOutputStream();
        java.io.InputStream in;
        volatile boolean overflow;
    }

    @SuppressWarnings("serial")
    static final class Overflow extends Error {
        Overflow() { super("printed too much", null, false, false); }
    }

    @SuppressWarnings("serial")
    static final class ExitTrap extends Error {
        final int status;
        ExitTrap(int status) { super("System.exit(" + status + ")", null, false, false); this.status = status; }
    }

    static final class RoutedOut extends java.io.OutputStream {
        final boolean error;
        RoutedOut(boolean error) { this.error = error; }
        @Override public void write(int b) { write(new byte[] {(byte) b}, 0, 1); }
        @Override public void write(byte[] b, int off, int len) {
            Box box = BOX.get();
            if (box == null) return;
            java.io.ByteArrayOutputStream target = error ? box.err : box.out;
            int limit = error ? ERROR_LIMIT : OUTPUT_LIMIT;
            int room = limit - target.size();
            if (len > room) {
                target.write(b, off, Math.max(room, 0));
                if (!error) { box.overflow = true; throw new Overflow(); }
                return;
            }
            target.write(b, off, len);
        }
    }

    static final class RoutedIn extends java.io.InputStream {
        @Override public int read() throws java.io.IOException {
            Box box = BOX.get();
            return box == null ? -1 : box.in.read();
        }
        @Override public int read(byte[] b, int off, int len) throws java.io.IOException {
            Box box = BOX.get();
            return box == null ? -1 : box.in.read(b, off, len);
        }
        @Override public int available() throws java.io.IOException {
            Box box = BOX.get();
            return box == null ? 0 : box.in.available();
        }
    }

    /** The student's System.exit(n) calls land here, and end only that test. */
    public static void exit(int status) {
        throw new ExitTrap(status);
    }

    /**
     * The exit status if a test ended with System.exit, otherwise null. The student's classes load
     * their own copy of this class, so the ExitTrap they throw is recognised by its name.
     */
    static Integer exitStatus(Throwable problem) {
        if (problem == null || !problem.getClass().getName().equals("CodeLabTestHarness$ExitTrap")) return null;
        java.util.regex.Matcher number = java.util.regex.Pattern.compile("-?\\\\d+").matcher(String.valueOf(problem.getMessage()));
        return number.find() ? Integer.valueOf(number.group()) : 0;
    }

    static String b64(java.io.ByteArrayOutputStream bytes) {
        return java.util.Base64.getEncoder().encodeToString(bytes.toByteArray());
    }

    public static void main(String[] ignored) throws Exception {
        java.nio.charset.Charset utf8 = java.nio.charset.StandardCharsets.UTF_8;
        java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.InputStreamReader(System.in, utf8));
        String mainClass = reader.readLine().trim();
        long limitMillis = Long.parseLong(reader.readLine().trim());
        int count = Integer.parseInt(reader.readLine().trim());
        byte[][] inputs = new byte[count][];
        for (int i = 0; i < count; i++) {
            inputs[i] = java.util.Base64.getDecoder().decode(reader.readLine().trim());
        }

        System.setOut(new java.io.PrintStream(new RoutedOut(false), true, utf8));
        System.setErr(new java.io.PrintStream(new RoutedOut(true), true, utf8));
        System.setIn(new RoutedIn());
        java.net.URL[] classPath = { new java.io.File(".").toURI().toURL() };
        boolean threadsAllowed = true;
        for (int i = 0; i < count; i++) {
            Box box = new Box();
            box.in = new java.io.ByteArrayInputStream(inputs[i]);
            Throwable[] failure = new Throwable[1];
            Runnable body = () -> {
                BOX.set(box);
                try {
                    ClassLoader loader = new java.net.URLClassLoader(classPath, ClassLoader.getPlatformClassLoader());
                    java.lang.reflect.Method main = Class.forName(mainClass, true, loader).getDeclaredMethod("codelabMain", String[].class);
                    main.setAccessible(true);
                    main.invoke(null, (Object) new String[0]);
                } catch (java.lang.reflect.InvocationTargetException e) {
                    failure[0] = e.getCause();
                } catch (Throwable e) {
                    failure[0] = e;
                } finally {
                    System.out.flush();
                    BOX.remove();
                }
            };
            long start = System.nanoTime();
            boolean stillRunning = false;
            if (threadsAllowed) {
                // 8 MB of stack: deep enough for recursion, small enough for any runner.
                Thread test = new Thread(null, body, "main", 8L << 20);
                test.setDaemon(true);
                try {
                    test.start();
                    test.join(limitMillis);
                    stillRunning = test.isAlive();
                } catch (Throwable noThreads) {
                    threadsAllowed = false;
                }
            }
            if (!threadsAllowed) {
                body.run();
            }
            long millis = (System.nanoTime() - start) / 1_000_000;

            String status;
            Throwable problem = failure[0];
            if (stillRunning) {
                status = "TIMEOUT";
            } else if (box.overflow || problem instanceof Overflow) {
                status = "OUTPUT";
            } else if (exitStatus(problem) != null) {
                int code = exitStatus(problem);
                status = code == 0 ? "OK" : "EXIT:" + code;
            } else if (problem != null) {
                status = "CRASH";
                java.io.PrintStream trace = new java.io.PrintStream(box.err, true, utf8);
                trace.print("Exception in thread \\"main\\" ");
                problem.printStackTrace(trace);
            } else {
                status = "OK";
            }
            REAL_OUT.println("@@CODELAB|" + i + "|" + status + "|" + millis + "|" + b64(box.out) + "|" + b64(box.err));
            REAL_OUT.flush();
        }
        REAL_OUT.println("@@CODELAB-END");
        REAL_OUT.flush();
        Runtime.getRuntime().halt(0);
    }
}
`;

/**
 * Applies transform() only to code, never to comments or to string and char literals, so that
 * a message such as "main(" printed by the program is left alone.
 */
export function mapCode(source, transform) {
  let out = '';
  let code = '';
  let i = 0;
  const flushCode = () => { out += transform(code); code = ''; };
  while (i < source.length) {
    let end = -1;
    if (source.startsWith('//', i)) {
      end = source.indexOf('\n', i);
      if (end < 0) end = source.length;
    } else if (source.startsWith('/*', i)) {
      end = source.indexOf('*/', i + 2);
      end = end < 0 ? source.length : end + 2;
    } else if (source.startsWith('"""', i)) {
      end = source.indexOf('"""', i + 3);
      end = end < 0 ? source.length : end + 3;
    } else if (source[i] === '"' || source[i] === "'") {
      let j = i + 1;
      while (j < source.length && source[j] !== source[i] && source[j] !== '\n') {
        j += source[j] === '\\' ? 2 : 1;
      }
      end = Math.min(j + 1, source.length);
    }
    if (end >= 0) {
      flushCode();
      out += source.slice(i, end);
      i = end;
    } else {
      code += source[i];
      i += 1;
    }
  }
  flushCode();
  return out;
}

/**
 * Makes the student's code ready to run with the harness, without moving any line:
 * drops a package line, drops "public" from top-level classes (runners use a fixed file name),
 * renames main to codelabMain and System.exit to CodeLabTestHarness.exit.
 */
export function prepareForHarness(code) {
  return mapCode(code, (piece) => piece
    .replace(/^([ \t]*)package\s+[\w.]+\s*;/m, '$1')
    .replace(/^public\s+((?:(?:final|abstract|sealed|non-sealed|strictfp)\s+)*)(class|interface|enum|record)\b/gm, '$1$2')
    .replace(/\bSystem\s*\.\s*exit\s*\(/g, 'CodeLabTestHarness.exit(')
    .replace(/(?<![\w$])main(\s*)\(/g, `${STUDENT_MAIN}$1(`));
}

/** Undoes the renames in compiler messages, so students see their own names. */
export function restoreNames(message) {
  return message.replaceAll(STUDENT_MAIN, 'main').replaceAll('CodeLabTestHarness.exit', 'System.exit');
}

/**
 * Finds the class that declares main, e.g. "Main" or "Solution": the last type declared before
 * the first "static void main(". Returns null when there is no main method.
 */
export function findMainClass(code) {
  const mainAt = code.search(/\bstatic\s+void\s+main\s*\(/);
  if (mainAt < 0) return null;
  const declaration = /\b(?:class|interface|enum|record)\s+([A-Za-z_$][\w$]*)/g;
  let name = null;
  let match;
  while ((match = declaration.exec(code)) !== null && match.index < mainAt) {
    name = match[1];
  }
  return name;
}

function toBase64(text) {
  const bytes = new TextEncoder().encode(text);
  let binary = '';
  bytes.forEach((b) => { binary += String.fromCharCode(b); });
  return btoa(binary);
}

function fromBase64(encoded) {
  const binary = atob(encoded);
  return new TextDecoder().decode(Uint8Array.from(binary, (c) => c.charCodeAt(0)));
}

/** The harness's standard input: main class, time limit, number of tests, then each input. */
export function harnessInput(mainClass, limitMillis, inputs) {
  return [mainClass, String(limitMillis), String(inputs.length), ...inputs.map(toBase64)].join('\n') + '\n';
}

/** Reads the harness's output back into one result per test (null where a test did not report). */
export function parseHarnessOutput(output, count) {
  const results = Array.from({ length: count }, () => null);
  let finished = false;
  for (const line of output.split('\n')) {
    if (line === '@@CODELAB-END') {
      finished = true;
    } else if (line.startsWith('@@CODELAB|')) {
      const [, index, status, millis, out, err] = line.split('|');
      results[Number(index)] = { status, timeMs: Number(millis), stdout: fromBase64(out ?? ''), stderr: fromBase64(err ?? '') };
    }
  }
  return { results, finished };
}
