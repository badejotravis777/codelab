package com.codelab.grading;

/**
 * Where a program starts: the file name the compiler needs and the class whose {@code main} we run.
 *
 * @param packageName   e.g. {@code "lab1"}, or empty when there is no {@code package} line
 * @param fileClassName the class the file must be named after ({@code Main} needs {@code Main.java})
 * @param mainClassName the class that contains {@code public static void main(String[] args)}
 */
public record EntryPoint(String packageName, String fileClassName, String mainClassName) {

    public String fileName() {
        return fileClassName + ".java";
    }

    /** The full name the {@code java} command needs, e.g. {@code lab1.Main}. */
    public String qualifiedMainClass() {
        return packageName.isEmpty() ? mainClassName : packageName + "." + mainClassName;
    }
}
