package mywords.web;

import java.io.IOException;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.Semaphore;
import mywords.ai.AIHelper;
import mywords.ai.GenerationRequest;
import mywords.ai.V1Trace;
import mywords.app.AppController;
import mywords.app.RequestSnapshot;
import mywords.exception.AIServiceException;
import mywords.exception.InvalidInputException;
import mywords.exception.StorageFullException;
import mywords.hybrid.HybridEngine;
import mywords.hybrid.Language;
import mywords.hybrid.OutputParser;
import mywords.logic.CommunicationRules;
import mywords.logic.FeedbackManager;
import mywords.logic.MemoryManager;
import mywords.logic.SuggestionService;
import mywords.model.Codes;
import mywords.model.CommunicationProfile;
import mywords.model.ConversationPartner;
import mywords.model.Feedback;
import mywords.model.Phrase;
import mywords.model.Suggestion;
import mywords.model.User;
import mywords.storage.FileManager;
import mywords.ui.ReportGenerator;
import static mywords.web.BrowserForm.quote;

/** Browser actions reuse the existing controller and Java domain objects. */
final class BrowserApp {
    private static final String DEMO_PROFILE = "P001";
    private static final String DEMO_EMAIL = "demo@mywords.app";
    private static final String[] TOPICS = {"Toilet", "Eat or Drink", "Healthcare", "Comfort", "Others"};
    private static final String[] CATEGORIES = {"Family", "Friends", "Healthcare", "Others"};
    private static final int MAX_WORDS = 50;
    private static final int V17_CONTACT_LIMIT = 5;
    private static final String[] REJECT_REASONS = {"WRONG_MEANING", "WRONG_TONE", "WRONG_PERSON_CONTEXT", "OTHER_UNSURE", "UNNATURAL"};
    private final AppController controller;
    private final FileManager files;
    private final BrowserRecords records;
    private final BrowserV1 v1;
    private final V17Data v17;
    private final boolean v1Mode;
    private final HybridEngine hybrid;
    private final HybridProvider provider;
    private final HybridVerifier verifier;
    private final MemoryManager memoryManager = new MemoryManager();
    private final Semaphore providerSlot = new Semaphore(1);
    private final Session[] sessions = new Session[20];
    private int sessionCount;

    record Reply(String json, String cookie, int status) {
        Reply(String json) { this(json, null); }
        Reply(String json, String cookie) { this(json, cookie, 200); }
    }

    @FunctionalInterface
    interface HybridProvider {
        String ask(String keywords, Language language) throws AIServiceException;

        default String ask(GenerationRequest request, Language language) throws AIServiceException {
            return ask(request.getKeywords(), language);
        }
    }

    @FunctionalInterface
    interface HybridVerifier {
        boolean[] verify(String originalInput, OutputParser.Candidate[] eligible) throws AIServiceException;
    }

    static final HybridProvider LOCAL_ONLY = (keywords, language) -> null;

    private record HybridRequest(Session session, ConversationPartner partner, String keywords,
                                 String id, HybridEngine.Turn turn, boolean v1,
                                 GenerationRequest memoryRequest, boolean managed, String locale) {}

    private static final class Session {
        final String token;
        final String profile;
        String requestId = "";
        String partnerId = "";
        String keywords = "";
        Suggestion[] choices = new Suggestion[0];
        long revision;
        String v1Turn = "";
        final V17Turn review = new V17Turn();
        String[] v17Manual;
        String locale = "en";
        final String[] canceledV1Turns = new String[12];
        int nextCanceledV1Turn;
        boolean[] rejected = new boolean[0]; // a rejected suggestion cannot be chosen again, the others stay available

        Session(String profile, String token) {
            this.profile = profile;
            this.token = token;
        }
    }

    BrowserApp(FileManager files, AIHelper ai, HybridProvider provider, HybridVerifier verifier,
               boolean communicationOnly, Path vocabularyPath)
            throws IOException, InvalidInputException, StorageFullException {
        this.files = files;
        this.provider = provider;
        this.verifier = verifier;
        v1Mode = communicationOnly;
        hybrid = provider == null ? null : new HybridEngine(communicationOnly
                ? HybridEngine.Routing.COMMUNICATION : HybridEngine.Routing.LOCAL_FIRST);
        records = new BrowserRecords(files);
        v17 = new V17Data(records);
        v1 = new BrowserV1(files, records, vocabularyPath);
        controller = new AppController(files, ai, new MemoryManager(), new SuggestionService());
    }

    Reply run(String action, BrowserForm form, String token)
            throws InvalidInputException, StorageFullException, IOException, GeneralSecurityException {
        if (hybrid != null && "suggest".equals(action)) return hybridSuggestions(form, token, false);
        if (hybrid != null && "v1-suggest".equals(action)) return hybridSuggestions(form, token, true);
        return runLocalAction(action, form, token);
    }

    private synchronized Reply runLocalAction(String action, BrowserForm form, String token)
            throws InvalidInputException, StorageFullException, IOException, GeneralSecurityException {
        Session session = findSession(token);
        switch (action) {
            case "session": return new Reply(session == null ? "{\"user\":null}" : userReply(session.profile));
            case "demo": return v1Mode ? demoV1(session, token) : demo(session);
            case "login": return signIn(form, session, false);
            case "signup": return signIn(form, session, true);
            case "logout":
                if (v1Mode) {
                    if (session == null) return new Reply("{\"user\":null}");
                    String paused = BrowserRecords.token();
                    records.saveDemoSession(session.profile, paused, true);
                    revoke(session);
                    return new Reply("{\"user\":null}", paused);
                }
                revoke(session);
                return new Reply("{\"user\":null}", "");
            default:
                if (session == null) throw new InvalidInputException("Sign in to MyWords first.");
                return new Reply(perform(action, form, session));
        }
    }

    synchronized boolean hasSession(String token) {
        return findSession(token) != null;
    }

    synchronized boolean allowsTranscription(String token) {
        Session session = findSession(token);
        if (session == null) return false;
        try {
            return sharing(files.getProfile(session.profile));
        } catch (InvalidInputException e) {
            return false;
        }
    }

    synchronized boolean allowsVoice(String token) {
        Session session = findSession(token);
        if (session == null) return false;
        String[] settings = v17.settings(session.profile);
        // Archived clients without V17 settings request permission per utterance.
        return settings == null || V17Data.voiceAllowed(settings);
    }

    synchronized String voicePreference(String token) {
        Session session = findSession(token);
        String[] settings = session == null ? null : v17.settings(session.profile);
        return settings == null ? "" : "f".equals(settings[4]) ? "female" : "male";
    }

    private boolean sharing(CommunicationProfile profile) {
        return V17Data.aiAllowed(v17ModeSettings(profile), profile.isAiSharingEnabled());
    }

    private String[] v17ModeSettings(CommunicationProfile profile) {
        return v1Mode ? v17.settings(profile.getProfileId()) : null;
    }

    private Session findSession(String token) {
        for (int i = 0; i < sessionCount; i++) {
            if (sessions[i].token.equals(token)) return sessions[i];
        }
        if (v1Mode && sessionCount < sessions.length) {
            String profile = records.demoProfile(token, false);
            if (profile != null) {
                Session session = new Session(profile, token);
                sessions[sessionCount++] = session;
                return session;
            }
        }
        return null;
    }

