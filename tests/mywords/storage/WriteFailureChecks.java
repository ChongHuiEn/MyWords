package mywords.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import mywords.app.AppController;
import mywords.app.DemoData;
import mywords.logic.MemoryManager;
import mywords.logic.SuggestionService;

public final class WriteFailureChecks {
    public static void main(String[] args) throws Exception {
        Path data = Files.createTempDirectory("mywords-write-failure-");
        FileManager files = new FileManager(data.toString());
        DemoData.createIfEmpty(files);
        Path profiles = data.resolve("profiles.txt");
        Path users = data.resolve("users.txt");
        Path last = data.resolve("feedback.txt");
        String beforeProfiles = Files.readString(profiles);
        String beforeUsers = Files.readString(users);
        String beforeFeedback = Files.readString(last);
        int count = files.getProfiles().length;
        Files.delete(last);
        Files.createDirectory(last);
        try {
            new AppController(files, null, new MemoryManager(), new SuggestionService())
                    .createProfile("Fictional Failed Write", "Plain", "Friendly");
            throw new AssertionError("Accepted a directory in place of a data file.");
        } catch (IOException expected) {
            if (files.getProfiles().length != count) throw new AssertionError("Memory was not restored.");
            if (!Files.readString(profiles).equals(beforeProfiles) || !Files.readString(users).equals(beforeUsers)) {
                throw new AssertionError("Failed save published earlier files.");
            }
        }
        Files.delete(last);
        Files.writeString(last, beforeFeedback);
        FileManager restarted = new FileManager(data.toString());
        restarted.loadAll();
        if (restarted.getProfiles().length != count) throw new AssertionError("Failed profile survived a fresh load.");
        System.out.println("Core file pre-publication failure verified.");
    }
}
