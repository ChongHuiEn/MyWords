package mywords.ai;

import java.io.IOException;
import java.util.Arrays;

final class GeminiJson {
    private final String raw;

    private GeminiJson(String raw) {
        this.raw = raw;
    }

    static GeminiJson read(String raw) throws IOException {
        Cursor cursor = new Cursor(raw);
        GeminiJson value = cursor.value();
        cursor.space();
        if (cursor.index != raw.length()) throw invalid();
        return value;
    }

    GeminiJson field(String name) throws IOException {
        Cursor cursor = new Cursor(raw);
        cursor.expect('{');
        GeminiJson found = null;
        if (!cursor.take('}')) {
            do {
                String key = cursor.string();
                cursor.expect(':');
                GeminiJson value = cursor.value();
                if (name.equals(key)) {
                    if (found != null) throw invalid();
                    found = value;
                }
            } while (cursor.take(','));
            cursor.expect('}');
        }
        return found;
    }

    GeminiJson[] items() throws IOException {
        Cursor cursor = new Cursor(raw);
        cursor.expect('[');
        GeminiJson[] values = new GeminiJson[8];
        int count = 0;
        if (!cursor.take(']')) {
            do {
                if (count == 256) throw invalid();
                if (count == values.length) values = Arrays.copyOf(values, count * 2);
                values[count++] = cursor.value();
            } while (cursor.take(','));
            cursor.expect(']');
        }
        return Arrays.copyOf(values, count);
    }

    String string() throws IOException {
        return new Cursor(raw).string();
    }

    static String string(GeminiJson value) throws IOException {
        return value == null ? null : value.string();
    }

    private static IOException invalid() {
        return new IOException("Gemini returned malformed JSON.");
    }

    private static final class Cursor {
        private final String text;
        private int index;

        Cursor(String text) {
            this.text = text;
        }

        GeminiJson value() throws IOException {
            space();
            int start = index;
            skip(0);
            return new GeminiJson(text.substring(start, index));
        }

        void skip(int depth) throws IOException {
            space();
            if (index == text.length() || depth == 24) throw invalid();
            char ch = text.charAt(index);
            if (ch == '"') {
                string();
            } else if (ch == '{' || ch == '[') {
                index++;
                char close = ch == '{' ? '}' : ']';
                if (take(close)) return;
                do {
                    if (ch == '{') {
                        string();
                        expect(':');
                    }
                    skip(depth + 1);
                } while (take(','));
                expect(close);
            } else {
                int start = index;
                while (index < text.length() && " \t\r\n,]}".indexOf(text.charAt(index)) < 0) index++;
                String token = text.substring(start, index);
                if (!(token.equals("true") || token.equals("false") || token.equals("null")
                        || token.matches("-?(0|[1-9][0-9]*)(\\.[0-9]+)?([eE][+-]?[0-9]+)?"))) throw invalid();
            }
        }

        String string() throws IOException {
            expect('"');
            StringBuilder value = new StringBuilder();
            while (index < text.length()) {
                char ch = text.charAt(index++);
                if (ch == '"') return value.toString();
                if (ch < ' ') throw invalid();
                if (ch == '\\') ch = escape();
                value.append(ch);
            }
            throw invalid();
        }

        char escape() throws IOException {
            if (index == text.length()) throw invalid();
            return switch (text.charAt(index++)) {
                case '"' -> '"';
                case '\\' -> '\\';
                case '/' -> '/';
                case 'b' -> '\b';
                case 'f' -> '\f';
                case 'n' -> '\n';
                case 'r' -> '\r';
                case 't' -> '\t';
                case 'u' -> {
                    if (index + 4 > text.length()) throw invalid();
                    String hex = text.substring(index, index + 4);
                    if (!hex.matches("[a-fA-F0-9]{4}")) throw invalid();
                    index += 4;
                    yield (char) Integer.parseInt(hex, 16);
                }
                default -> throw invalid();
            };
        }

        void expect(char ch) throws IOException {
            if (!take(ch)) throw invalid();
        }

        boolean take(char ch) {
            space();
            if (index == text.length() || text.charAt(index) != ch) return false;
            index++;
            return true;
        }

        void space() {
            while (index < text.length() && " \t\r\n".indexOf(text.charAt(index)) >= 0) index++;
        }
    }
}