    private void revoke(Session session) {
        if (session == null) return;
        for (int i = 0; i < sessionCount; i++) {
            if (sessions[i] == session) {
                sessions[i] = sessions[--sessionCount];
                sessions[sessionCount] = null;
                return;
            }
        }
    }

    private Reply enter(String profile, Session previous) throws InvalidInputException {
        return enter(profile, previous, BrowserRecords.token());
    }

    private Reply enter(String profile, Session previous, String token) throws InvalidInputException {
        String user = userReply(profile);
        revoke(previous);
        if (sessionCount == sessions.length) {
            throw new InvalidInputException("Too many sessions are open. Sign out of another session first.");
        }
        Session session = new Session(profile, token);
        sessions[sessionCount++] = session;
        return new Reply(user, session.token);
    }

    private Reply demoV1(Session previous, String previousToken) throws InvalidInputException, IOException, StorageFullException {
        if (previous != null) return new Reply(userReply(previous.profile), previous.token);
        String paused = records.demoProfile(previousToken, true);
        if (paused != null) {
            String token = BrowserRecords.token();
            records.saveDemoSession(paused, token, false);
            return enter(paused, null, token);
        }
        CommunicationProfile profile = controller.createProfile("Mei (demo)", "Casual rojak", "Friendly");
        String id = profile.getProfileId();
        User speaker = owner(profile);
        controller.createPartner(speaker, id, "FAMILY", "Ah Ma", "Warm");
        controller.createPartner(speaker, id, "FRIENDS", "Fictional friend", "Friendly");
        controller.createPartner(speaker, id, "OTHERS", "Kak Siti (demo)", "Polite");
        records.put("ACCOUNT", id, id, "", "", "Male", "en", "light", "normal");
        String token = BrowserRecords.token();
        records.saveDemoSession(id, token, false);
        return enter(id, null, token);
    }

    private Reply demo(Session previous) throws InvalidInputException, IOException, StorageFullException {
        String[] existing = records.byEmail(DEMO_EMAIL);
        if (existing != null) return enter(existing[1], previous);

        CommunicationProfile profile = null;
        for (CommunicationProfile candidate : files.getProfiles()) {
            if (DEMO_PROFILE.equals(candidate.getProfileId()) && "Mei (demo)".equals(candidate.getDisplayName())) {
                profile = candidate;
                break;
            }
        }
        if (profile == null) {
            profile = controller.createProfile("Mei (demo)", "Casual rojak", "Friendly");
            controller.createPartner(owner(profile), profile.getProfileId(), "FAMILY", "Ah Ma", "Warm");
        }
        User speaker = owner(profile);
        String id = profile.getProfileId();
        boolean hasFriend = false;
        boolean hasOther = false;
        for (ConversationPartner partner : files.getPartners(id)) {
            hasFriend |= "FRIENDS".equals(partner.getContextCode());
            hasOther |= "OTHERS".equals(partner.getContextCode());
        }
        if (!hasFriend) controller.createPartner(speaker, id, "FRIENDS", "Fictional friend", "Friendly");
        if (!hasOther) controller.createPartner(speaker, id, "OTHERS", "Kak Siti (demo)", "Polite");
        records.put("ACCOUNT", id, id, DEMO_EMAIL, "", "Male", "en", "light", "normal");
        return enter(id, previous);
    }

    private Reply signIn(BrowserForm form, Session previous, boolean create)
            throws InvalidInputException, StorageFullException, IOException, GeneralSecurityException {
        String email = form.text("email", 120, true).toLowerCase(Locale.ROOT);
        String password = form.get("password");
        if (!email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+") || password.length() < 6 || password.length() > 120) {
            throw new InvalidInputException("Check your email and enter a password of 6 to 120 characters.");
        }
        String[] account = records.byEmail(email);
        if (create) {
            if (!"yes".equals(form.get("agree"))) throw new InvalidInputException("Please read the privacy note and tick I understand and agree."); // D13
            if (account != null || DEMO_EMAIL.equals(email)) throw new InvalidInputException("This email is already registered.");
            String gender = option(form.get("gender"), "voice preference", "Male", "Female");
            String hash = BrowserRecords.passwordHash(password);
            CommunicationProfile profile = controller.createProfile(form.text("name", 60, true), "Casual rojak", "Friendly");
            String id = profile.getProfileId();
            records.put("ACCOUNT", id, id, email, hash, gender, "en", "light", "normal");
            return enter(id, previous);
        }
        if (account == null || !BrowserRecords.passwordMatches(password, account[4])) {
            throw new InvalidInputException("The email or password is incorrect.");
        }
        return enter(account[1], previous);
    }

    private String perform(String action, BrowserForm form, Session session)
            throws InvalidInputException, StorageFullException, IOException, GeneralSecurityException {
        CommunicationProfile profile = files.getProfile(session.profile);
        return switch (action) {
            case "consent" -> setConsent(profile, form);
            case "profile" -> profileSettings(profile, form);
            case "name" -> rename(profile, form);
            case "password" -> password(profile, form);
            case "partner-add", "partner-edit", "partner-delete" -> partnerAction(action, profile, form);
            case "call-target" -> callTarget(profile, form);
            case "word-add", "word-delete" -> wordAction(action, profile, form);
            case "stats" -> stats(profile.getProfileId());
            case "stats-reset" -> { resetStats(profile.getProfileId()); yield stats(profile.getProfileId()); }
            case "forget-learning" -> forgetLearning(profile);
            case "need-add", "need-edit", "need-delete" -> needAction(action, profile, form);
            case "suggest" -> suggestions(profile, form, session);
            case "decision" -> decision(profile, form, session);
            case "manual" -> manual(profile, form);
            case "phrases" -> phrases(profile, form);
            case "phrase-delete", "phrase-reuse" -> phraseAction(action, profile, form);
            case "feedback" -> feedback(profile, form);
            // A paused guest resumes the same profile with a different session cookie.
            case "v17-state" -> v17.state(profile.getProfileId(),
                    BrowserRecords.demoKey("mywords-v17-withdrawal:" + profile.getProfileId()));
            case "v17-save", "v17-recent", "v17-word-save", "v17-word-delete" ->
                    v17.handle(action, profile.getProfileId(), form);
            case "v17-contacts" -> v17Contacts(profile);
            case "v17-dismiss" -> dismissV17(session, form);
            case "v17-language" -> languageV17(profile, session, form);
            case "v17-settings" -> {
                boolean repeatedGrant = form.checked("ai") && sharing(profile);
                String state = v17.handle(action, profile.getProfileId(), form);
                if (form.has("ai") && !repeatedGrant) invalidatePending(profile.getProfileId());
                yield state;
            }
            case "v1-profile" -> v1.profile(profile.getProfileId(), form);
            case "v1-reject" -> v1Decision(profile, form, session);
            case "v1-undo" -> v1.undo(partner(profile, form), BrowserV1.token(form, "receipt"));
            case "v1-cancel" -> cancelV1(form, session);
            case "v1-feedback" -> v1Feedback(profile, form);
            case "feedback-delete", "feedback-reuse" -> feedbackAction(action, profile, form);
            case "report" -> report(profile, form);
            default -> throw new InvalidInputException("Unknown MyWords action.");
        };
    }

