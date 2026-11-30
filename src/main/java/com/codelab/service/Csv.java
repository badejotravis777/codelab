package com.codelab.service;

/** Writes CSV (comma-separated values) safely. */
final class Csv {

    private Csv() {
    }

    static void line(StringBuilder out, String... values) {
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                out.append(',');
            }
            out.append(escape(values[i]));
        }
        out.append("\r\n");
    }

    /**
     * Quotes values that contain commas, quotes or line breaks. Also defuses "CSV injection":
     * Excel treats a cell starting with = + - or @ as a formula, so a student named
     * "=HYPERLINK(...)" could otherwise plant a malicious link in the lecturer's spreadsheet.
     */
    static String escape(String value) {
        String text = value == null ? "" : value;
        if (!text.isEmpty() && "=+-@\t\r".indexOf(text.charAt(0)) >= 0 && !text.matches("-?\\d+(\\.\\d+)?")) {
            text = "'" + text;
        }
        if (text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r")) {
            text = "\"" + text.replace("\"", "\"\"") + "\"";
        }
        return text;
    }
}
