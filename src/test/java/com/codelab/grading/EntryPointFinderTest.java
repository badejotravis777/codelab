package com.codelab.grading;

import com.codelab.source.JavaTokenizer;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EntryPointFinderTest {

    private static EntryPoint find(String source) throws Exception {
        return EntryPointFinder.find(JavaTokenizer.tokenize(source));
    }

    @Test
    void findsAPublicClassWithMain() throws Exception {
        EntryPoint entry = find("public class Hello { public static void main(String[] args) {} }");

        assertThat(entry.fileName()).isEqualTo("Hello.java");
        assertThat(entry.qualifiedMainClass()).isEqualTo("Hello");
    }

    @Test
    void handlesHelperClassesNestedClassesAndClassLiterals() throws Exception {
        EntryPoint entry = find("""
                import java.util.*;
                class Helper { static int twice(int x) { return x * 2; } }
                public final class Solution {
                    static class Inner { void main() {} }
                    public static void main(String... args) {
                        System.out.println(Solution.class.getSimpleName());
                    }
                }
                """);

        assertThat(entry.fileClassName()).isEqualTo("Solution");
        assertThat(entry.mainClassName()).isEqualTo("Solution");
    }

    @Test
    void supportsPackagesAndNonPublicClasses() throws Exception {
        EntryPoint entry = find("package lab.one; class Main { static public void main(String[] a) {} }");

        assertThat(entry.fileName()).isEqualTo("Main.java");
        assertThat(entry.qualifiedMainClass()).isEqualTo("lab.one.Main");
    }

    @Test
    void explainsWhenMainIsMissing() {
        assertThatThrownBy(() -> find("public class Main { void run() {} }"))
                .hasMessageContaining("No main method found");
        assertThatThrownBy(() -> find("int x = 5;"))
                .hasMessageContaining("No class found");
    }
}