    private String setConsent(CommunicationProfile profile, BrowserForm form)
            throws IOException, InvalidInputException, StorageFullException {
        owner(profile); // Browser sessions are issued to communicator accounts only.
        boolean enabled = form.checked("enabled");
        String[] settings = v17ModeSettings(profile);
        boolean repeatedGrant = enabled && V17Data.aiAllowed(settings, false);
        if (settings != null) {
            v17.saveAiConsent(settings, enabled, form.get("aiRevision"));
        } else {
            saveProfile(profile, profile.getDisplayName(), enabled);
        }
        if (!repeatedGrant) invalidatePending(profile.getProfileId());
        return userReply(profile.getProfileId());
    }

    private void invalidatePending(String profileId) {
        for (int i = 0; i < sessionCount; i++) {
            if (sessions[i].profile.equals(profileId)) sessions[i].revision++;
        }
    }

    private String profileSettings(CommunicationProfile profile, BrowserForm form)
            throws IOException, InvalidInputException, StorageFullException {
        String[] account = account(profile.getProfileId());
        String gender = option(form.get("gender"), "voice preference", "Male", "Female");
        String language = option(form.get("language"), "language", "en", "ms", "zh");
        String theme = option(form.get("theme"), "theme", "dark", "light");
        String font = option(form.get("font"), "text size", "normal", "large", "xlarge");
        String style = form.text("style", 120, true);
        String tone = form.text("tone", 120, true);
        controller.updateProfileSettings(owner(profile), profile.getProfileId(), style, tone);
        records.put("ACCOUNT", account[1], account[2], account[3], account[4], gender, language, theme, font);
        invalidatePending(profile.getProfileId());
        return userReply(profile.getProfileId());
    }

    private String rename(CommunicationProfile profile, BrowserForm form)
            throws IOException, InvalidInputException, StorageFullException {
        saveProfile(profile, form.text("name", 60, true), profile.isAiSharingEnabled());
        return userReply(profile.getProfileId());
    }

    private void saveProfile(CommunicationProfile profile, String name, boolean consent)
            throws IOException, InvalidInputException, StorageFullException {
        files.saveProfile(new CommunicationProfile(profile.getProfileId(), profile.getOwnerUserId(),
                name, profile.getLanguageStyle(), profile.getPreferredTone(), consent));
    }

    private String password(CommunicationProfile profile, BrowserForm form)
            throws InvalidInputException, GeneralSecurityException, StorageFullException, IOException {
        String[] account = account(profile.getProfileId());
        String replacement = form.get("replacement");
        if (!BrowserRecords.passwordMatches(form.get("current"), account[4])) {
            throw new InvalidInputException("The current password is incorrect.");
        }
        if (replacement.length() < 6 || replacement.length() > 120) {
            throw new InvalidInputException("Enter a new password of 6 to 120 characters.");
        }
        account[4] = BrowserRecords.passwordHash(replacement);
        records.put(account);
        return "{\"ok\":true}";
    }

    private String partnerAction(String action, CommunicationProfile profile, BrowserForm form)
            throws IOException, InvalidInputException, StorageFullException {
        String id = profile.getProfileId();
        String partnerId = form.text("partner", 32, false);
        if ("partner-delete".equals(action)) {
            if (partnerId.isEmpty()) throw new InvalidInputException("Choose a contact to remove.");
            boolean hasCore = false;
            for (ConversationPartner person : files.getPartners(id)) {
                if (partnerId.equals(person.getPartnerId())) hasCore = true;
            }
            if (hasCore && v1Mode && !hasPhone(id, partnerId)) {
                throw new InvalidInputException("Choose an emergency contact to remove.");
            }
            if (!v1Mode && !hasCore) files.getPartner(id, partnerId);
            // An absent V17 partner may have already been deleted or left metadata by an older build.
            records.deletePartner(id, partnerId, hasCore);
            return userReply(id);
        }
        String name = form.text("name", 60, true);
        String role = form.text("role", 60, true);
        String phrase = form.text("callPhrase", 300, false);
        String phone = phone(form.text("phone", 24, false));
        String category = option(form.get("category"), "conversation category", CATEGORIES);
        String context = category.toUpperCase(Locale.ROOT);
        String tone = form.text("tone", 120, false);
        if (tone.isEmpty()) tone = "HEALTHCARE".equals(context) ? "Polite" : "Friendly";
        boolean creating = "partner-add".equals(action);
        if (v1Mode && !phone.isEmpty() && (creating || !hasPhone(id, partnerId))
                && contactCount(id) >= V17_CONTACT_LIMIT) {
            throw new StorageFullException("Emergency contacts are full (5).");
        }
        ConversationPartner previous = creating ? null : files.getPartner(id, partnerId);
        ConversationPartner partner;
        if (creating) {
            partner = controller.createPartner(owner(profile), id, context, name, tone);
        } else {
            if (!context.equals(previous.getContextCode())) throw new InvalidInputException("Keep the person's conversation category.");
            partner = new ConversationPartner(partnerId, id, context, name, tone);
            files.savePartner(partner);
        }
        String[] metadata = BrowserRecords.row("PARTNER", id, partner.getPartnerId(), role, phrase, phone);
        try {
            if (records.get("CALL", id, id) == null && !phone.isEmpty()) {
                records.putTogether(metadata, BrowserRecords.row("CALL", id, id, partner.getPartnerId()));
            } else {
                records.putTogether(metadata);
            }
        } catch (IOException | StorageFullException e) {
            try {
                if (creating) files.deletePartner(id, partner.getPartnerId());
                else files.savePartner(previous);
            } catch (IOException | InvalidInputException | StorageFullException rollback) {
                e.addSuppressed(rollback);
            }
            throw e;
        }
        return userReply(id, ",\"partnerId\":" + quote(partner.getPartnerId()));
    }

    /** Chooses who the big Call button calls (D11). */
    private String callTarget(CommunicationProfile profile, BrowserForm form)
            throws IOException, InvalidInputException, StorageFullException {
        String id = profile.getProfileId();
        ConversationPartner partner = files.getPartner(id, form.text("partner", 32, true));
        if (v1Mode && !hasPhone(id, partner.getPartnerId())) {
            throw new InvalidInputException("Choose an emergency contact with a phone number.");
        }
        records.put("CALL", id, id, partner.getPartnerId());
        return userReply(id);
    }

    private boolean hasPhone(String id, String partner) {
        String[] record = records.get("PARTNER", id, partner);
        return record != null && !record[5].isEmpty();
    }

    private int contactCount(String id) throws InvalidInputException {
        int count = 0;
        for (ConversationPartner person : files.getPartners(id)) if (hasPhone(id, person.getPartnerId())) count++;
        return count;
    }

