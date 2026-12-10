package mywords.web;

import java.io.IOException;
import java.util.Arrays;
import mywords.exception.InvalidInputException;
import mywords.exception.StorageFullException;
import static mywords.web.BrowserForm.quote;

/** V17's profile-wide data. These records are never eligible for AI prompt reuse. */
final class V17Data {
    private static final String SETTINGS = "V17_SETTINGS";
    private static final String WORD = "V17_WORD";
    private static final String SAVED = "V17_SAVED";
    private static final String RECENT = "V17_RECENT";
    private static final String REVISION = "(0|[A-Za-z0-9_-]{32})";
    private static final int MAX_WORDS = 50;
    private static final int MAX_SAVED = 30;
    private static final int MAX_RECENT = 5;
    private final BrowserRecords records;

    V17Data(BrowserRecords records) {
        this.records = records;
    }

    String[] settings(String id) {
        return records.get(SETTINGS, id, id);
    }

    String locale(String id) {
        String[] row = settings(id);
        return row == null ? "en" : row[9].split(":", -1)[0];
    }

    static void validateStored(String[] row) throws InvalidInputException {
        if (SETTINGS.equals(row[0]) && (!row[8].matches("[01]{4}")
                || !row[9].matches("(en|ms|zh):(regular|large|largest)(:" + REVISION + ":" + REVISION + ")?"))) {
            throw new InvalidInputException("Check the V17 settings record in browser.txt.");
        }
    }

    private static String[] layout(String[] row) {
        String[] parts = row == null ? new String[]{"en", "regular"} : row[9].split(":", -1);
        // Existing settings records contain just the locale and text size.
        return parts.length == 4 ? parts : new String[]{parts[0], parts[1], "0", "0"};
    }

    static final class ConsentChanged extends InvalidInputException {
        ConsentChanged() { super("Consent changed. Review the setting and try again."); }
    }

    private static String emergencyText(String name, String locale) {
        return switch (locale) {
            case "ms" -> "Helo, ini " + name + ". Saya kena strok dan susah bercakap. Saya perlukan bantuan sekarang.";
            case "zh" -> "你好，我是 " + name + "。我中风了，说话不方便。我现在需要帮忙。";
            default -> "Hello, this is " + name + ". I had a stroke and can't speak well. I need help now.";
        };
    }

    static boolean aiAllowed(String[] row, boolean legacy) {
        return row == null ? legacy : row[8].charAt(0) == '1';
    }

    static boolean voiceAllowed(String[] row) {
        return row != null && row[8].charAt(1) == '1';
    }

    String handle(String action, String id, BrowserForm form)
            throws IOException, InvalidInputException, StorageFullException {
        switch (action) {
            case "v17-settings" -> saveSettings(id, form);
            case "v17-word-save", "v17-word-delete" -> changeWords(action, id, form);
            case "v17-save" -> sentence(id, SAVED, MAX_SAVED, form, false);
            case "v17-recent" -> sentence(id, RECENT, MAX_RECENT, form, true);
            default -> throw new InvalidInputException("Unknown V17 settings or data action.");
        }
        return state(id, "");
    }

