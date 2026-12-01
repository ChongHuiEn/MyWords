package mywords.web;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.regex.Pattern;
import mywords.ai.MalaysianVocabulary;
import mywords.exception.InvalidInputException;
import mywords.exception.StorageFullException;
import mywords.hybrid.EmergencyScreen;
import mywords.hybrid.HybridEngine;
import mywords.hybrid.Language;
import mywords.logic.FeedbackManager;
import mywords.logic.OfflineSuggestions;
import mywords.model.Codes;
import mywords.model.ConversationPartner;
import mywords.model.Feedback;
import mywords.model.Suggestion;
import mywords.storage.FileManager;
import static mywords.web.BrowserForm.quote;

/** Local V1 profile and review actions over the existing Java storage. */
final class BrowserV1 {
    private static final String PROFILE = "V1_PROFILE";
    private static final String FEEDBACK_PREFIX = "FV";
    private static final String[] PROFILE_FIELDS = {"name", "people", "routines", "phrase", "preferences", "trigger"};
    private static final Pattern MALAY_REQUEST = Pattern.compile("(?iu)^tolong(?:\\s|\\p{P})+");
    private static final Pattern MALAY_SPEAKER_ACTION = Pattern.compile(
            "(?iu)^(?:saya|aku)\\s+(?:nak|mahu|ingin|akan|boleh)\\s+(?!(?:awak|kamu|anda|you)\\b)");
    private static final Pattern WAH_LAU = Pattern.compile(
            "(?iu)(^|[,.!?;，。！？；]\\h*)(wah\\h+lau)(?![\\p{L}\\p{M}\\p{N}])");
    private final FileManager files;
    private final BrowserRecords records;
    private final OfflineSuggestions offline = new OfflineSuggestions();
    private final MalaysianVocabulary vocabulary;

    BrowserV1(FileManager files, BrowserRecords records, Path vocabularyPath) {
        this.files = files;
        this.records = records;
        vocabulary = loadVocabulary(vocabularyPath);
    }

    private static MalaysianVocabulary loadVocabulary(Path path) {
        if (path == null) return null;
        try {
            return new MalaysianVocabulary(path);
        } catch (IOException e) {
            System.err.println("V1 could not load the vocabulary bank for food spellings.");
            return null;
        }
    }

    String foodInput(String keywords) {
        return vocabulary == null ? keywords : vocabulary.correctFoodInput(keywords);
    }

    String suggestionSpelling(String keywords, String sentence) {
        String corrected = vocabulary == null ? sentence : vocabulary.correctFoodSuggestion(keywords, sentence);
        return WAH_LAU.matcher(corrected).replaceAll(match -> {
            String original = match.group(2);
            String spelling = original.equals(original.toUpperCase(Locale.ROOT)) ? "WALAO"
                    : Character.isUpperCase(original.charAt(0)) ? "Walao" : "walao";
            return match.group(1) + spelling;
        });
    }

    static boolean accepts(String action) {
        return switch (action) {
            case "session", "demo", "consent", "v1-suggest", "v1-profile",
                    "v1-reject", "v1-undo", "v1-feedback", "v1-cancel" -> true;
            default -> false;
        };
    }

    String profile(String id, BrowserForm form) throws IOException, InvalidInputException, StorageFullException {
        if (form.checked("clear")) {
            records.remove(PROFILE, id, id);
        } else if (form.checked("save")) {
            String[] row = new String[3 + PROFILE_FIELDS.length];
            row[0] = PROFILE;
            row[1] = id;
            row[2] = id;
            for (int i = 0; i < PROFILE_FIELDS.length; i++) {
                row[i + 3] = form.text(PROFILE_FIELDS[i], 160, false);
            }
            if (row[6].isEmpty() != row[8].isEmpty()) {
                throw new InvalidInputException("Enter both a familiar phrase and the words that match it.");
            }
            records.put(row);
        }
        String[] row = records.get(PROFILE, id, id);
        StringBuilder json = new StringBuilder("{");
        for (int i = 0; i < PROFILE_FIELDS.length; i++) {
            if (i > 0) json.append(',');
            json.append(quote(PROFILE_FIELDS[i])).append(':').append(quote(row == null ? "" : row[i + 3]));
        }
        return json.append('}').toString();
    }

    static String token(BrowserForm form, String name) throws InvalidInputException {
        String value = form.text(name, 36, true);
        if (!value.matches("[a-f0-9]{8}(-[a-f0-9]{4}){3}-[a-f0-9]{12}")) {
            throw new InvalidInputException("Check the " + name + " identifier.");
        }
        return value;
    }

    static HybridEngine.Turn prioritizeHelp(HybridEngine.Turn turn, String keywords) {
        if (turn.screen().level() != EmergencyScreen.Level.NONE) return turn;
        String exact = keywords.toLowerCase(Locale.ROOT).replaceFirst("[.!?。！？]+$", "").strip();
        if (!exact.matches("help now|i need help now|please help me now|help me now|tolong sekarang|"
                + "tolong saya sekarang|saya perlukan bantuan sekarang|马上帮我|請馬上幫我|请马上帮我|快来帮我")) {
            return turn;
        }
        Language language = turn.language();
        String message = switch (language) {
            case MS -> "Minta bantuan orang berdekatan";
            case ZH -> "请身边的人帮忙";
            default -> "Ask someone nearby for help";
        };
        var screen = new EmergencyScreen.Result(EmergencyScreen.Level.SHOW_HELP, EmergencyScreen.Timing.CURRENT,
                EmergencyScreen.Subject.UNSTATED, "DIRECT_HELP", keywords);
        return new HybridEngine.Turn(turn.revision(), language, screen, "urgent", false, null,
                new HybridEngine.Choices("", message, "", ""), null, false);
    }

