package common;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Json {
    private Json() {}

    public static Map<String, Object> parseObject(String input) {
        Object value = new Parser(input).parse();
        if (value instanceof Map<?, ?> map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> result = (Map<String, Object>) map;
            return result;
        }
        throw new IllegalArgumentException("La respuesta no es un objeto JSON.");
    }

    public static String stringify(Object value) {
        StringBuilder output = new StringBuilder();
        write(value, output);
        return output.toString();
    }

    private static void write(Object value, StringBuilder output) {
        if (value == null) {
            output.append("null");
        } else if (value instanceof String text) {
            output.append('"');
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                switch (c) {
                    case '"' -> output.append("\\\"");
                    case '\\' -> output.append("\\\\");
                    case '\b' -> output.append("\\b");
                    case '\f' -> output.append("\\f");
                    case '\n' -> output.append("\\n");
                    case '\r' -> output.append("\\r");
                    case '\t' -> output.append("\\t");
                    default -> {
                        if (c < 0x20) output.append(String.format("\\u%04x", (int) c));
                        else output.append(c);
                    }
                }
            }
            output.append('"');
        } else if (value instanceof Number || value instanceof Boolean) {
            output.append(value);
        } else if (value instanceof Map<?, ?> map) {
            output.append('{');
            boolean first = true;
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (!first) output.append(',');
                first = false;
                write(String.valueOf(entry.getKey()), output);
                output.append(':');
                write(entry.getValue(), output);
            }
            output.append('}');
        } else if (value instanceof Iterable<?> values) {
            output.append('[');
            boolean first = true;
            for (Object item : values) {
                if (!first) output.append(',');
                first = false;
                write(item, output);
            }
            output.append(']');
        } else {
            throw new IllegalArgumentException("Tipo no compatible con JSON.");
        }
    }

    private static final class Parser {
        private final String input;
        private int index;

        Parser(String input) {
            this.input = input;
        }

        Object parse() {
            Object value = value();
            whitespace();
            if (index != input.length()) fail();
            return value;
        }

        private Object value() {
            whitespace();
            if (index >= input.length()) return fail();
            return switch (input.charAt(index)) {
                case '{' -> object();
                case '[' -> array();
                case '"' -> string();
                case 't' -> literal("true", Boolean.TRUE);
                case 'f' -> literal("false", Boolean.FALSE);
                case 'n' -> literal("null", null);
                default -> number();
            };
        }

        private Map<String, Object> object() {
            index++;
            Map<String, Object> result = new LinkedHashMap<>();
            whitespace();
            if (take('}')) return result;
            do {
                whitespace();
                if (index >= input.length() || input.charAt(index) != '"') return fail();
                String key = string();
                whitespace();
                if (!take(':')) return fail();
                result.put(key, value());
                whitespace();
                if (take('}')) return result;
            } while (take(','));
            return fail();
        }

        private List<Object> array() {
            index++;
            List<Object> result = new ArrayList<>();
            whitespace();
            if (take(']')) return result;
            do {
                result.add(value());
                whitespace();
                if (take(']')) return result;
            } while (take(','));
            return fail();
        }

        private String string() {
            index++;
            StringBuilder result = new StringBuilder();
            while (index < input.length()) {
                char c = input.charAt(index++);
                if (c == '"') return result.toString();
                if (c == '\\') {
                    if (index >= input.length()) return fail();
                    char escaped = input.charAt(index++);
                    switch (escaped) {
                        case '"', '\\', '/' -> result.append(escaped);
                        case 'b' -> result.append('\b');
                        case 'f' -> result.append('\f');
                        case 'n' -> result.append('\n');
                        case 'r' -> result.append('\r');
                        case 't' -> result.append('\t');
                        case 'u' -> result.append(unicode());
                        default -> { return fail(); }
                    }
                } else {
                    if (c < 0x20) return fail();
                    result.append(c);
                }
            }
            return fail();
        }

        private char unicode() {
            if (index + 4 > input.length()) return fail();
            try {
                char result = (char) Integer.parseInt(input.substring(index, index + 4), 16);
                index += 4;
                return result;
            } catch (NumberFormatException e) {
                return fail();
            }
        }

        private Object number() {
            int start = index;
            take('-');
            digits();
            if (take('.')) digits();
            if (take('e') || take('E')) {
                if (!take('+')) take('-');
                digits();
            }
            if (start == index) return fail();
            try {
                return Double.valueOf(input.substring(start, index));
            } catch (NumberFormatException e) {
                return fail();
            }
        }

        private void digits() {
            int start = index;
            while (index < input.length() && Character.isDigit(input.charAt(index))) index++;
            if (start == index) fail();
        }

        private Object literal(String token, Object result) {
            if (!input.startsWith(token, index)) return fail();
            index += token.length();
            return result;
        }

        private boolean take(char expected) {
            if (index < input.length() && input.charAt(index) == expected) {
                index++;
                return true;
            }
            return false;
        }

        private void whitespace() {
            while (index < input.length() && Character.isWhitespace(input.charAt(index))) index++;
        }

        private <T> T fail() {
            throw new IllegalArgumentException("JSON no valido en la posicion " + index + ".");
        }
    }
}
