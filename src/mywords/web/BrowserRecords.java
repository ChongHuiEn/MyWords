package mywords.web;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import mywords.exception.InvalidInputException;
import mywords.exception.StorageFullException;
import mywords.storage.FileManager;

/** Supplemental browser fields. FileManager remains the only writer of application files. */
final class BrowserRecords {
    static final int MAX_RECORDS = FileManager.MAX_BROWSER_RECORDS;
    static final int WIDTH = 10;
    private static final SecureRandom RANDOM = new SecureRandom();
    private final FileManager files;
    private String[][] records = new String[MAX_RECORDS][];
    private int count;

    BrowserRecords(FileManager files) throws IOException, InvalidInputException, StorageFullException {
        this.files = files;
        String[][] stored = files.loadBrowserRecords();
        for (String[] record : stored) V17Data.validateStored(record);
        count = stored.length;
        System.arraycopy(stored, 0, records, 0, count);
    }

    String[] get(String type, String profileId, String id) {
        int index = index(type, profileId, id);
        return index < 0 ? null : records[index].clone();
    }

    String[] byEmail(String email) {
        for (int i = 0; i < count; i++) {
            String[] record = records[i];
            if ("ACCOUNT".equals(record[0]) && record[3].equals(email)) return record.clone();
        }
        return null;
    }

    String demoProfile(String token, boolean paused) {
        if (token == null || token.length() != 32) return null;
        String key = demoKey(token);
        for (int i = 0; i < count; i++) {
            String[] record = records[i];
            if ("V1_GUEST".equals(record[0]) && paused == "paused".equals(record[4])
                    && key.equals(record[3].isEmpty() ? record[2] : record[3])) return record[1];
        }
        return null;
    }

    void saveDemoSession(String profile, String token, boolean paused) throws IOException, StorageFullException {
        String[][] previous = list("V1_GUEST", profile, 1);
        String id = previous.length == 0 ? profile : previous[0][2];
        put("V1_GUEST", profile, id, demoKey(token), paused ? "paused" : "");
    }

    static String demoKey(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }

    String[][] needs(String profileId) {
        String[][] matches = new String[20][];
        int matchesCount = 0;
        for (int i = 0; i < count; i++) {
            String[] record = records[i];
            if ("NEED".equals(record[0]) && record[1].equals(profileId) && matchesCount < matches.length) {
                matches[matchesCount++] = record.clone();
            }
        }
        return java.util.Arrays.copyOf(matches, matchesCount);
    }

    /** All records of one type for one profile (D12: personal words). */
    String[][] list(String type, String profileId, int max) {
        String[][] matches = new String[max][];
        int matchesCount = 0;
        for (int i = 0; i < count; i++) {
            String[] record = records[i];
            if (type.equals(record[0]) && record[1].equals(profileId) && matchesCount < max) {
                matches[matchesCount++] = record.clone();
            }
        }
        return java.util.Arrays.copyOf(matches, matchesCount);
    }

    void put(String... values) throws IOException, StorageFullException {
        putTogether(row(values));
    }

    /** A contact and its initial main target are published in one text-file replacement. */
    void putTogether(String[]... updates) throws IOException, StorageFullException {
        String[][] next = records.clone();
        int nextCount = count;
        for (String[] update : updates) {
            int index = index(update[0], update[1], update[2]);
            if (index < 0) {
                if (nextCount == MAX_RECORDS) throw new StorageFullException("Browser settings storage is full.");
                index = nextCount++;
            }
            next[index] = update;
        }
        files.saveBrowserRecords(java.util.Arrays.copyOf(next, nextCount));
        records = next;
        count = nextCount;
    }

    void remove(String type, String profileId, String id) throws IOException {
        int index = index(type, profileId, id);
        if (index < 0) return;
        String[][] next = records.clone();
        System.arraycopy(records, index + 1, next, index, count - index - 1);
        next[count - 1] = null;
        files.saveBrowserRecords(java.util.Arrays.copyOf(next, count - 1));
        records = next;
        count--;
    }

    /** Removes contact and call-target rows in the same commit as the core partner. */
    void deletePartner(String profile, String partner, boolean hasCore) throws IOException, InvalidInputException {
        String[][] next = new String[MAX_RECORDS][];
        int nextCount = 0;
        for (int i = 0; i < count; i++) {
            String[] row = records[i];
            boolean target = ("PARTNER".equals(row[0]) && partner.equals(row[2]))
                    || ("CALL".equals(row[0]) && partner.equals(row[3]));
            if (!profile.equals(row[1]) || !target) next[nextCount++] = row;
        }
        String[][] snapshot = java.util.Arrays.copyOf(next, nextCount);
        if (hasCore) files.deletePartner(profile, partner, snapshot);
        else if (nextCount != count) files.saveBrowserRecords(snapshot);
        records = next;
        count = nextCount;
    }

    static String[] row(String... values) {
        String[] row = new String[WIDTH];
        java.util.Arrays.fill(row, "");
        System.arraycopy(values, 0, row, 0, values.length);
        return row;
    }

    /** Replace one profile's bounded list in one file write. */
    void replace(String profile, String type, String[][] replacement) throws IOException, StorageFullException {
        String[][] next = new String[MAX_RECORDS][];
        int nextCount = 0;
        for (int i = 0; i < count; i++) {
            String[] current = records[i];
            if (!type.equals(current[0]) || !profile.equals(current[1])) next[nextCount++] = current;
        }
        if (nextCount + replacement.length > next.length) {
            throw new StorageFullException("Browser settings storage is full.");
        }
        System.arraycopy(replacement, 0, next, nextCount, replacement.length);
        nextCount += replacement.length;
        files.saveBrowserRecords(java.util.Arrays.copyOf(next, nextCount));
        records = next;
        count = nextCount;
    }

    private int index(String type, String profileId, String id) {
        for (int i = 0; i < count; i++) {
            String[] record = records[i];
            if (type.equals(record[0]) && profileId.equals(record[1]) && id.equals(record[2])) return i;
        }
        return -1;
    }

    static String token() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String passwordHash(String password) throws GeneralSecurityException {
        String salt = token();
        return salt + ":" + Base64.getUrlEncoder().encodeToString(derive(password, salt));
    }

    static boolean passwordMatches(String password, String stored) throws GeneralSecurityException {
        int separator = stored.indexOf(':');
        if (separator < 0 || password.length() > 120) return false;
        byte[] actual = derive(password, stored.substring(0, separator));
        byte[] expected = Base64.getUrlDecoder().decode(stored.substring(separator + 1));
        return MessageDigest.isEqual(actual, expected);
    }

    private static byte[] derive(String password, String salt) throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(),
                Base64.getUrlDecoder().decode(salt), 600_000, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } finally {
            spec.clearPassword();
        }
    }
}
