package property_images;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

/** Small JSON codec for the dependency-free example's REST boundary. */
final class Json {
    private final String text;
    private int pos;

    private Json(String text) { this.text = text; }

    static Object parse(String text) {
        Json parser = new Json(text);
        Object value = parser.value();
        parser.space();
        if (parser.pos != text.length()) throw new IllegalArgumentException("Trailing JSON content");
        return value;
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> object(Object value) {
        if (!(value instanceof Map)) throw new IllegalArgumentException("Expected JSON object");
        return (Map<String, Object>) value;
    }

    static String stringify(Object value) {
        if (value == null) return "null";
        if (value instanceof String s) {
            StringBuilder out = new StringBuilder("\"");
            for (char c : s.toCharArray()) {
                switch (c) {
                    case '"' -> out.append("\\\"");
                    case '\\' -> out.append("\\\\");
                    case '\n' -> out.append("\\n");
                    case '\r' -> out.append("\\r");
                    case '\t' -> out.append("\\t");
                    default -> {
                        if (c < 32) out.append(String.format("\\u%04x", (int) c));
                        else out.append(c);
                    }
                }
            }
            return out.append('"').toString();
        }
        if (value instanceof Map<?, ?> map) {
            var fields = new ArrayList<String>();
            map.forEach((k, v) -> fields.add(stringify(k.toString()) + ":" + stringify(v)));
            return "{" + String.join(",", fields) + "}";
        }
        if (value instanceof Iterable<?> values) {
            var items = new ArrayList<String>();
            values.forEach(v -> items.add(stringify(v)));
            return "[" + String.join(",", items) + "]";
        }
        if (value instanceof Number || value instanceof Boolean) return value.toString();
        throw new IllegalArgumentException("Unsupported JSON value");
    }

    private void space() {
        while (pos < text.length() && " \r\n\t".indexOf(text.charAt(pos)) >= 0) pos++;
    }

    private boolean take(char c) {
        space();
        if (pos < text.length() && text.charAt(pos) == c) { pos++; return true; }
        return false;
    }

    private void expect(char c) {
        if (!take(c)) throw new IllegalArgumentException("Expected '" + c + "' at " + pos);
    }

    private Object value() {
        space();
        if (pos >= text.length()) throw new IllegalArgumentException("Incomplete JSON");
        char c = text.charAt(pos);
        if (c == '"') return string();
        if (take('{')) {
            Map<String, Object> map = new LinkedHashMap<>();
            if (take('}')) return map;
            do { space(); String key = string(); expect(':'); map.put(key, value()); } while (take(','));
            expect('}'); return map;
        }
        if (take('[')) {
            var list = new ArrayList<Object>();
            if (take(']')) return list;
            do { list.add(value()); } while (take(','));
            expect(']'); return list;
        }
        for (String literal : new String[]{"true", "false", "null"}) {
            if (text.startsWith(literal, pos)) {
                pos += literal.length();
                return literal.equals("null") ? null : Boolean.valueOf(literal);
            }
        }
        int start = pos;
        while (pos < text.length() && "-+0123456789.eE".indexOf(text.charAt(pos)) >= 0) pos++;
        String number = text.substring(start, pos);
        if (!number.matches("-?(0|[1-9][0-9]*)(\\.[0-9]+)?([eE][+-]?[0-9]+)?"))
            throw new IllegalArgumentException("Invalid JSON number at " + start);
        return new java.math.BigDecimal(number);
    }

    private String string() {
        expect('"');
        StringBuilder out = new StringBuilder();
        while (pos < text.length()) {
            char c = text.charAt(pos++);
            if (c == '"') return out.toString();
            if (c < 32) throw new IllegalArgumentException("Control character in JSON string");
            if (c == '\\') {
                if (pos >= text.length()) break;
                c = text.charAt(pos++);
                switch (c) {
                    case '"', '\\', '/' -> out.append(c);
                    case 'b' -> out.append('\b');
                    case 'f' -> out.append('\f');
                    case 'n' -> out.append('\n');
                    case 'r' -> out.append('\r');
                    case 't' -> out.append('\t');
                    case 'u' -> {
                        if (pos + 4 > text.length()) throw new IllegalArgumentException("Incomplete unicode escape");
                        out.append((char) Integer.parseInt(text.substring(pos, pos + 4), 16)); pos += 4;
                    }
                    default -> throw new IllegalArgumentException("Invalid JSON escape");
                }
            } else out.append(c);
        }
        throw new IllegalArgumentException("Unterminated JSON string");
    }
}