    private String v17Contacts(CommunicationProfile profile) throws InvalidInputException {
        String id = profile.getProfileId();
        ConversationPartner[] partners = files.getPartners(id);
        String[] main = records.get("CALL", id, id);
        ConversationPartner[] ordered = new ConversationPartner[partners.length];
        int count = 0;
        for (ConversationPartner person : partners) {
            if (main != null && main[3].equals(person.getPartnerId()) && hasPhone(id, main[3])) {
                ordered[count++] = person;
                break;
            }
        }
        for (String category : CATEGORIES) {
            for (ConversationPartner person : partners) {
                if (count > 0 && person == ordered[0]) continue;
                if (person.getContextCode().equalsIgnoreCase(category) && hasPhone(id, person.getPartnerId())) {
                    ordered[count++] = person;
                }
            }
        }
        // Older files could contain more rows than the V17 UI historically displayed.
        int visible = Math.min(count, V17_CONTACT_LIMIT);
        StringBuilder json = new StringBuilder("{\"atCapacity\":").append(count >= V17_CONTACT_LIMIT);
        json.append(",\"emergency\":{\"id\":\"999\",\"name\":\"999\",\"phone\":\"999\",\"sms\":false},\"countdown\":3,\"contacts\":[");
        for (int i = 0; i < visible; i++) {
            if (i > 0) json.append(',');
            ConversationPartner person = ordered[i];
            String[] record = records.get("PARTNER", id, person.getPartnerId());
            String role = record[3];
            if (role.equalsIgnoreCase(person.getContextCode()) || role.equals("Emergency contact")) role = "";
            String next = i + 1 < visible ? ordered[i + 1].getPartnerId() : "";
            json.append("{\"id\":").append(quote(person.getPartnerId())).append(",\"name\":").append(quote(person.getLabel()))
                .append(",\"role\":").append(quote(role)).append(",\"phone\":").append(quote(record[5]))
                .append(",\"sms\":true,\"next\":").append(quote(next)).append('}');
        }
        return json.append("]}").toString();
    }

    /** Keeps digits, spaces, dashes and one leading +, so the browser can make a tel: link. */
    static String phone(String value) throws InvalidInputException {
        if (value.isEmpty()) return value;
        if (!value.matches("\\+?[0-9][0-9 \\-]{5,20}")) {
            throw new InvalidInputException("Enter the phone number with digits only, for example 012-345 6789.");
        }
        return value;
    }

    private String needAction(String action, CommunicationProfile profile, BrowserForm form)
            throws IOException, InvalidInputException, StorageFullException {
        String id = profile.getProfileId();
        String needId = form.text("need", 32, false);
        String topic = option(form.get("topic"), "topic", TOPICS);
        if (!"need-add".equals(action)) {
            String[] existing = records.get("NEED", id, needId);
            if (existing == null || !topic.equals(existing[3])) throw new InvalidInputException("Saved need not found.");
        }
        if ("need-delete".equals(action)) {
            records.remove("NEED", id, needId);
        } else {
            if ("need-add".equals(action)) {
                if (records.needs(id).length >= 20) throw new StorageFullException("This profile can save up to 20 needs.");
                needId = BrowserRecords.token();
            }
            records.put("NEED", id, needId, topic, form.text("label", 100, true));
        }
        return userReply(id);
    }

    /* ---------------- D12: personal dictionary ---------------- */

    private String wordAction(String action, CommunicationProfile profile, BrowserForm form)
            throws IOException, InvalidInputException, StorageFullException {
        String id = profile.getProfileId();
        if ("word-delete".equals(action)) {
            records.remove("WORD", id, form.text("word", 32, true));
            return userReply(id);
        }
        if (records.list("WORD", id, MAX_WORDS).length >= MAX_WORDS) {
            throw new StorageFullException("The personal dictionary can hold up to " + MAX_WORDS + " words.");
        }
        String term = form.text("term", 40, true);
        String meaning = form.text("meaning", 120, true);
        records.put("WORD", id, BrowserRecords.token(), term, meaning);
        return userReply(id);
    }

    /** Dictionary entries whose word appears in the keywords, as "word = meaning". Others are never sent. */
    private String[] personalWordsIn(String profileId, String keywords) {
        String[][] words = records.list("WORD", profileId, MAX_WORDS);
        String padded = " " + normalise(keywords) + " ";
        String[] found = new String[words.length];
        int count = 0;
        for (String[] word : words) {
            String term = normalise(word[3]);
            if (term.isEmpty()) continue;
            if (hasChinese(term) ? keywords.contains(word[3].trim()) : padded.contains(" " + term + " ")) {
                found[count++] = word[3].trim() + " = " + word[4].trim();
            }
        }
        return java.util.Arrays.copyOf(found, count);
    }

    private static boolean hasChinese(String text) {
        for (int i = 0; i < text.length(); i++) {
            if (Character.UnicodeScript.of(text.charAt(i)) == Character.UnicodeScript.HAN) return true;
        }
        return false;
    }

    private static String normalise(String text) {
        return text.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
    }

    /* ---------------- D12: usage numbers (counts only, never any words) ---------------- */

    private static final int STAT_REQUESTS = 3, STAT_AI = 4, STAT_OFFLINE = 5, STAT_USED = 6,
            STAT_FIRST = 7, STAT_EDITED = 8, STAT_REJECTED = 9;
    private static final String[] STAT_NAMES = {"requests", "ai", "offline", "used", "firstChoice", "edited", "rejected"};

    private void bump(String profileId, int... columns) throws IOException, StorageFullException {
        String[] row = records.get("STATS", profileId, profileId);
        if (row == null) row = new String[] {"STATS", profileId, profileId, "0", "0", "0", "0", "0", "0", "0"};
        for (int column : columns) row[column] = String.valueOf(number(row[column]) + 1);
        records.put(row);
    }

    private void bumpReason(String profileId, String reason) throws IOException, StorageFullException {
        String[] row = records.get("STATR", profileId, profileId);
        if (row == null) row = new String[] {"STATR", profileId, profileId, "0", "0", "0", "0", "0"};
        for (int i = 0; i < REJECT_REASONS.length; i++) {
            if (REJECT_REASONS[i].equals(reason)) row[3 + i] = String.valueOf(number(row[3 + i]) + 1);
        }
        records.put(row);
    }

    private static int number(String value) {
        try { return value == null || value.isEmpty() ? 0 : Integer.parseInt(value); } catch (NumberFormatException e) { return 0; }
    }

    private String stats(String profileId) {
        String[] row = records.get("STATS", profileId, profileId);
        String[] reasons = records.get("STATR", profileId, profileId);
        StringBuilder json = new StringBuilder("{\"stats\":{");
        for (int i = 0; i < STAT_NAMES.length; i++) {
            if (i > 0) json.append(',');
            json.append(quote(STAT_NAMES[i])).append(':').append(row == null ? 0 : number(row[3 + i]));
        }
        json.append(",\"reasons\":{");
        for (int i = 0; i < REJECT_REASONS.length; i++) {
            if (i > 0) json.append(',');
            json.append(quote(REJECT_REASONS[i])).append(':').append(reasons == null ? 0 : number(reasons[3 + i]));
        }
        json.append("},\"words\":").append(records.list("WORD", profileId, MAX_WORDS).length);
        int phrases = 0, feedback = 0, shared = 0;
        try {
            for (ConversationPartner partner : files.getPartners(profileId)) {
                for (Phrase phrase : files.getPhrases(profileId, partner.getPartnerId())) { phrases++; if (phrase.isAllowAIReuse()) shared++; }
                for (Feedback item : files.getFeedback(profileId, partner.getPartnerId())) { feedback++; if (item.isAllowAIReuse()) shared++; }
            }
        } catch (InvalidInputException e) {
            // counts stay at what was found
        }
        return json.append(",\"phrases\":").append(phrases).append(",\"feedback\":").append(feedback)
                .append(",\"shared\":").append(shared).append("}}").toString();
    }

