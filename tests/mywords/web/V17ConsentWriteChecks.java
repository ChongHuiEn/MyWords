package mywords.web;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import mywords.app.DemoData;
import mywords.storage.FileManager;

public final class V17ConsentWriteChecks {
    public static void main(String[] args) throws Exception {
        Path root = Files.createTempDirectory("mywords-v17-withdrawal-");
        FileManager files = new FileManager(root.toString());
        DemoData.createIfEmpty(files);
        BrowserApp app = browser(root);
        String cookie = app.run("demo", new BrowserForm(""), "").cookie();
        String scope = scope(app, cookie);
        expect(!scope.equals(cookie) && !scope.isBlank(), "Guest scope must not expose the cookie.");
        String other = app.run("demo", new BrowserForm(""), "").cookie();
        expect(!scope(app, other).equals(scope), "Guests share a withdrawal scope.");

        FileManager legacyFiles = new FileManager(root.toString());
        legacyFiles.loadAll();
        BrowserRecords legacy = new BrowserRecords(legacyFiles);
        String profile = legacy.demoProfile(cookie, false);
        legacy.put("V17_SETTINGS", profile, profile, "Fictional Mei", "f", "#E9B48E", "bun", "#1E1A17", "0011", "ms:large");
        app = browser(root);
        String oldState = app.run("v17-state", new BrowserForm(""), cookie).json();
        expect(oldState.contains("\"locale\":\"ms\",\"size\":\"large\""), "Legacy settings did not load.");
        expect(oldState.contains("\"aiRevision\":\"0\",\"voiceRevision\":\"0\""), "Legacy revisions did not initialize.");

        update(app, cookie, "ai=true&voice=true&aiRevision=0&voiceRevision=0");
        Path data = root.resolve("browser.txt"), backup = root.resolve("fixture-copy");
        Files.move(data, backup);
        Files.createDirectory(data);
        try {
            for (String field : new String[]{"ai", "voice"}) {
                try {
                    update(app, cookie, field + "=false&" + field + "Revision=0");
                    throw new AssertionError("Java acknowledged a failed " + field + " consent write.");
                } catch (IOException expected) {
                    expect(app.allowsTranscription(cookie) && app.allowsVoice(cookie), "Uncommitted Java state changed.");
                    String state = app.run("v17-state", new BrowserForm(""), cookie).json();
                    expect(state.contains("\"aiRevision\":\"0\",\"voiceRevision\":\"0\""), "A failed write changed a revision.");
                }
            }
        } finally {
            Files.delete(data);
            Files.move(backup, data);
        }

        app = browser(root);
        expect(scope(app, cookie).equals(scope), "Same guest lost its withdrawal scope on reload.");
        String paused = app.run("logout", new BrowserForm(""), cookie).cookie();
        cookie = app.run("demo", new BrowserForm(""), paused).cookie();
        expect(scope(app, cookie).equals(scope), "Resuming the same guest lost its pending withdrawal scope.");
        update(app, cookie, "ai=false&aiRevision=0");
        update(app, cookie, "voice=false&voiceRevision=0");
        app = browser(root);
        expect(!app.allowsTranscription(cookie) && !app.allowsVoice(cookie), "Retried withdrawals did not persist.");
        System.out.println("Scoped withdrawal, failed write, retry and reload passed.");
    }

    private static BrowserApp browser(Path root) throws Exception {
        FileManager files = new FileManager(root.toString());
        files.loadAll();
        return new BrowserApp(files, null, BrowserApp.LOCAL_ONLY, null, true, null);
    }

    private static String scope(BrowserApp app, String cookie) throws Exception {
        return app.run("v17-state", new BrowserForm(""), cookie).json()
                .split("\"consentScope\":\"")[1].split("\"")[0];
    }

    private static void update(BrowserApp app, String cookie, String flags) throws Exception {
        app.run("v17-settings", new BrowserForm(flags), cookie);
    }

    private static void expect(boolean ok, String detail) {
        if (!ok) throw new AssertionError(detail);
    }
}
