package mywords.web;

import mywords.exception.InvalidInputException;
import mywords.hybrid.EmergencyScreen;
import mywords.hybrid.HybridEngine;
import mywords.hybrid.Language;
import mywords.logic.SuggestionService;
import mywords.model.Codes;
import mywords.model.Phrase;
import mywords.model.Suggestion;
import static mywords.web.BrowserForm.quote;

final class BrowserHybridResponse {
    private BrowserHybridResponse() {}

    static Language language(String requested, String preference, String keywords) throws InvalidInputException {
        if (!requested.isEmpty()) {
            try {
                return Language.from(requested);
            } catch (IllegalArgumentException e) {
                throw new InvalidInputException("Choose a supported language code.");
            }
        }
        return Language.infer(keywords, preference);
    }

    static Suggestion[] suggestions(HybridEngine.Turn turn, String id, boolean online) {
        var candidates = turn.output() == null ? new mywords.hybrid.OutputParser.Candidate[0] : turn.output().candidates();
        Suggestion[] suggestions = new Suggestion[candidates.length];
        for (int i = 0; i < candidates.length; i++) {
            suggestions[i] = new Suggestion(id + "-" + (i + 1), id, candidates[i].text(),
                    online ? Codes.SOURCE_AI : Codes.SOURCE_LOCAL);
        }
        return suggestions;
    }

    static Suggestion[] exactSaved(String id, String keywords, Phrase[] saved) {
        // A partial match could invert a refusal or suggest the wrong time or person.
        Phrase[] exact = new Phrase[SuggestionService.MAX_FALLBACK_CHOICES];
        int count = 0;
        for (Phrase phrase : saved) {
            if (phrase.getKeywords().strip().equalsIgnoreCase(keywords)) {
                exact[count++] = phrase;
                if (count == exact.length) break;
            }
        }
        return new SuggestionService().savedPhraseFallback(id, keywords, exact);
    }

    static String message(HybridEngine.Turn turn) {
        if (turn.screen().level() == EmergencyScreen.Level.SHOW_HELP) {
            return turn.choices().second() + " — " + turn.screen().quotedInput();
        }
        String prompt = turn.output() == null || turn.output().prompt() == null ? "" : turn.output().prompt();
        if (turn.screen().level() == EmergencyScreen.Level.CHECK) {
            return prompt + " " + turn.choices().second() + " — " + turn.screen().quotedInput();
        }
        return prompt;
    }

    static String fields(HybridEngine engine, HybridEngine.Turn turn) {
        var screen = turn.screen();
        var choices = turn.choices();
        boolean help = screen.level() != EmergencyScreen.Level.NONE;
        String[] emergency = help ? engine.emergencyBoard(turn.language()) : new String[0];
        if ("DIRECT_HELP".equals(screen.cue())) emergency = new String[]{screen.quotedInput()};
        return ",\"version\":1,\"action\":" + quote(turn.action())
                + ",\"language\":" + quote(turn.language().code)
                + ",\"screen\":{\"level\":" + quote(screen.level().name())
                + ",\"timing\":" + quote(screen.timing().name())
                + ",\"subject\":" + quote(screen.subject().name())
                + ",\"quotedInput\":" + (help ? quote(screen.quotedInput()) : "null") + "}"
                + ",\"choices\":" + strings(new String[]{choices.first(), choices.second(), choices.other(), choices.back()})
                + ",\"manualPhrases\":" + strings(engine.manualBoard(turn.language()))
                + ",\"emergencyPhrases\":" + strings(emergency);
    }

    static String strings(String[] items) {
        StringBuilder json = new StringBuilder("[");
        for (int i = 0; i < items.length; i++) {
            if (i > 0) json.append(',');
            json.append(quote(items[i]));
        }
        return json.append(']').toString();
    }
}
