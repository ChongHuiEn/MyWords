package mywords.ai;

import java.util.Locale;

/**
 * A small, team-curated set of fictional "keywords -> natural sentence" pairs (decision D11).
 * Two close examples are added to each prompt so the AI copies the *feel* of everyday
 * Malaysian speech instead of adding stock slang. These are wording references only:
 * the prompt tells the AI never to copy their people, items or plans.
 * Teammates: edit or add rows here after checking them with a native speaker.
 */
public class StyleExamples
{
    public static final int PER_REQUEST = 2;

    // Each row: style family, keywords, sentence. Families: ROJAK, FORMAL, MALAY, CHINESE.
    // Light touch on purpose: keep the speaker's own words, at most one particle, no forced slang.
    private static final String[][] EXAMPLES = {
        {"ROJAK", "tapau, nasi lemak, later", "Later can tapau nasi lemak for me?"},
        {"ROJAK", "kopi, kurang manis", "Kopi kurang manis, please."},
        {"ROJAK", "yum cha, Sunday", "Sunday want to go yum cha?"},
        {"ROJAK", "pain, leg, nurse", "My leg is painful, can call the nurse?"},
        {"ROJAK", "tired, rest, later talk", "I'm tired, let me rest first. Later we talk."},
        {"ROJAK", "aircond, cold", "Aircond too cold, can switch off?"},
        {"ROJAK", "toilet, now", "I need to go toilet now."},
        {"ROJAK", "pasar malam, tonight", "Tonight can go pasar malam?"},
        {"ROJAK", "teh tarik, one more", "Can I have one more teh tarik?"},
        {"ROJAK", "grandson, visit, when", "When is my grandson coming to visit?"},
        {"ROJAK", "phone, charge", "Can help me charge my phone?"},
        {"ROJAK", "slowly, speak", "Can you speak slowly a bit?"},
        {"ROJAK", "home, balik, when", "When can I balik home?"},
        {"ROJAK", "makan, already", "I already makan, thank you."},
        {"FORMAL", "tapau, nasi lemak, later", "Could you buy nasi lemak to take away for me later?"},
        {"FORMAL", "pain, leg, nurse", "My leg hurts. Could you call the nurse, please?"},
        {"FORMAL", "aircond, cold", "The air conditioner is too cold. Could you turn it off?"},
        {"FORMAL", "grandson, visit, when", "When will my grandson come to visit?"},
        {"FORMAL", "kopi, kurang manis", "May I have a kopi with less sugar, please?"},
        {"MALAY", "tapau, nasi lemak, nanti", "Nanti boleh tapau nasi lemak untuk saya?"},
        {"MALAY", "sakit, kaki, jururawat", "Kaki saya sakit, boleh panggil jururawat?"},
        {"MALAY", "sejuk, aircond", "Aircond terlalu sejuk, boleh tutup?"},
        {"MALAY", "balik, rumah, bila", "Bila saya boleh balik rumah?"},
        {"MALAY", "cucu, datang, bila", "Bila cucu saya datang melawat?"},
        {"CHINESE", "打包, nasi lemak, 等下", "等下可以帮我打包 nasi lemak 吗？"},
        {"CHINESE", "脚, 痛, 护士", "我的脚很痛，可以叫护士吗？"},
        {"CHINESE", "冷气, 冷", "冷气太冷了，可以关掉吗？"},
        {"CHINESE", "回家, 什么时候", "我什么时候可以回家？"},
        {"CHINESE", "孙子, 来看我", "我的孙子什么时候来看我？"},
        {"CHINESE", "kopi, 少糖", "我要一杯 kopi，少糖。"}
    };

    /**
     * Returns up to two {keywords, sentence} pairs from the matching style family.
     * Examples that share content words with the current keywords are skipped first,
     * so the AI cannot blend an example's details into the communicator's sentence
     * (the reason Role B removed fixed examples). The start row rotates with the keywords.
     */
    public static String[][] pick(String languageStyle, String keywords)
    {
        String family = family(languageStyle, keywords);
        String[] words = words(keywords);
        int[] rows = new int[EXAMPLES.length]; // the rows of this style family
        int familySize = 0;
        for (int row = 0; row < EXAMPLES.length; row++)
        {
            if (EXAMPLES[row][0].equals(family)) rows[familySize++] = row;
        }
        String[][] chosen = new String[PER_REQUEST][];
        int count = 0;
        int start = familySize == 0 ? 0 : Math.floorMod(keywords == null ? 0 : keywords.hashCode(), familySize);
        for (int pass = 0; pass < 2; pass++) // pass 0: examples with no shared words, pass 1: any left
        {
            for (int i = 0; i < familySize && count < PER_REQUEST; i++)
            {
                int row = rows[(start + i) % familySize];
                boolean shares = overlap(words, words(EXAMPLES[row][1])) > 0;
                if (pass == 0 && shares) continue;
                if (alreadyChosen(chosen, count, EXAMPLES[row][2])) continue;
                chosen[count++] = new String[] {EXAMPLES[row][1], EXAMPLES[row][2]};
            }
        }
        String[][] result = new String[count][];
        for (int i = 0; i < count; i++)
        {
            result[i] = chosen[i];
        }
        return result;
    }

    private static boolean alreadyChosen(String[][] chosen, int count, String sentence)
    {
        for (int i = 0; i < count; i++)
        {
            if (chosen[i][1].equals(sentence)) return true;
        }
        return false;
    }

    static String family(String languageStyle, String keywords)
    {
        String style = languageStyle == null ? "" : languageStyle.toLowerCase(Locale.ROOT);
        if (style.contains("chinese") || style.contains("中文") || style.contains("mandarin")) return "CHINESE";
        if (style.contains("melayu") || style.contains("malay")) return "MALAY";
        if (style.contains("formal")) return "FORMAL";
        for (int i = 0; keywords != null && i < keywords.length(); i++)
        {
            if (Character.UnicodeScript.of(keywords.charAt(i)) == Character.UnicodeScript.HAN) return "CHINESE";
        }
        return "ROJAK";
    }

    private static int overlap(String[] a, String[] b)
    {
        int score = 0;
        for (int i = 0; i < a.length; i++)
        {
            for (int j = 0; j < b.length; j++)
            {
                if (a[i].equals(b[j])) score++;
            }
        }
        return score;
    }

    private static String[] words(String text)
    {
        if (text == null || text.isBlank()) return new String[0];
        return text.toLowerCase(Locale.ROOT).trim().split("[^\\p{L}\\p{N}]+");
    }
}
