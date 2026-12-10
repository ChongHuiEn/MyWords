package mywords.web;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Locale;
import mywords.exception.InvalidInputException;
import mywords.model.Suggestion;

/** Bounded, deliberately non-persistent choice state for one guest conversation. */
final class V17Turn {
    private static final int MAX_RETRIES = 2;
    private final String[] dismissed = new String[12];
    private int dismissedCount;
    private int retries;
    private String partner = "";
    private String keywords = "";
    private boolean online;
    private boolean common;

    void begin(String partner, String keywords, boolean retry, boolean canShare, String previous,
               String current, Suggestion[] choices) throws InvalidInputException {
        if (retry) {
            requireCurrent(previous, current);
            if (!this.partner.equals(partner) || !this.keywords.equals(keywords)
                    || !canShare || !online || retries == MAX_RETRIES) {
                throw new InvalidInputException("Edit your words to try another sentence.");
            }
            for (Suggestion choice : choices) dismiss(choice.getText());
            retries++;
        } else {
            if (!this.partner.equals(partner) || !this.keywords.equals(keywords)) {
                Arrays.fill(dismissed, null);
                dismissedCount = 0;
            }
            retries = 0;
        }
        this.partner = partner;
        this.keywords = keywords;
        online = false;
        common = false;
    }

    void publish(boolean online, boolean common) {
        this.online = online;
        this.common = common;
    }

    boolean online() { return online; }
    boolean common() { return common; }
    boolean canRetry() { return online && retries < MAX_RETRIES; }

    void dismiss(String text) {
        if (dismissed(text)) return;
        if (dismissedCount == dismissed.length) {
            System.arraycopy(dismissed, 1, dismissed, 0, dismissed.length - 1);
            dismissedCount--;
        }
        dismissed[dismissedCount++] = key(text);
    }

    boolean dismissed(String text) {
        String key = key(text);
        for (int i = 0; i < dismissedCount; i++) if (dismissed[i].equals(key)) return true;
        return false;
    }

    Suggestion[] visible(Suggestion[] current) {
        Suggestion[] kept = new Suggestion[current.length];
        int count = 0;
        for (Suggestion choice : current) if (!dismissed(choice.getText())) kept[count++] = choice;
        return Arrays.copyOf(kept, count);
    }

    static void requireCurrent(String previous, String current) throws InvalidInputException {
        if (current.isEmpty() || !current.equals(previous)) {
            throw new InvalidInputException("These suggestions have changed. Request them again.");
        }
    }

    private static String key(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFC).toLowerCase(Locale.ROOT)
                .strip().replaceAll("\\s+", " ").replaceAll("[.。!！]+$", "");
    }
}
