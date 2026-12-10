package mywords.web;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import mywords.app.DemoData;
import mywords.storage.FileManager;

public final class V17ContactDeletionChecks {
    public static void main(String[] args) throws Exception {
        for (boolean primary : new boolean[]{true, false}) check(primary);
        System.out.println("Primary and secondary contact delete, failed write, reload, cleanup and repeat passed.");
    }

    private static void check(boolean primary) throws Exception {
        Path root = Files.createTempDirectory("mywords-contact-delete-");
        FileManager files = new FileManager(root.toString());
        DemoData.createIfEmpty(files);
        BrowserApp app = browser(files);
        String token = call(app, "", "demo", "").cookie();
        String first = add(app, token, "Fictional Lin", "12025550117");
        String second = add(app, token, "Fictional Ng", "12025550118");
        call(app, token, "call-target", "partner=" + first);
        String target = primary ? first : second;
        String remaining = primary ? second : first;
        Path browserFile = root.resolve("browser.txt");
        Path savedFile = root.resolve("browser-fixture.txt");
        String original = Files.readString(browserFile);
        String core = Files.readString(root.resolve("partners.txt"));

        Files.move(browserFile, savedFile);
        Files.createDirectory(browserFile);
        try {
            delete(app, token, target);
            throw new AssertionError("The obstructed browser file must cause an IOException.");
        } catch (IOException expected) {
            expect(Files.readString(root.resolve("partners.txt")).equals(core), "Core contact escaped the failed write.");
        } finally {
            Files.delete(browserFile);
            Files.move(savedFile, browserFile);
        }
        expect(Files.readString(browserFile).equals(original), "Browser metadata changed on failure.");

        files = reopen(root);
        app = browser(files);
        expect(call(app, token, "v17-contacts", "").json().contains(target), "Contact did not survive a failed delete.");
        String other = call(app, "", "demo", "").cookie();
        delete(app, other, target);
        expect(Files.readString(browserFile).contains("|" + target + "|"), "An unrelated guest deleted the contact.");

        // Retry a previously failed deletion and repeat it against a fresh in-memory store.
        delete(app, token, target);
        app = browser(reopen(root));
        delete(app, token, target);
        expect(!Files.readString(browserFile).contains("|" + target + "|"), "Retry left phone or call metadata.");

        // Separately simulate a legacy interrupted deletion where only the core row was written.
        String orphan = add(app, token, "Fictional Orphan", "12025550119");
        if (primary) call(app, token, "call-target", "partner=" + orphan);
        files = reopen(root);
        String profile = Files.readString(browserFile).lines().filter(line -> line.startsWith("PARTNER|") && line.contains("|" + orphan + "|"))
                .findFirst().orElseThrow().split("\\|")[1];
        files.deletePartner(profile, orphan);
        app = browser(reopen(root));
        delete(app, token, orphan);
        delete(app, token, orphan);
        String rows = Files.readString(browserFile);
        expect(!rows.contains("|" + orphan + "|"), "A phone row or call target survived an orphan cleanup.");
        expect(rows.contains("|" + remaining + "|"), "Retry changed another contact.");

        // Verify normal deletion (including the linked primary row) and idempotence after reload.
        delete(app, token, remaining);
        app = browser(reopen(root));
        delete(app, token, remaining);
        expect(call(app, token, "v17-contacts", "").json().contains("\"contacts\":[]"), "Deleted contacts reappeared.");
        expect(!Files.readString(browserFile).contains("|" + remaining + "|"), "Normal deletion left metadata.");
    }

    private static FileManager reopen(Path root) throws Exception {
        FileManager files = new FileManager(root.toString());
        files.loadAll();
        return files;
    }

    private static BrowserApp browser(FileManager files) throws Exception {
        return new BrowserApp(files, null, BrowserApp.LOCAL_ONLY, null, true, null);
    }

    private static String add(BrowserApp app, String token, String name, String phone) throws Exception {
        return call(app, token, "partner-add", "name=" + name.replace(' ', '+')
                + "&role=Friend&category=Family&phone=" + phone).json().split("\"partnerId\":\"")[1].split("\"")[0];
    }

    private static void delete(BrowserApp app, String token, String partner) throws Exception {
        call(app, token, "partner-delete", "partner=" + partner);
    }

    private static BrowserApp.Reply call(BrowserApp app, String token, String route, String form) throws Exception {
        return app.run(route, new BrowserForm(form), token);
    }

    private static void expect(boolean condition, String detail) {
        if (!condition) throw new AssertionError(detail);
    }
}
