package com.codelab.domain;

/** Small text helpers shared by the entities. */
final class Text {

    private Text() {
    }

    /** Cuts text to fit a database column, noting that it was cut. */
    static String limit(String text, int maxLength) {
        if (text == null) {
            return "";
        }
        if (text.length() <= maxLength) {
            return text;
        }
        String note = "\n... (cut short)";
        return text.substring(0, maxLength - note.length()) + note;
    }
}
