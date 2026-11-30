package com.codelab.grading;

import com.codelab.source.JavaTokenizer;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SafetyScannerTest {

    private static List<SafetyScanner.Issue> scan(String source) {
        return SafetyScanner.scan(JavaTokenizer.tokenize(source));
    }

    @Test
    void allowsNormalStudentPrograms() {
        assertThat(scan("""
                import java.util.*;
                import java.io.*;
                public class Main {
                    public static void main(String[] args) throws IOException {
                        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
                        Scanner sc = new Scanner(System.in);
                        List<Integer> marks = new ArrayList<>();
                        System.out.println(Math.max(1, 2) + " " + String.format("%.2f", 1.5));
                        String path = "File Runtime"; // words in strings and comments are fine: File
                        System.exit(0);
                    }
                }
                """)).isEmpty();
    }

    @Test
    void blocksFileNetworkAndProcessAccess() {
        assertThat(scan("new java.io.FileReader(\"/etc/passwd\");")).extracting(SafetyScanner.Issue::word).contains("FileReader");
        assertThat(scan("import java.net.Socket;")).extracting(SafetyScanner.Issue::word).contains("java.net.Socket");
        assertThat(scan("import java.nio.file.*;")).isNotEmpty();
        assertThat(scan("Runtime.getRuntime().exec(\"rm -rf /\");")).extracting(SafetyScanner.Issue::word).contains("Runtime");
        assertThat(scan("new ProcessBuilder(\"sh\").start();")).isNotEmpty();
    }

    @Test
    void blocksReflectionAndServerSettings() {
        assertThat(scan("Class.forName(\"x\");")).extracting(SafetyScanner.Issue::word).contains("forName");
        assertThat(scan("String s = System.getenv(\"DB_PASSWORD\");")).extracting(SafetyScanner.Issue::word)
                .contains("System.getenv");
        assertThat(scan("Object o = String.class.getDeclaredMethod(\"x\");")).isNotEmpty();
    }

    @Test
    void cannotBeFooledByUnicodeEscapes() {
        assertThat(scan("\\u0052untime.getRuntime();")).extracting(SafetyScanner.Issue::word).contains("Runtime");
    }

    @Test
    void doesNotFlagInnocentLookalikes() {
        assertThat(scan("Planet sun = new Planet(); int jdk = 1; String fileName = \"a\"; obj.load();")).isEmpty();
    }

    @Test
    void reportsTheLineNumber() {
        List<SafetyScanner.Issue> issues = scan("class A {\n  void f() {\n    Thread t = null;\n  }\n}");

        assertThat(issues).hasSize(1);
        assertThat(issues.get(0).line()).isEqualTo(3);
        assertThat(issues.get(0).toString()).startsWith("Line 3: 'Thread' is not allowed");
    }
}
