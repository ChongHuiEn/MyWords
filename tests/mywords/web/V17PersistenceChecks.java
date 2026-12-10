package mywords.web;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import mywords.app.DemoData;
import mywords.exception.InvalidInputException;
import mywords.storage.FileManager;

/** Run write and reload in separate JVMs with the same isolated test directory. */
public final class V17PersistenceChecks {
    private final BrowserApp app;

    private V17PersistenceChecks(Path data) throws Exception {
        FileManager files = new FileManager(data.toString());
        files.loadAll();
        DemoData.createIfEmpty(files);
        app = new BrowserApp(files, null, BrowserApp.LOCAL_ONLY, null, true, null);
    }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[1]);
        V17PersistenceChecks test = new V17PersistenceChecks(root.resolve("data"));
        Path identity = root.resolve("fictional-test-identity");
        if (args[0].equals("write")) {
            String token = test.app.run("demo", new BrowserForm(""), "").cookie();
            Files.writeString(identity, token);
            test.write(token);
        } else {
            test.reload(Files.readString(identity));
        }
        System.out.println("Verified " + args[0] + " in JVM " + ProcessHandle.current().pid());
    }

    private void write(String token) throws Exception {
        call(token, "v17-settings", "name=Fictional+Mei&gender=f&hair=tudung&glasses=false&locale=zh&size=largest"
                + "&intro=true&ai=true&voice=true&aiRevision=0&voiceRevision=0");
        expect(app.allowsTranscription(token) && app.allowsVoice(token), "Saved consent was not applied.");
        call(token, "v17-settings", "ai=false&voice=false&aiRevision=0&voiceRevision=0");
        expect(!app.allowsTranscription(token) && !app.allowsVoice(token), "Withdrawal did not take effect.");
        call(token, "v17-save", "text=" + encode("请给我 kopi O | kurang manis."));
        call(token, "v17-save", "text=" + encode("请给我 kopi O | kurang manis."));
        for (int i = 0; i < 6; i++) call(token, "v17-recent", "text=Fictional+" + i);
        call(token, "v17-word-save", "term=roti+planta&meaning=");
        String state = call(token, "v17-state", "");
        String id = state.split("\"words\":\\[\\{\"id\":\"")[1].split("\"")[0];
        call(token, "v17-word-save", "id=" + id + "&term=roti+planta&meaning=Fictional+breakfast");
        call(token, "v17-word-delete", "id=starter-3");
        for (int i = 1; i <= 5; i++) {
            call(token, "partner-add", "name=Fictional+Contact+" + i
                    + "&role=Friend&category=Family&phone=%2B1202555011" + i);
        }
        String plan = call(token, "v17-contacts", "");
        String first = firstContact(plan);
        String next = plan.split("\"next\":\"")[1].split("\"")[0];
        expect(!next.isEmpty(), "Java did not supply next contact.");
        call(token, "call-target", "partner=" + next);
        expect(!firstContact(call(token, "v17-contacts", "")).equals(first), "Main target did not change.");
        try {
            call(token, "partner-add", "name=Fictional+Overflow&role=Friend&category=Family&phone=%2B12025550119");
            throw new AssertionError("Allowed a sixth contact.");
        } catch (mywords.exception.StorageFullException expected) {
            expect(call(token, "v17-contacts", "").contains("\"atCapacity\":true"), "Capacity not reported.");
        }
        try {
            call(token, "v17-settings", "locale=invalid");
            throw new AssertionError("Accepted invalid locale.");
        } catch (InvalidInputException expected) {
            // Expected Java validation.
        }
    }

    private void reload(String token) throws Exception {
        String state = call(token, "v17-state", "");
        for (String value : new String[]{"Fictional Mei", "tudung", "\"glasses\":false", "\"ai\":false",
                "\"voice\":false", "\"locale\":\"zh\"", "largest", "请给我 kopi O | kurang manis.",
                "roti planta", "Fictional breakfast", "Fictional 5"}) {
            expect(state.contains(value), "Did not reload: " + value);
        }
        expect(state.indexOf("kurang manis") == state.lastIndexOf("kurang manis"), "Duplicate save.");
        expect(!state.contains("Ah Ma") && !state.contains("Fictional 0"), "Deleted or expired data returned.");
        String other = app.run("demo", new BrowserForm(""), "").cookie();
        String plan = call(token, "v17-contacts", "");
        expect(plan.split("\"contacts\":")[1].startsWith("[{") && plan.indexOf("Fictional Contact 2") < plan.indexOf("Fictional Contact 1"),
                "Main contact did not restore.");
        String delete = firstContact(plan);
        call(token, "partner-delete", "partner=" + delete);
        expect(!call(token, "v17-contacts", "").contains("Fictional Contact 2"), "Deleted contact returned.");
        expect(call(other, "v17-contacts", "").contains("\"contacts\":[]"), "Contacts leaked across guests.");
        String otherState = call(other, "v17-state", "");
        expect(!otherState.contains("Fictional") && !otherState.contains("roti planta"), "Guest data leaked.");
        try {
            call(other, "v17-word-delete", "id=" + state.split("\"words\":\\[\\{\"id\":\"")[1].split("\"")[0]);
            throw new AssertionError("Allowed cross-guest edit.");
        } catch (InvalidInputException expected) {
            // Expected Java validation.
        }
    }

    private String call(String token, String action, String body) throws Exception {
        expect(BrowserV1.accepts(action), "V17 HTTP allowlist excludes " + action);
        return app.run(action, new BrowserForm(body), token).json();
    }

    private static String firstContact(String plan) {
        return plan.split("\"contacts\":\\[\\{\"id\":\"")[1].split("\"")[0];
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static void expect(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
