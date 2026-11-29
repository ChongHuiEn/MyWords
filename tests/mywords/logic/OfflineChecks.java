package mywords.logic;

import mywords.ai.GenerationRequest;
import mywords.ai.PromptBuilder;
import mywords.ai.StyleExamples;
import mywords.model.Feedback;
import mywords.model.Phrase;
import mywords.model.Codes;
import mywords.model.Suggestion;

/** Checks for decision D11: offline layers 3-4, the on-topic filter and style examples. Run: java -cp out mywords.logic.OfflineChecks */
public class OfflineChecks
{
    private static int passed;

    public static void main(String[] args)
    {
        OfflineSuggestions offline = new OfflineSuggestions();

        Suggestion[] water = offline.offline("R1", "drink, water", "Casual rojak", new Suggestion[0]);
        check(water.length >= 2 && Codes.SOURCE_BUILTIN.equals(water[0].getSourceCode())
                && water[0].getText().contains("water"), "English keywords find the built-in water sentence");
        check(Codes.SOURCE_KEYWORDS.equals(water[water.length - 1].getSourceCode())
                && "Drink. Water.".equals(water[water.length - 1].getText()), "the own keywords are always offered last");

        Suggestion[] chinese = offline.offline("R2", "饿，吃饭", "", new Suggestion[0]);
        check(chinese[0].getText().contains("饿") && "饿。吃饭。".equals(chinese[chinese.length - 1].getText()),
                "Chinese keywords give Chinese sentences and Chinese punctuation");

        Suggestion[] malay = offline.offline("R3", "sakit", "Bahasa Melayu", new Suggestion[0]);
        check(malay[0].getText().startsWith("Saya sakit"), "the Malay style gives the Malay sentence");

        Suggestion[] nothing = offline.offline("R4", "zzqx", "", new Suggestion[0]);
        check(nothing.length == 1 && "Zzqx.".equals(nothing[0].getText()), "unknown words still give the own-words sentence");

        Suggestion saved = new Suggestion("PH1", "R5", "Tomorrow kopi with Ah Ma lah.", Codes.SOURCE_SAVED);
        Suggestion[] mixed = offline.offline("R5", "kopi", "", new Suggestion[] {saved});
        check(mixed[0] == saved && mixed.length <= OfflineSuggestions.MAX_CHOICES, "saved phrases come first, at most four choices");

        SuggestionService service = new SuggestionService();
        String[] texts = {"Can I have some water please?", "The weather is nice today.", "I am thirsty, water please."};
        String[] kept = service.keepOnTopic(texts, "water");
        check(kept.length == 2 && kept[0].contains("water") && kept[1].contains("water"), "the off-topic odd one out is dropped");
        check(service.keepOnTopic(new String[] {"Boleh beri saya minuman?"}, "water").length == 1,
                "the list is never emptied (translations cannot be judged by words)");

        String[][] examples = StyleExamples.pick("Casual rojak", "tapau, nasi lemak");
        check(examples.length == 2 && !examples[0][0].contains("tapau") && !examples[1][0].contains("tapau"),
                "style examples avoid sharing content words with the current keywords");
        check(StyleExamples.pick("Simple Chinese", "回家")[0][1].matches(".*[\\u4e00-\\u9fff].*"), "Chinese style uses Chinese examples");

        // D12: personal dictionary words reach the prompt and help the offline phrasebook.
        String prompt = new PromptBuilder().build(new GenerationRequest("R6", "P1", "CP1", "FAMILY", "Boboi, come",
                "Casual rojak", "Warm", true, new Phrase[0], new Feedback[0], new String[] {"Boboi = my youngest son"}));
        check(prompt.contains("Boboi = my youngest son"), "a personal word meaning is added to the prompt");
        Suggestion[] tea = offline.offline("R7", "teh O", "teh O tea without milk", "", new Suggestion[0]);
        check(tea[0].getText().contains("tea") && "Teh O.".equals(tea[tea.length - 1].getText()),
                "a personal meaning finds the right built-in sentence, the own words stay unchanged");

        System.out.println("Offline and on-topic checks passed: " + passed);
    }

    private static void check(boolean condition, String name)
    {
        if (!condition) throw new AssertionError(name);
        passed++;
        System.out.println("PASS: " + name);
    }
}