    private void saveSettings(String id, BrowserForm form)
            throws IOException, InvalidInputException, StorageFullException {
        String[] row = settings(id);
        if (row == null) row = new String[]{SETTINGS, id, id, "", "", "#E9B48E", "bun", "#1E1A17", "0010", "en:regular"};
        if (form.has("name")) row[3] = form.text("name", 30, true);
        if (form.has("gender")) row[4] = option(form, "gender", "m", "f");
        if (form.has("skin")) row[5] = option(form, "skin", "#F7D7BF", "#E9B48E", "#C68863", "#8D5A3B");
        if (form.has("hair")) row[6] = option(form, "hair", "short", "long", "bun", "tudung", "little");
        if (form.has("color")) row[7] = option(form, "color", "#1E1A17", "#5A3A22", "#A7A7A7", "#8C2F39", "#2D6E7E");
        if ("tudung".equals(row[6])) row[4] = "f";
        char[] flags = row[8].toCharArray();
        String[] layout = layout(row);
        String[] scopes = {"ai", "voice"};
        for (int i = 0; i < scopes.length; i++) {
            String scope = scopes[i];
            if (form.has(scope)) setConsent(flags, layout, i, option(form, scope, "true", "false").equals("true"),
                    form.get(scope + "Revision"));
        }
        if (form.has("glasses")) flags[2] = option(form, "glasses", "true", "false").equals("true") ? '1' : '0';
        if (form.has("intro")) flags[3] = option(form, "intro", "true", "false").equals("true") ? '1' : '0';
        if (flags[3] == '1' && (row[3].isEmpty() || row[4].isEmpty())) {
            throw new InvalidInputException("Enter your name and choose your avatar first.");
        }
        if (form.has("locale")) layout[0] = option(form, "locale", "en", "ms", "zh");
        if (form.has("size")) layout[1] = option(form, "size", "regular", "large", "largest");
        storeSettings(row, flags, layout);
    }

    void saveAiConsent(String[] row, boolean enabled, String revision)
            throws IOException, InvalidInputException, StorageFullException {
        char[] flags = row[8].toCharArray();
        String[] layout = layout(row);
        setConsent(flags, layout, 0, enabled, revision);
        storeSettings(row, flags, layout);
    }

    private static void setConsent(char[] flags, String[] layout, int scope, boolean enabled, String revision)
            throws ConsentChanged {
        int revisionIndex = scope + 2;
        if (!layout[revisionIndex].equals(revision)) throw new ConsentChanged();
        flags[scope] = enabled ? '1' : '0';
        // A withdrawal invalidates every grant based on the prior revision, even if already off.
        if (!enabled) layout[revisionIndex] = BrowserRecords.token();
    }

    private void storeSettings(String[] row, char[] flags, String[] layout) throws IOException, StorageFullException {
        row[8] = new String(flags);
        row[9] = String.join(":", layout);
        records.put(row);
    }

    private static String option(BrowserForm form, String field, String... allowed) throws InvalidInputException {
        String value = form.get(field);
        for (String item : allowed) if (item.equals(value)) return value;
        throw new InvalidInputException("Check " + field + ".");
    }

    private void sentence(String id, String type, int cap, BrowserForm form, boolean moveToFront)
            throws IOException, InvalidInputException, StorageFullException {
        String text = form.get("text").strip();
        if (text.isEmpty() || text.length() > 500 || text.codePoints().anyMatch(ch ->
                Character.isISOControl(ch) && ch != '\r' && ch != '\n' && ch != '\t')) {
            throw new InvalidInputException("Check text (500 characters maximum).");
        }
        String[][] previous = records.list(type, id, cap);
        String[][] next = new String[cap][];
        int count = 0;
        for (String[] row : previous) if (!moveToFront && text.equals(row[3])) return;
        next[count++] = BrowserRecords.row(type, id, BrowserRecords.token(), text);
        for (String[] row : previous) {
            if (count == cap) break;
            if (!text.equals(row[3])) next[count++] = row;
        }
        records.replace(id, type, Arrays.copyOf(next, count));
    }

    private String[][] words(String id) {
        String[][] rows = records.list(WORD, id, MAX_WORDS + 1);
        if (rows.length == 0) {
            return new String[][]{
                BrowserRecords.row(WORD, id, "starter-1", "Boboi", "my youngest son"),
                BrowserRecords.row(WORD, id, "starter-2", "kopi O", "black coffee with sugar"),
                BrowserRecords.row(WORD, id, "starter-3", "Ah Ma", "my grandmother")
            };
        }
        // An empty marker distinguishes intentionally deleting all words from a first visit.
        return rows[0][2].equals("empty") ? new String[0][] : rows;
    }