    private void resetStats(String profileId) throws IOException {
        records.remove("STATS", profileId, profileId);
        records.remove("STATR", profileId, profileId);
    }

    /** Deletes saved sentences, learned feedback, personal words and the numbers. People and settings stay. */
    private String forgetLearning(CommunicationProfile profile) throws IOException, InvalidInputException, StorageFullException {
        String id = profile.getProfileId();
        for (ConversationPartner partner : files.getPartners(id)) {
            for (Phrase phrase : files.getPhrases(id, partner.getPartnerId())) files.deletePhrase(id, phrase.getPhraseId());
            for (Feedback item : files.getFeedback(id, partner.getPartnerId())) {
                files.deleteFeedback(id, item.getFeedbackId());
                records.remove("REASON", id, item.getFeedbackId());
            }
        }
        for (String[] word : records.list("WORD", id, MAX_WORDS)) records.remove("WORD", id, word[2]);
        resetStats(id);
        return userReply(id);
    }

    private User owner(CommunicationProfile profile) throws InvalidInputException {
        for (User user : files.getUsers()) {
            if (user.getUserId().equals(profile.getOwnerUserId()) && "COMMUNICATOR".equals(user.getTypeCode())) {
                return user;
            }
        }
        throw new InvalidInputException("Communicator profile is unavailable.");
    }

    private String suggestions(CommunicationProfile profile, BrowserForm form, Session session)
            throws InvalidInputException, StorageFullException, IOException {
        session.requestId = "";
        session.choices = new Suggestion[0];
        ConversationPartner partner = partner(profile, form);
        String keywords = form.text("keywords", CommunicationRules.MAX_KEYWORDS_LENGTH, true);
        controller.selectSession(owner(profile), profile.getProfileId(), partner.getPartnerId());
        RequestSnapshot ticket = controller.captureRequest(keywords);
        ticket.setPersonalWords(personalWordsIn(profile.getProfileId(), keywords)); // D12: only words the communicator just used
        Suggestion[] results = controller.requestSuggestions(ticket);
        boolean usedAI = results.length > 0 && Codes.SOURCE_AI.equals(results[0].getSourceCode());
        bump(profile.getProfileId(), STAT_REQUESTS, usedAI ? STAT_AI : STAT_OFFLINE);
        return publishSuggestions(session, partner, keywords, BrowserRecords.token(), results,
                ticket.getResultMessage(), "");
    }

    private Reply hybridSuggestions(BrowserForm form, String token, boolean useV1) throws InvalidInputException {
        HybridRequest request;
        synchronized (this) {
            Session session = findSession(token);
            if (session == null) throw new InvalidInputException("Sign in to MyWords first.");
            String turnId = useV1 ? BrowserV1.token(form, "turn") : "";
            if (useV1) {
                for (String canceled : session.canceledV1Turns) {
                    if (turnId.equals(canceled)) return staleSuggestion();
                }
            }
            boolean managed = useV1 && form.checked("managed");
            CommunicationProfile profile = files.getProfile(session.profile);
            ConversationPartner partner = partner(profile, form);
            String keywords = managed ? v17Input(form) : form.text("keywords", HybridEngine.MAX_INPUT, true);
            String locale = managed ? v17.locale(session.profile) : "en";
            // Match uses the communicator's words independently of interface localization.
            String fallbackLanguage = useV1 ? "" : account(session.profile)[6];
            Language language = BrowserHybridResponse.language(form.get("language"), fallbackLanguage, keywords);
            boolean share = sharing(profile) && (!useV1 || (provider != LOCAL_ONLY && form.checked("online")));
            if (managed) {
                session.review.begin(partner.getPartnerId(), keywords, form.checked("retry"), share,
                        form.get("previous"), session.requestId, session.choices);
            }
            long revision = ++session.revision;
            session.requestId = "";
            session.choices = new Suggestion[0];
            session.rejected = new boolean[0];
            session.v1Turn = turnId;
            session.v17Manual = null;
            session.locale = locale;
            boolean checkOffer = useV1 && !share && provider != LOCAL_ONLY && form.checked("offerOnline");
            String modelKeywords = useV1 ? v1.foodInput(keywords) : keywords;
            V1Trace.record("vocabulary-normalized-input", modelKeywords);
            V1Trace.record("language-routing", language.code);
            var turn = hybrid.begin(revision, modelKeywords, language, share);
            V1Trace.record("initial-route", turn.action());
            boolean offerOnline = checkOffer && "fallback".equals(turn.action())
                    && hybrid.begin(revision, modelKeywords, language, true).modelNeeded();
            String requestId = BrowserRecords.token();
            GenerationRequest memoryRequest = null;
            if (useV1 && share) {
                Phrase[] phraseCandidates = files.getPhrases(session.profile, partner.getPartnerId());
                Feedback[] feedbackCandidates = files.getFeedback(session.profile, partner.getPartnerId());
                Phrase[] allowedPhrases = memoryManager.selectPhrases(modelKeywords, partner.getContextCode(),
                        phraseCandidates, MemoryManager.MAX_PHRASES);
                Feedback[] allowedFeedback = memoryManager.selectFeedback(modelKeywords, partner.getContextCode(),
                        feedbackCandidates, MemoryManager.MAX_FEEDBACK);
                memoryRequest = new GenerationRequest(requestId, session.profile, partner.getPartnerId(),
                        partner.getContextCode(), modelKeywords, profile.getLanguageStyle(),
                        partner.getPreferredTone(), true, allowedPhrases, allowedFeedback);
            }
            request = new HybridRequest(session, partner, keywords, requestId, turn, useV1, memoryRequest, managed, locale);
            if (!turn.modelNeeded()) {
                return useV1 ? publishV1(request, turn, offerOnline) : publishHybrid(request, turn, false);
            }
        }

        // Leave the session lock available for help, manual entry, and consent changes during provider I/O.
        String response = null;
        HybridEngine.Turn verifiedTurn = null;
        if (providerSlot.tryAcquire()) {
            try {
                synchronized (this) {
                    if (!current(request)) return staleSuggestion();
                }
                response = request.memoryRequest() == null
                        ? provider.ask(request.turn().source(), request.turn().language())
                        : provider.ask(request.memoryRequest(), request.turn().language());
                V1Trace.record("ilmu-generation-output", response);
                if (request.v1()) {
                    verifiedTurn = hybrid.complete(request.turn(), request.turn().revision(), true, response,
                            sentence -> v1.suggestionSpelling(request.keywords(), sentence),
                            eligible -> verifyCurrent(request, eligible));
                }
            } catch (AIServiceException e) {
                // All provider problems use the same local fallback and keep provider details private.
                V1Trace.record("ilmu-generation", "unavailable");
            } finally {
                providerSlot.release();
            }
        } else {
            V1Trace.record("ilmu-generation", "busy");
        }

        synchronized (this) {
            if (!current(request)) return staleSuggestion();
            if (request.v1()) {
                var turn = verifiedTurn == null
                        ? hybrid.complete(request.turn(), request.session().revision, true, null)
                        : verifiedTurn;
                return publishV1(request, turn, false);
            }
            var turn = hybrid.complete(request.turn(), request.session().revision, true, response);
            boolean online = turn.generated();
            if (online) {
                var candidates = turn.output().candidates();
                String[] texts = new String[candidates.length];
                for (int i = 0; i < texts.length; i++) texts[i] = candidates[i].text();
                try {
                    files.appendAILogBatch(request.id(), request.session().profile, request.partner().getPartnerId(),
                            request.partner().getContextCode(), texts);
                } catch (IOException | StorageFullException e) {
                    turn = hybrid.complete(request.turn(), request.session().revision, true, null);
                    online = false;
                }
            }
            return publishHybrid(request, turn, online);
        }
    }

