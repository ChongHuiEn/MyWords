package mywords.ai;

import mywords.hybrid.Language;
import mywords.model.Feedback;
import mywords.model.Phrase;

/** Checks that V1 only places consented memories from the active scope in its prompt. */
public final class V1MemoryPromptChecks {
    private V1MemoryPromptChecks() {}

    public static void main(String[] args) {
        String profile = "P900";
        String partner = "CP900";
        String context = "FAMILY";
        Phrase allowedPhrase = phrase("PH900", profile, partner, context,
                "water", "Could you bring me water, please?", true);
        Phrase[] phrases = {
                allowedPhrase,
                phrase("PH901", "P901", partner, context, "water", "OTHER_PROFILE_SENTINEL", true),
                phrase("PH902", profile, "CP901", context, "water", "OTHER_PARTNER_SENTINEL", true),
                phrase("PH903", profile, partner, "HEALTHCARE", "water", "OTHER_CONTEXT_SENTINEL", true),
                phrase("PH904", profile, partner, context, "water", "NO_CONSENT_SENTINEL", false)
        };
        Feedback allowedFeedback = feedback("FB900", profile, partner, context,
                "water", "Could I have some water?", true);
        Feedback[] feedback = {
                allowedFeedback,
                feedback("FB901", "P901", partner, context, "water", "OTHER_PROFILE_FEEDBACK_SENTINEL", true),
                feedback("FB902", profile, "CP901", context, "water", "OTHER_PARTNER_FEEDBACK_SENTINEL", true),
                feedback("FB903", profile, partner, "HEALTHCARE", "water", "OTHER_CONTEXT_FEEDBACK_SENTINEL", true),
                feedback("FB904", profile, partner, context, "water", "NO_CONSENT_FEEDBACK_SENTINEL", false)
        };

        GenerationRequest request = new GenerationRequest("REQ900", profile, partner, context,
                "water", "casual", "gentle", true, phrases, feedback);
        AIHelper helper = new AIHelper(null);
        String prompt = helper.buildV1HybridPrompt(request, Language.EN);
        contains(prompt, AIResponseParser.quote(allowedPhrase.getConfirmedText()));
        contains(prompt, AIResponseParser.quote(allowedFeedback.getCandidateText()));
        excludes(prompt, "OTHER_PROFILE_SENTINEL");
        excludes(prompt, "OTHER_PARTNER_SENTINEL");
        excludes(prompt, "OTHER_CONTEXT_SENTINEL");
        excludes(prompt, "NO_CONSENT_SENTINEL");
        excludes(prompt, "OTHER_PROFILE_FEEDBACK_SENTINEL");
        excludes(prompt, "OTHER_PARTNER_FEEDBACK_SENTINEL");
        excludes(prompt, "OTHER_CONTEXT_FEEDBACK_SENTINEL");
        excludes(prompt, "NO_CONSENT_FEEDBACK_SENTINEL");

        GenerationRequest optedOut = new GenerationRequest("REQ901", profile, partner, context,
                "water", "casual", "gentle", false, phrases, feedback);
        String optedOutPrompt = helper.buildV1HybridPrompt(optedOut, Language.EN);
        excludes(optedOutPrompt, allowedPhrase.getConfirmedText());
        excludes(optedOutPrompt, allowedFeedback.getCandidateText());
        System.out.println("V1 memory prompt checks passed (12 assertions).");
    }

    private static Phrase phrase(String id, String profile, String partner, String context,
                                 String keywords, String text, boolean reuse) {
        return new Phrase(id, profile, partner, context, keywords, text, reuse, 100L);
    }

    private static Feedback feedback(String id, String profile, String partner, String context,
                                     String keywords, String text, boolean reuse) {
        return new Feedback(id, profile, partner, context, keywords, text,
                "APPROVE", "NONE", "", reuse, 100L);
    }

    private static void contains(String value, String expected) {
        if (!value.contains(expected)) throw new AssertionError("Expected prompt to include: " + expected);
    }

    private static void excludes(String value, String expected) {
        if (value.contains(expected)) throw new AssertionError("Prompt exposed excluded memory: " + expected);
    }
}
