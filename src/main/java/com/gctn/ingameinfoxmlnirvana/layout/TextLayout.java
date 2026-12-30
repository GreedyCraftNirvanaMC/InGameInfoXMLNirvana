package com.gctn.ingameinfoxmlnirvana.layout;

import java.util.ArrayList;
import java.util.List;

final class TextLayout {
    private static final String ESCAPED = "<>[]/\\";
    private final String line;
    private int cursor;

    private TextLayout(String line) {
        this.line = line;
    }

    static Layout parse(String source) {
        Layout layout = new Layout();
        Alignment anchor = Alignment.TOPLEFT;
        int number = 0;
        for (String raw : source.lines().toList()) {
            number++;
            TextLayout parser = new TextLayout(raw);
            try {
                if (raw.startsWith("<")) {
                    int end = raw.indexOf('>');
                    if (end > 0) {
                        String name = Alignment.normalize(raw.substring(1, end));
                        for (Alignment candidate : Alignment.values()) {
                            if (name.equals(candidate.key())) {
                                anchor = candidate;
                                parser.cursor = end + 1;
                                break;
                            }
                        }
                    }
                }
                List<Expression> values = parser.sequence(0);
                if (!values.isEmpty()) layout.add(anchor, values);
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Line " + number + ", column " + (parser.cursor + 1) + ": " + e.getMessage(), e);
            }
        }
        return layout;
    }

    private boolean take(char expected) {
        if (cursor == line.length() || line.charAt(cursor) != expected) return false;
        cursor++;
        return true;
    }

    private void require(char expected) {
        if (!take(expected)) throw new IllegalArgumentException("Expected '" + expected + "'");
    }

    private List<Expression> sequence(int depth) {
        LayoutCodec.checkDepth(depth);
        List<Expression> result = new ArrayList<>();
        StringBuilder literal = new StringBuilder();
        while (cursor < line.length()) {
            char c = line.charAt(cursor);
            if (depth > 0 && "/[]".indexOf(c) >= 0) break;
            cursor++;
            if (c == '<') {
                flush(result, literal);
                result.add(function(depth + 1));
            } else if (c == '\\' && cursor < line.length() && ESCAPED.indexOf(line.charAt(cursor)) >= 0) {
                literal.append(line.charAt(cursor++));
            } else {
                literal.append(c);
            }
        }
        flush(result, literal);
        return result;
    }

    private static void flush(List<Expression> result, StringBuilder literal) {
        if (!literal.isEmpty()) {
            result.add(Expression.literal(Function.STR, literal.toString()));
            literal.setLength(0);
        }
    }

    private Expression function(int depth) {
        int start = cursor;
        while (cursor < line.length() && "[>".indexOf(line.charAt(cursor)) < 0) cursor++;
        String name = line.substring(start, cursor);
        if (name.isEmpty()) throw new IllegalArgumentException("Missing tag name");
        if (take('>')) return Expression.literal(Function.VAR, name);
        Function type = Function.find(name);
        List<Expression> args = new ArrayList<>();
        group(args, depth);
        require('>');
        if (type.simple() && args.size() == 1 && args.getFirst().type() == Function.STR) {
            return Expression.literal(type, args.getFirst().text());
        }
        return Expression.call(type, args);
    }

    private void group(List<Expression> args, int depth) {
        require('[');
        do {
            List<Expression> parts = sequence(depth);
            args.add(switch (parts.size()) {
                case 0 -> Expression.literal(Function.STR, "");
                case 1 -> parts.getFirst();
                default -> Expression.call(Function.CONCAT, parts);
            });
        } while (take('/'));
        // 旧版条件的返回值放在内层方括号，例如 <if[<daytime>[Day/Night]]>。
        if (cursor < line.length() && line.charAt(cursor) == '[') group(args, depth + 1);
        require(']');
    }

    static String write(Layout layout) {
        StringBuilder result = new StringBuilder();
        for (Alignment anchor : Alignment.values()) {
            if (layout.lines(anchor).isEmpty()) continue;
            result.append('<').append(anchor.key()).append('>');
            for (List<Expression> line : layout.lines(anchor)) {
                int start = result.length();
                for (Expression value : line) append(result, value);
                // 纯空行在 TXT 格式中会被跳过，显式保留 XML 或 JSON 中的空字符串。
                if (result.length() == start) result.append("<str[]>");
                result.append('\n');
            }
        }
        return result.toString();
    }

    private static void append(StringBuilder out, Expression value) {
        Function type = value.type();
        if (type.simple()) {
            if (value.text().contains("\n") || value.text().contains("\r")) {
                throw new IllegalArgumentException("TXT does not support multiline literals");
            }
            if (type == Function.VAR) out.append('<');
            for (char c : value.text().toCharArray()) {
                if (ESCAPED.indexOf(c) >= 0) out.append('\\');
                out.append(c);
            }
            if (type == Function.VAR) out.append('>');
            return;
        }

        out.append('<').append(type.key()).append('[');
        int split = switch (type) {
            case IF -> 1;
            case MAX, MIN -> value.args().size() == 4 ? 2 : -1;
            default -> -1;
        };
        for (int i = 0; i < value.args().size(); i++) {
            if (i == split) out.append('[');
            else if (i > 0) out.append('/');
            append(out, value.args().get(i));
        }
        if (split >= 0) out.append(']');
        out.append("]>");
    }
}