    private boolean[] verifyCurrent(HybridRequest request, OutputParser.Candidate[] eligible)
            throws AIServiceException {
        synchronized (this) {
            if (verifier == null || !current(request)) return null;
        }
        return verifier.verify(request.keywords(), eligible);
    }

    private boolean current(HybridRequest request) {
        Session session = request.session();
        if (session != findSession(session.token) || session.revision != request.turn().revision()) return false;
        try {
            return sharing(files.getProfile(session.profile))
                    && request.partner() == files.getPartner(session.profile, request.partner().getPartnerId());
        } catch (InvalidInputException e) {
            return false;
        }
    }

    private Reply staleSuggestion() {
        return new Reply("{\"error\":\"The conversation or AI sharing changed. Ask for suggestions again.\"}", null, 409);
    }

    private Reply publishHybrid(HybridRequest request, HybridEngine.Turn turn, boolean online)
            throws InvalidInputException {
        Session session = request.session();
        Suggestion[] results = BrowserHybridResponse.suggestions(turn, request.id(), online);
        if ("fallback".equals(turn.action())) {
            Phrase[] saved = files.getPhrases(session.profile, request.partner().getPartnerId());
            results = BrowserHybridResponse.exactSaved(request.id(), request.keywords(), saved);
            if (results.length == 0) {
                // Keep D11's own-words option without guessing a sentence from a partial match.
                results = new Suggestion[]{new Suggestion("KW", request.id(), request.keywords(), Codes.SOURCE_KEYWORDS)};
            }
        }
        try {
            bump(session.profile, STAT_REQUESTS, online ? STAT_AI : STAT_OFFLINE);
        } catch (IOException | StorageFullException e) {
            // Optional usage counts must never prevent a local help response.
        }
        return new Reply(publishSuggestions(session, request.partner(), request.keywords(), request.id(), results,
                BrowserHybridResponse.message(turn), BrowserHybridResponse.fields(hybrid, turn)));
    }

    private Reply publishV1(HybridRequest request, HybridEngine.Turn turn, boolean offerOnline)
            throws InvalidInputException {
        Suggestion[] results = v1.suggestions(request.id(), request.partner(), request.keywords(), turn);
        boolean generatedChoices = false;
        for (Suggestion choice : results) if (Codes.SOURCE_AI.equals(choice.getSourceCode())) generatedChoices = true;
        if (request.managed()) results = request.session().review.visible(results);
        String[] aiText = new String[results.length];
        int count = 0;
        for (Suggestion result : results) {
            if (Codes.SOURCE_AI.equals(result.getSourceCode())) aiText[count++] = result.getText();
        }
        if (count > 0) {
            try {
                files.appendAILogBatch(request.id(), request.session().profile, request.partner().getPartnerId(),
                        request.partner().getContextCode(), Arrays.copyOf(aiText, count));
            } catch (IOException | StorageFullException e) {
                turn = hybrid.complete(request.turn(), request.session().revision, true, null);
                results = v1.suggestions(request.id(), request.partner(), request.keywords(), turn);
                count = 0;
                generatedChoices = false;
                if (request.managed()) results = request.session().review.visible(results);
                V1Trace.record("display-log", "unavailable; using local assistance");
            }
        }
        String managedFields = "";
        if (request.managed()) {
            Session session = request.session();
            boolean online = generatedChoices;
            boolean common = false;
            if (results.length == 0 && count == 0 && !turn.generated()) {
                session.v17Manual = hybrid.manualBoard(turn.language());
                V17Phrases.Fallback fallback = V17Phrases.fallback(request.id(), request.keywords(),
                        request.locale(), v17.saved(session.profile), session.v17Manual, session.review);
                results = fallback.choices();
                common = fallback.common();
            }
            session.review.publish(online, common);
            managedFields = reviewFields(session) + ",\"words\":" + quote(request.keywords());
        }
        V1Trace.record("final-route", turn.action());
        return new Reply(publishSuggestions(request.session(), request.partner(), request.keywords(), request.id(),
                results, BrowserHybridResponse.message(turn), BrowserHybridResponse.fields(hybrid, turn)
                        + ",\"assistance\":" + quote(generatedChoices ? "online" : "offline")
                        + ",\"answers\":" + BrowserHybridResponse.strings(hybrid.answerChoices(turn))
                        + ",\"offerOnline\":" + (offerOnline && results.length == 0) + managedFields));
    }

    private static String v17Input(BrowserForm form) throws InvalidInputException {
        String cleaned = form.get("keywords").replaceAll("[\\r\\n\\t]+", " ").strip();
        if (cleaned.isEmpty() || cleaned.length() > HybridEngine.MAX_INPUT
                || cleaned.codePoints().anyMatch(Character::isISOControl)) {
            throw new InvalidInputException("Check keywords (300 characters maximum).");
        }
        return cleaned;
    }

    private String dismissV17(Session session, BrowserForm form) throws InvalidInputException {
        V17Turn.requireCurrent(form.get("request"), session.requestId);
        String text = form.text("text", 500, true);
        boolean known = session.keywords.equals(text);
        for (Suggestion choice : session.choices) if (choice.getText().equals(text)) known = true;
        if (!known) throw new InvalidInputException("Choose a sentence from this result.");
        session.review.dismiss(text);
        session.choices = session.review.visible(session.choices);
        if (session.v17Manual != null) {
            V17Phrases.Fallback fallback = V17Phrases.fallback(session.requestId, session.keywords,
                    session.locale, v17.saved(session.profile), session.v17Manual, session.review);
            session.choices = fallback.choices();
            session.review.publish(false, fallback.common());
        }
        return "{\"request\":" + quote(session.requestId) + ",\"suggestions\":"
                + choicesJson(session.choices) + reviewFields(session) + "}";
    }

    private String languageV17(CommunicationProfile profile, Session session, BrowserForm form)
            throws InvalidInputException {
        String locale = option(form.get("language"), "speech language", "en", "ms", "zh");
        String text = form.text("text", 500, true);
        String translation = V17Phrases.translation(text, locale);
        boolean regenerate = translation.isEmpty() && sharing(profile) && session.review.online()
                && !session.requestId.isEmpty() && session.requestId.equals(form.get("request"));
        return "{\"text\":" + quote(translation) + ",\"regenerate\":" + regenerate + "}";
    }

    private static String reviewFields(Session session) {
        return ",\"canRetry\":" + session.review.canRetry() + ",\"common\":" + session.review.common();
    }

    private String cancelV1(BrowserForm form, Session session) throws InvalidInputException {
        String turn = BrowserV1.token(form, "turn");
        session.canceledV1Turns[session.nextCanceledV1Turn] = turn;
        session.nextCanceledV1Turn = (session.nextCanceledV1Turn + 1) % session.canceledV1Turns.length;
        if (turn.equals(session.v1Turn)) {
            session.revision++;
            session.requestId = "";
            session.choices = new Suggestion[0];
            session.v1Turn = "";
        }
        return "{\"ok\":true}";
    }

