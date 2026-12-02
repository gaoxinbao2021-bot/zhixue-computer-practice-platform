package cn.zhixue.platform.service;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Minimal MySQL script splitter supporting quoted strings, comments and DELIMITER directives. */
public final class SqlScriptSplitter {
    private static final Pattern DELIMITER = Pattern.compile("(?i)^\\s*DELIMITER\\s+(\\S+)\\s*$");

    private SqlScriptSplitter() {}

    public static List<String> split(String script, int maxStatements) {
        if (script == null || script.isBlank()) return List.of();
        List<String> statements = new ArrayList<>();
        String delimiter = ";";
        StringBuilder current = new StringBuilder();
        String[] lines = script.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);
        for (String line : lines) {
            Matcher matcher = DELIMITER.matcher(line);
            if (matcher.matches()) {
                if (!current.toString().isBlank()) {
                    appendSplit(current.toString(), delimiter, statements);
                    current.setLength(0);
                }
                delimiter = matcher.group(1);
                if (delimiter.length() > 8) throw new IllegalArgumentException("DELIMITER 长度不能超过8个字符");
            } else {
                current.append(line).append('\n');
                List<String> extracted = extractCompleted(current, delimiter);
                statements.addAll(extracted);
                if (statements.size() > maxStatements) throw new IllegalArgumentException("SQL 语句数量超过限制");
            }
        }
        if (!current.toString().isBlank()) {
            String tail = stripComments(current.toString()).trim();
            if (!tail.isEmpty()) statements.add(tail);
        }
        if (statements.size() > maxStatements) throw new IllegalArgumentException("SQL 语句数量超过限制");
        return statements.stream().map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    private static void appendSplit(String text, String delimiter, List<String> out) {
        StringBuilder buffer = new StringBuilder(text);
        out.addAll(extractCompleted(buffer, delimiter));
        String tail = stripComments(buffer.toString()).trim();
        if (!tail.isEmpty()) out.add(tail);
    }

    private static List<String> extractCompleted(StringBuilder source, String delimiter) {
        List<String> result = new ArrayList<>();
        int start = 0;
        char quote = 0;
        boolean lineComment = false;
        boolean blockComment = false;
        for (int i = 0; i < source.length(); i++) {
            char c = source.charAt(i);
            char next = i + 1 < source.length() ? source.charAt(i + 1) : 0;
            if (lineComment) {
                if (c == '\n') lineComment = false;
                continue;
            }
            if (blockComment) {
                if (c == '*' && next == '/') { blockComment = false; i++; }
                continue;
            }
            if (quote != 0) {
                if (c == '\\') { i++; continue; }
                if (c == quote) {
                    if (next == quote) { i++; continue; }
                    quote = 0;
                }
                continue;
            }
            if (c == '-' && next == '-' && (i + 2 >= source.length() || Character.isWhitespace(source.charAt(i + 2)))) {
                lineComment = true; i++; continue;
            }
            if (c == '#') { lineComment = true; continue; }
            if (c == '/' && next == '*') { blockComment = true; i++; continue; }
            if (c == '\'' || c == '"' || c == '`') { quote = c; continue; }
            if (source.indexOf(delimiter, i) == i) {
                String part = source.substring(start, i);
                String cleaned = stripComments(part).trim();
                if (!cleaned.isEmpty()) result.add(cleaned);
                i += delimiter.length() - 1;
                start = i + 1;
            }
        }
        String tail = source.substring(start);
        source.setLength(0);
        source.append(tail);
        return result;
    }

    private static String stripComments(String sql) {
        StringBuilder out = new StringBuilder();
        char quote = 0;
        boolean line = false, block = false;
        for (int i = 0; i < sql.length(); i++) {
            char c = sql.charAt(i);
            char next = i + 1 < sql.length() ? sql.charAt(i + 1) : 0;
            if (line) { if (c == '\n') { line = false; out.append(c); } continue; }
            if (block) { if (c == '*' && next == '/') { block = false; i++; } continue; }
            if (quote != 0) {
                out.append(c);
                if (c == '\\' && i + 1 < sql.length()) out.append(sql.charAt(++i));
                else if (c == quote) { if (next == quote) out.append(sql.charAt(++i)); else quote = 0; }
                continue;
            }
            if (c == '-' && next == '-' && (i + 2 >= sql.length() || Character.isWhitespace(sql.charAt(i + 2)))) { line = true; i++; }
            else if (c == '#') line = true;
            else if (c == '/' && next == '*') { block = true; i++; }
            else { out.append(c); if (c == '\'' || c == '"' || c == '`') quote = c; }
        }
        return out.toString();
    }
}