    Suggestion[] suggestions(String requestId, ConversationPartner partner, String keywords, HybridEngine.Turn turn)
            throws InvalidInputException {
        if (!"suggest".equals(turn.action()) && !"fallback".equals(turn.action())) return new Suggestion[0];
        String profile = partner.getProfileId();
        Feedback[] feedback = files.getFeedback(profile, partner.getPartnerId());
        Suggestion[] result = new Suggestion[3];
        int count = 0;
        String[] personal = records.get(PROFILE, profile, profile);
        if (personal != null && keywords.equalsIgnoreCase(personal[8]) && !personal[6].isEmpty()
                && Language.preservesPersonalizedLanguage(keywords, personal[6])) {
            count = add(result, count, saved(requestId, "profile", personal[6]), feedback, keywords);
        }
        for (int i = feedback.length - 1; i >= 0 && count < result.length; i--) {
            Feedback decision = feedback[i];
            if (localFeedback(decision) && keywords.equalsIgnoreCase(decision.getKeywords())
                    && !decision.getConfirmedText().isEmpty()
                    && Language.preservesPersonalizedLanguage(keywords, decision.getConfirmedText())) {
                count = add(result, count, saved(requestId, decision.getFeedbackId(), decision.getConfirmedText()),
                        feedback, keywords);
            }
        }
        for (Suggestion suggestion : BrowserHybridResponse.suggestions(turn, requestId, turn.generated())) {
            if (!turn.generated() || preservesMalayRequestActor(keywords, suggestion.getText())) {
                count = add(result, count, suggestion, feedback, keywords);
            }
        }
        if ("fallback".equals(turn.action())) {
            var confirmed = files.getPhrases(profile, partner.getPartnerId());
            for (Suggestion suggestion : BrowserHybridResponse.exactSaved(requestId, keywords, confirmed)) {
                count = add(result, count, suggestion, feedback, keywords);
            }
            count = add(result, count, offline.reviewedPhrase(requestId, keywords, turn.language().code), feedback, keywords);
        }
        return Arrays.copyOf(result, count);
    }

    private static boolean preservesMalayRequestActor(String input, String candidate) {
        // "Tolong alihkan ..." asks someone else to act. "Saya nak alihkan ..." changes the actor.
        return !MALAY_REQUEST.matcher(input).find() || !MALAY_SPEAKER_ACTION.matcher(candidate).find();
    }

    private static Suggestion saved(String request, String id, String text) {
        return new Suggestion(request + "-" + id, request, text, Codes.SOURCE_SAVED);
    }

    private static int add(Suggestion[] results, int count, Suggestion choice, Feedback[] history, String keywords) {
        if (choice == null || count == results.length) return count;
        for (Feedback rejected : history) {
            if (localFeedback(rejected) && keywords.equalsIgnoreCase(rejected.getKeywords())
                    && choice.getText().equalsIgnoreCase(rejected.getCandidateText())) return count;
        }
        for (int i = 0; i < count; i++) {
            if (choice.getText().equalsIgnoreCase(results[i].getText())) return count;
        }
        results[count] = choice;
        return count + 1;
    }

    void reject(BrowserForm form, ConversationPartner partner, String keywords, Suggestion choice, String receipt)
            throws InvalidInputException, IOException, StorageFullException {
        String reason = switch (form.get("reason")) {
            case "wrongMeaning" -> "WRONG_MEANING";
            case "wrongWords" -> "UNNATURAL";
            case "", "other" -> "OTHER_UNSURE";
            default -> throw new InvalidInputException("Choose a valid reason.");
        };
        String correction = form.text("correction", 500, false);
        String id = files.nextId(receiptPrefix(receipt));
        Feedback feedback = new FeedbackManager().createFeedback(id, partner.getProfileId(), partner.getPartnerId(),
                partner.getContextCode(), keywords, choice.getText(), "REJECT", reason, correction, false);
        files.recordDecision(feedback, null);
    }

    boolean remembered(ConversationPartner partner, String receipt) throws InvalidInputException {
        return findFeedback(partner, receipt) != null;
    }

    String undo(ConversationPartner partner, String receipt) throws IOException, InvalidInputException {
        Feedback item = findFeedback(partner, receipt);
        if (item != null) files.deleteFeedback(partner.getProfileId(), item.getFeedbackId());
        return "{\"ok\":true}";
    }

    private Feedback findFeedback(ConversationPartner partner, String receipt) throws InvalidInputException {
        String prefix = receiptPrefix(receipt);
        for (Feedback item : files.getFeedback(partner.getProfileId(), partner.getPartnerId())) {
            if (item.getFeedbackId().startsWith(prefix)) return item;
        }
        return null;
    }

    private static String receiptPrefix(String receipt) {
        return FEEDBACK_PREFIX + receipt + "-";
    }

    String feedback(ConversationPartner partner, boolean clear) throws IOException, InvalidInputException {
        int count = 0;
        for (Feedback item : files.getFeedback(partner.getProfileId(), partner.getPartnerId())) {
            if (!localFeedback(item)) continue;
            if (clear) files.deleteFeedback(partner.getProfileId(), item.getFeedbackId());
            else count++;
        }
        return "{\"count\":" + count + "}";
    }

    private static boolean localFeedback(Feedback feedback) {
        return feedback.getFeedbackId().startsWith(FEEDBACK_PREFIX) && "REJECT".equals(feedback.getDecisionCode());
    }
}