    private String v1Decision(CommunicationProfile profile, BrowserForm form, Session session)
            throws InvalidInputException, IOException, StorageFullException {
        ConversationPartner selected = partner(profile, form);
        String receipt = BrowserV1.token(form, "receipt");
        if (!form.checked("remember")) return "{\"remembered\":false}";
        if (v1.remembered(selected, receipt)) return "{\"remembered\":true}";
        if (session.v1Turn.isEmpty() || !session.requestId.equals(form.get("request"))
                || !session.partnerId.equals(selected.getPartnerId())) {
            throw new InvalidInputException("These suggestions have changed. Request them again.");
        }
        int index = Integer.parseInt(form.get("index"));
        if (index < 0 || index >= session.choices.length) throw new InvalidInputException("Choose a suggestion.");
        v1.reject(form, selected, session.keywords, session.choices[index], receipt);
        return "{\"remembered\":true}";
    }

    private String v1Feedback(CommunicationProfile profile, BrowserForm form) throws InvalidInputException, IOException {
        return v1.feedback(partner(profile, form), form.checked("clear"));
    }

    private String publishSuggestions(Session session, ConversationPartner partner, String keywords, String requestId,
                                      Suggestion[] results, String message, String additionalFields) {
        session.requestId = requestId;
        session.choices = results;
        session.rejected = new boolean[results.length];
        session.partnerId = partner.getPartnerId();
        session.keywords = keywords;
        return "{\"request\":" + quote(session.requestId) + ",\"message\":" + quote(message)
                + ",\"suggestions\":" + choicesJson(results) + additionalFields + "}";
    }

    private static String choicesJson(Suggestion[] results) {
        StringBuilder json = new StringBuilder("[");
        for (int i = 0; i < results.length; i++) {
            if (i > 0) json.append(',');
            json.append("{\"text\":").append(quote(results[i].getText()))
                    .append(",\"source\":").append(quote(results[i].getSourceCode())).append('}');
        }
        return json.append(']').toString();
    }

    private String decision(CommunicationProfile profile, BrowserForm form, Session session)
            throws IOException, InvalidInputException, StorageFullException {
        if (session.requestId.isEmpty() || !session.requestId.equals(form.get("request"))) {
            throw new InvalidInputException("These suggestions have changed. Request them again.");
        }
        int index = Integer.parseInt(form.get("index"));
        if (index < 0 || index >= session.choices.length) throw new InvalidInputException("Choose a suggestion.");
        if (session.rejected[index]) throw new InvalidInputException("You already said this suggestion was not right.");
        Suggestion choice = session.choices[index];
        String type = option(form.get("decision"), "decision", "APPROVE", "EDIT", "REJECT");
        boolean reject = "REJECT".equals(type);
        ConversationPartner partner = files.getPartner(profile.getProfileId(), session.partnerId);
        String correction = "EDIT".equals(type) ? form.text("text", 500, true)
                : reject ? form.text("text", 500, false) : choice.getText();
        Feedback feedback = new FeedbackManager().createFeedback(files.nextId("FB"), profile.getProfileId(),
                partner.getPartnerId(), partner.getContextCode(), session.keywords, choice.getText(), type,
                reject ? option(form.get("reason"), "reason", REJECT_REASONS) : "NONE",
                correction, form.checked("saveFeedback") && form.checked("reuseFeedback") && (!reject || !correction.isEmpty()));
        boolean duplicate = Codes.SOURCE_SAVED.equals(choice.getSourceCode()) && choice.getText().equals(correction);
        Phrase saved = !reject && !duplicate && form.checked("savePhrase")
                ? newPhrase(partner, session.keywords, correction, form.checked("reusePhrase")) : null;
        String detail = reject ? form.text("detail", 200, false) : "";
        if (form.checked("saveFeedback")) {
            files.recordDecision(feedback, saved);
            if (!detail.isEmpty()) records.put("REASON", profile.getProfileId(), feedback.getFeedbackId(), detail);
        } else if (saved != null) files.savePhrase(saved);
        if (reject) {
            bump(profile.getProfileId(), STAT_REJECTED);
            bumpReason(profile.getProfileId(), form.get("reason"));
        } else if ("EDIT".equals(type)) {
            bump(profile.getProfileId(), STAT_USED, STAT_EDITED);
        } else {
            bump(profile.getProfileId(), index == 0 ? new int[] {STAT_USED, STAT_FIRST} : new int[] {STAT_USED});
        }
        if (reject) {
            session.rejected[index] = true; // keep the other suggestions so the communicator can still pick one
        } else {
            session.requestId = "";
            session.choices = new Suggestion[0];
            session.rejected = new boolean[0];
        }
        return "{\"ok\":true}";
    }

    private String manual(CommunicationProfile profile, BrowserForm form)
            throws IOException, InvalidInputException, StorageFullException {
        ConversationPartner partner = partner(profile, form);
        String text = form.text("text", CommunicationRules.MAX_SENTENCE_LENGTH, true);
        String keywords = form.text("keywords", CommunicationRules.MAX_KEYWORDS_LENGTH, true);
        files.savePhrase(newPhrase(partner, keywords, text, form.checked("reuse")));
        return "{\"ok\":true}";
    }

    private Phrase newPhrase(ConversationPartner partner, String keywords, String text, boolean reuse) {
        return new Phrase(files.nextId("PH"), partner.getProfileId(), partner.getPartnerId(),
                partner.getContextCode(), keywords, text, reuse, System.currentTimeMillis());
    }

    private String phrases(CommunicationProfile profile, BrowserForm form) throws InvalidInputException {
        ConversationPartner partner = partner(profile, form);
        StringBuilder json = new StringBuilder("{\"phrases\":[");
        Phrase[] list = files.getPhrases(profile.getProfileId(), partner.getPartnerId());
        for (int i = 0; i < list.length; i++) {
            if (i > 0) json.append(',');
            Phrase phrase = list[i];
            json.append("{\"id\":").append(quote(phrase.getPhraseId())).append(",\"text\":")
                    .append(quote(phrase.getConfirmedText())).append(",\"keywords\":").append(quote(phrase.getKeywords()))
                    .append(",\"createdAt\":").append(phrase.getCreatedAt())
                    .append(",\"reuse\":").append(phrase.isAllowAIReuse()).append('}');
        }
        return json.append("]}").toString();
    }

    private String phraseAction(String action, CommunicationProfile profile, BrowserForm form)
            throws InvalidInputException, IOException, StorageFullException {
        Phrase phrase = findPhrase(profile, form);
        if ("phrase-delete".equals(action)) files.deletePhrase(profile.getProfileId(), phrase.getPhraseId());
        else files.savePhrase(new Phrase(phrase.getPhraseId(), phrase.getProfileId(), phrase.getPartnerId(),
                phrase.getContextCode(), phrase.getKeywords(), phrase.getConfirmedText(), form.checked("reuse"), phrase.getCreatedAt()));
        return phrases(profile, form);
    }