    private void changeWords(String action, String id, BrowserForm form)
            throws IOException, InvalidInputException, StorageFullException {
        String key = form.text("id", 32, false);
        String[][] previous = words(id);
        int index = -1;
        for (int i = 0; i < previous.length; i++) if (previous[i][2].equals(key)) index = i;
        boolean delete = action.equals("v17-word-delete");
        if (index < 0 && (!key.isEmpty() || delete)) throw new InvalidInputException("This word no longer exists.");
        String[][] next = new String[MAX_WORDS][];
        int count = 0;
        if (index < 0) next[count++] = word(id, BrowserRecords.token(), form);
        for (int i = 0; i < previous.length && count < MAX_WORDS; i++) {
            if (i == index) {
                if (!delete) next[count++] = word(id, key, form);
            } else {
                next[count++] = previous[i];
            }
        }
        if (count == 0) next[count++] = BrowserRecords.row(WORD, id, "empty");
        records.replace(id, WORD, Arrays.copyOf(next, count));
    }

    private static String[] word(String id, String key, BrowserForm form) throws InvalidInputException {
        return BrowserRecords.row(WORD, id, key, form.text("term", 40, true), form.text("meaning", 80, false));
    }

    String[] saved(String id) {
        return texts(records.list(SAVED, id, MAX_SAVED));
    }

    private static String[] texts(String[][] rows) {
        String[] texts = new String[rows.length];
        for (int i = 0; i < rows.length; i++) texts[i] = rows[i][3];
        return texts;
    }

    String state(String id, String consentScope) {
        StringBuilder json = new StringBuilder("{");
        if (!consentScope.isEmpty()) json.append("\"consentScope\":").append(quote(consentScope)).append(',');
        String[] row = settings(id);
        String[] layout = layout(row);
        json.append("\"aiRevision\":").append(quote(layout[2]))
                .append(",\"voiceRevision\":").append(quote(layout[3])).append(",\"settings\":");
        if (row == null) {
            json.append("null");
        } else {
            json.append("{\"name\":").append(quote(row[3])).append(",\"gender\":").append(quote(row[4]))
                .append(",\"look\":{\"skin\":").append(quote(row[5])).append(",\"hair\":").append(quote(row[6]))
                .append(",\"color\":").append(quote(row[7])).append(",\"glasses\":").append(row[8].charAt(2) == '1')
                .append("},\"introDone\":").append(row[8].charAt(3) == '1')
                .append(",\"ai\":").append(aiAllowed(row, false)).append(",\"voice\":").append(voiceAllowed(row))
                .append(",\"locale\":").append(quote(layout[0])).append(",\"size\":").append(quote(layout[1])).append('}');
        }
        String name = row == null || row[3].isEmpty() ? "Mei" : row[3];
        json.append(",\"emergencyText\":").append(quote(emergencyText(name, locale(id))));
        json.append(",\"saved\":").append(BrowserHybridResponse.strings(saved(id)))
            .append(",\"recent\":").append(BrowserHybridResponse.strings(texts(records.list(RECENT, id, MAX_RECENT))))
            .append(",\"words\":[");
        String[][] rows = words(id);
        for (int i = 0; i < rows.length; i++) {
            if (i > 0) json.append(',');
            json.append("{\"id\":").append(quote(rows[i][2])).append(",\"w\":").append(quote(rows[i][3]))
                .append(",\"m\":").append(quote(rows[i][4])).append('}');
        }
        return json.append("],\"chips\":")
                .append(BrowserHybridResponse.strings(chips(rows, locale(id)))).append('}').toString();
    }

    private static String[] chips(String[][] rows, String locale) {
        String[] defaults = V17Phrases.shortcuts(locale);
        String[] result = new String[rows.length + defaults.length];
        int count = 0;
        for (String[] row : rows) count = addChip(result, count, row[3]);
        for (String shortcut : defaults) count = addChip(result, count, shortcut);
        return Arrays.copyOf(result, count);
    }

    private static int addChip(String[] chips, int count, String value) {
        for (int i = 0; i < count; i++) if (chips[i].equals(value)) return count;
        chips[count++] = value;
        return count;
    }
}
