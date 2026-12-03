package mywords.hybrid;

import java.util.Arrays;

public final class OutputParser {
    private static final String[] INTENTS = {"INVITE", "CHECK_PLAN", "EXPRESS_WISH", "REQUEST_ACTION",
            "ASK_DETAIL", "ASK_PERMISSION", "OFFER_HELP", "GIVE_INFORMATION", "EXPRESS_FEELING",
            "ACCEPT", "DECLINE"};

    public enum Kind { STANDARD, DIRECT, EXPANSION }

    public record Candidate(String intent, String text, Kind kind) {
        public Candidate(String intent, String text) {
            this(intent, text, Kind.STANDARD);
        }
    }
    public record Output(String action, Candidate[] candidates, String prompt) {
        public Output {
            candidates = candidates.clone();
        }

        @Override
        public Candidate[] candidates() {
            return candidates.clone();
        }
    }

    public static final class InvalidOutput extends Exception {
        private InvalidOutput() {
            super("The provider reply does not match MyWords response version 1.");
        }
    }

    public Output parse(String json) throws InvalidOutput {
        return parse(json, false);
    }

    Output parse(String json, boolean allowV1Roles) throws InvalidOutput {
        if (json == null || json.length() > 8192) throw new InvalidOutput();
        Cursor cursor = new Cursor(json);
        cursor.expect('{');
        int seen = 0;
        String action = null;
        Candidate[] candidates = null;
        String prompt = null;
        do {
            String field = cursor.string();
            cursor.expect(':');
            int flag = switch (field) {
                case "version" -> { cursor.expect('1'); yield 1; }
                case "action" -> { action = cursor.string(); yield 2; }
                case "candidates" -> { candidates = candidates(cursor, allowV1Roles); yield 4; }
                case "prompt" -> {
                    if (!cursor.literal("null")) prompt = line(cursor.string());
                    yield 8;
                }
                default -> throw new InvalidOutput();
            };
            if ((seen & flag) != 0) throw new InvalidOutput();
            seen |= flag;
        } while (cursor.take(','));
        cursor.expect('}');
        if (seen != 15 || !cursor.ended()) throw new InvalidOutput();
        boolean valid = switch (action) {
            case "suggest" -> candidates.length > 0 && prompt == null;
            case "clarify" -> candidates.length == 0 && prompt != null;
            case "fallback" -> candidates.length == 0;
            default -> false;
        };
        if (!valid) throw new InvalidOutput();
        if (candidates.length > 0) {
            Kind first = candidates[0].kind();
            if (first == Kind.EXPANSION) throw new InvalidOutput();
            Kind afterFirst = first == Kind.DIRECT ? Kind.EXPANSION : Kind.STANDARD;
            for (int i = 1; i < candidates.length; i++) {
                if (candidates[i].kind() != afterFirst) throw new InvalidOutput();
            }
        }
        return new Output(action, candidates, prompt);
    }

    private Candidate[] candidates(Cursor cursor, boolean allowV1Roles) throws InvalidOutput {
        cursor.expect('[');
        if (cursor.take(']')) return new Candidate[0];
        Candidate[] values = new Candidate[3];
        int count = 0;
        do {
            if (count == values.length) throw new InvalidOutput();
            values[count++] = candidate(cursor, allowV1Roles);
        } while (cursor.take(','));
        cursor.expect(']');
        return Arrays.copyOf(values, count);
    }

    private Candidate candidate(Cursor cursor, boolean allowV1Roles) throws InvalidOutput {
        cursor.expect('{');
        String intent = null;
        String text = null;
        Kind kind = Kind.STANDARD;
        do {
            String field = cursor.string();
            cursor.expect(':');
            if (field.equals("intent") && intent == null) intent = cursor.string();
            else if (field.equals("text") && text == null) text = line(cursor.string());
            else if (field.equals("kind") && allowV1Roles && kind == Kind.STANDARD) {
                kind = switch (cursor.string()) {
                    case "DIRECT" -> Kind.DIRECT;
                    case "EXPANSION" -> Kind.EXPANSION;
                    default -> throw new InvalidOutput();
                };
            } else throw new InvalidOutput();
        } while (cursor.take(','));
        cursor.expect('}');
        if (text == null) throw new InvalidOutput();
        for (String allowed : INTENTS) {
            if (allowed.equals(intent)) return new Candidate(intent, text, kind);
        }
        throw new InvalidOutput();
    }

    private static String line(String value) throws InvalidOutput {
        if (value.isBlank() || value.codePointCount(0, value.length()) > 180
                || value.codePoints().noneMatch(Character::isLetterOrDigit)) throw new InvalidOutput();
        for (int i = 0; i < value.length();) {
            int cp = value.codePointAt(i);
            if (Character.isISOControl(cp) || Character.getType(cp) == Character.FORMAT || cp == 0x2028 || cp == 0x2029
                    || cp >= 0xD800 && cp <= 0xDFFF) throw new InvalidOutput();
            i += Character.charCount(cp);
        }
        return value.strip();
    }

    private static final class Cursor {
        private final String value;
        private int index;
        Cursor(String value) { this.value = value; }

        boolean literal(String expected) {
            space();
            if (!value.startsWith(expected, index)) return false;
            index += expected.length();
            return true;
        }

        boolean take(char ch) {
            return literal(String.valueOf(ch));
        }

        void expect(char ch) throws InvalidOutput {
            if (!take(ch)) throw new InvalidOutput();
        }

        boolean ended() {
            space();
            return index == value.length();
        }

        private void space() {
            while (index < value.length() && " \t\r\n".indexOf(value.charAt(index)) >= 0) index++;
        }

        String string() throws InvalidOutput {
            expect('"');
            StringBuilder text = new StringBuilder();
            while (index < value.length()) {
                char ch = value.charAt(index++);
                if (ch == '"') return text.toString();
                if (ch < 32) throw new InvalidOutput();
                text.append(ch == '\\' ? escape() : ch);
            }
            throw new InvalidOutput();
        }

        private char escape() throws InvalidOutput {
            if (index == value.length()) throw new InvalidOutput();
            char ch = value.charAt(index++);
            return switch (ch) {
                case '"', '\\', '/' -> ch;
                case 'b' -> '\b';
                case 'f' -> '\f';
                case 'n' -> '\n';
                case 'r' -> '\r';
                case 't' -> '\t';
                case 'u' -> unicode();
                default -> throw new InvalidOutput();
            };
        }

        private char unicode() throws InvalidOutput {
            int result = 0;
            for (int i = 0; i < 4; i++) {
                if (index == value.length()) throw new InvalidOutput();
                int digit = "0123456789abcdefABCDEF".indexOf(value.charAt(index++));
                if (digit < 0) throw new InvalidOutput();
                result = result * 16 + (digit < 16 ? digit : digit - 6);
            }
            return (char) result;
        }
    }
}