    private String feedback(CommunicationProfile profile, BrowserForm form) throws InvalidInputException {
        ConversationPartner selected = partner(profile, form);
        Feedback[] list = files.getFeedback(profile.getProfileId(), selected.getPartnerId());
        StringBuilder json = new StringBuilder("{\"feedback\":[");
        for (int i = 0; i < list.length; i++) {
            if (i > 0) json.append(',');
            Feedback item = list[i];
            String[] detail = records.get("REASON", profile.getProfileId(), item.getFeedbackId());
            json.append("{\"id\":").append(quote(item.getFeedbackId()))
                    .append(",\"reason\":").append(quote(item.getReasonCode()))
                    .append(",\"detail\":").append(quote(detail == null ? "" : detail[3]))
                    .append(",\"decision\":").append(quote(item.getDecisionCode()))
                    .append(",\"text\":").append(quote(item.getCandidateText()))
                    .append(",\"confirmed\":").append(quote(item.getConfirmedText()))
                    .append(",\"reuse\":").append(item.isAllowAIReuse()).append('}');
        }
        return json.append("]}").toString();
    }

    private String feedbackAction(String action, CommunicationProfile profile, BrowserForm form)
            throws InvalidInputException, IOException, StorageFullException {
        ConversationPartner selected = partner(profile, form);
        for (Feedback item : files.getFeedback(profile.getProfileId(), selected.getPartnerId())) {
            if (!item.getFeedbackId().equals(form.get("feedback"))) continue;
            if ("feedback-delete".equals(action)) {
                files.deleteFeedback(profile.getProfileId(), item.getFeedbackId());
                records.remove("REASON", profile.getProfileId(), item.getFeedbackId());
            } else {
                boolean reuse = form.checked("reuse");
                Feedback updated = new Feedback(item.getFeedbackId(), item.getProfileId(), item.getPartnerId(),
                        item.getContextCode(), item.getKeywords(), item.getCandidateText(), item.getDecisionCode(),
                        item.getReasonCode(), item.getConfirmedText(), reuse, item.getCreatedAt());
                if (reuse && !CommunicationRules.mayShareFeedback(updated)) {
                    throw new InvalidInputException("This feedback needs a confirmed correction before it can be reused.");
                }
                files.recordDecision(updated, null);
            }
            return feedback(profile, form);
        }
        throw new InvalidInputException("Saved feedback not found.");
    }

    private String report(CommunicationProfile profile, BrowserForm form) throws InvalidInputException {
        ConversationPartner partner = partner(profile, form);
        String selection = form.text("selected", 6000, true);
        String[] ids = selection.split(",");
        Phrase[] selected = new Phrase[ids.length];
        int count = 0;
        for (Phrase phrase : files.getPhrases(profile.getProfileId(), partner.getPartnerId())) {
            if (Codes.isValid(phrase.getPhraseId(), ids)) selected[count++] = phrase;
        }
        if (count == 0) throw new InvalidInputException("Select confirmed phrases to export.");
        return "{\"report\":" + quote(new ReportGenerator().buildReport(Arrays.copyOf(selected, count))) + "}";
    }

    private Phrase findPhrase(CommunicationProfile profile, BrowserForm form) throws InvalidInputException {
        ConversationPartner partner = partner(profile, form);
        for (Phrase phrase : files.getPhrases(profile.getProfileId(), partner.getPartnerId())) {
            if (phrase.getPhraseId().equals(form.get("phrase"))) return phrase;
        }
        throw new InvalidInputException("Saved phrase not found.");
    }

    private ConversationPartner partner(CommunicationProfile profile, BrowserForm form) throws InvalidInputException {
        return files.getPartner(profile.getProfileId(), form.text("partner", 32, true));
    }

    private String[] account(String profileId) throws InvalidInputException {
        String[] account = records.get("ACCOUNT", profileId, profileId);
        if (account == null) throw new InvalidInputException("This browser profile is unavailable.");
        return account;
    }

    private String userReply(String profileId) throws InvalidInputException {
        return userReply(profileId, "");
    }

    private String userReply(String profileId, String extra) throws InvalidInputException {
        CommunicationProfile profile = files.getProfile(profileId);
        String[] account = account(profileId);
        StringBuilder user = new StringBuilder("{\"user\":{");
        user.append("\"email\":").append(quote(account[3])).append(",\"name\":").append(quote(profile.getDisplayName()))
                .append(",\"style\":").append(quote(profile.getLanguageStyle()))
                .append(",\"tone\":").append(quote(profile.getPreferredTone()))
                .append(",\"aiSharing\":").append(sharing(profile));
        if (hybrid != null) user.append(",\"hybridPreview\":true");
        user.append(",\"gender\":").append(quote(account[5])).append(",\"language\":").append(quote(account[6]))
                .append(",\"theme\":").append(quote(account[7])).append(",\"fontSize\":").append(quote(account[8]))
                .append(",\"members\":");
        appendMembers(user, profileId);
        user.append(",\"customNeeds\":");
        appendNeeds(user, profileId);
        String[] call = records.get("CALL", profileId, profileId);
        user.append(",\"callTarget\":").append(quote(call == null ? "" : call[3]));
        user.append(",\"words\":[");
        String[][] words = records.list("WORD", profileId, MAX_WORDS);
        for (int i = 0; i < words.length; i++) {
            if (i > 0) user.append(',');
            user.append("{\"id\":").append(quote(words[i][2])).append(",\"term\":").append(quote(words[i][3]))
                    .append(",\"meaning\":").append(quote(words[i][4])).append('}');
        }
        user.append(']');
        return user.append('}').append(extra).append('}').toString();
    }

    private void appendMembers(StringBuilder json, String profileId) throws InvalidInputException {
        ConversationPartner[] partners = files.getPartners(profileId);
        json.append('{');
        for (int i = 0; i < CATEGORIES.length; i++) {
            if (i > 0) json.append(',');
            json.append(quote(CATEGORIES[i])).append(":[");
            boolean comma = false;
            for (ConversationPartner partner : partners) {
                if (!partner.getContextCode().equalsIgnoreCase(CATEGORIES[i])) continue;
                if (comma) json.append(',');
                comma = true;
                String[] record = records.get("PARTNER", profileId, partner.getPartnerId());
                json.append("{\"id\":").append(quote(partner.getPartnerId()))
                        .append(",\"name\":").append(quote(partner.getLabel()))
                        .append(",\"tone\":").append(quote(partner.getPreferredTone()))
                        .append(",\"role\":").append(quote(record == null ? CATEGORIES[i] : record[3]))
                        .append(",\"customPhrase\":").append(quote(record == null ? "" : record[4]))
                        .append(",\"phone\":").append(quote(record == null ? "" : record[5])).append('}');
            }
            json.append(']');
        }
        json.append('}');
    }

    private void appendNeeds(StringBuilder json, String profileId) {
        String[][] needs = records.needs(profileId);
        json.append('{');
        for (int i = 0; i < TOPICS.length; i++) {
            if (i > 0) json.append(',');
            json.append(quote(TOPICS[i])).append(":[");
            boolean comma = false;
            for (String[] need : needs) {
                if (!TOPICS[i].equals(need[3])) continue;
                if (comma) json.append(',');
                comma = true;
                json.append("{\"id\":").append(quote(need[2])).append(",\"label\":").append(quote(need[4])).append('}');
            }
            json.append(']');
        }
        json.append('}');
    }

    private static String option(String value, String field, String... choices) throws InvalidInputException {
        if (!Codes.isValid(value, choices)) throw new InvalidInputException("Choose a valid " + field + ".");
        return value;
    }
}
