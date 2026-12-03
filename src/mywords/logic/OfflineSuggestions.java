package mywords.logic;

import java.util.Locale;
import mywords.model.Codes;
import mywords.model.Suggestion;

/**
 * Offline layers 3 and 4 (decision D11). They work with no internet and no AI:
 * layer 2 = phrases the communicator saved before (SuggestionService),
 * layer 3 = a small built-in phrasebook of everyday needs,
 * layer 4 = the communicator's own keywords, shown and read out as they are.
 * Plain arrays and loops only.
 */
public class OfflineSuggestions
{
    public static final int MAX_CHOICES = 4;

    // Each row: tags (English | Malay | Chinese, separated by '|'), English, Malay, Chinese sentence.
    // Sentences only state a need. They never add symptoms, diagnoses or advice.
    private static final String[][] PHRASEBOOK = {
        {"water|drink|thirsty|minum|air|haus|水|喝水|渴", "Can I have some water, please?", "Boleh beri saya air?", "可以给我一杯水吗？"},
        {"hungry|eat|food|lapar|makan|饿|吃|吃饭", "I am hungry. Can I eat something?", "Saya lapar. Boleh saya makan?", "我饿了，可以吃点东西吗？"},
        {"rice|nasi|饭", "Can I have some rice, please?", "Boleh beri saya nasi?", "可以给我一些饭吗？"},
        {"porridge|bubur|粥", "Can I have some porridge, please?", "Boleh beri saya bubur?", "可以给我一碗粥吗？"},
        {"kopi|coffee|咖啡", "Can I have some kopi, please?", "Boleh beri saya kopi?", "可以给我一杯咖啡吗？"},
        {"teh|tea|茶", "Can I have some tea, please?", "Boleh beri saya teh?", "可以给我一杯茶吗？"},
        {"toilet|bathroom|pee|tandas|kencing|厕所|小便", "I need to go to the toilet.", "Saya perlu pergi ke tandas.", "我要上厕所。"},
        {"pain|hurt|sakit|痛|疼", "I am in pain. Please help me.", "Saya sakit. Tolong saya.", "我很痛，请帮我。"},
        {"cold|blanket|sejuk|selimut|冷|被子", "I feel cold. Can I have a blanket?", "Saya sejuk. Boleh beri saya selimut?", "我觉得冷，可以给我被子吗？"},
        {"hot|fan|panas|kipas|热|风扇", "I feel hot. Can you turn on the fan?", "Saya panas. Boleh buka kipas?", "我觉得热，可以开风扇吗？"},
        {"tired|rest|sleep|penat|rehat|tidur|累|休息|睡", "I am tired. I want to rest.", "Saya penat. Saya mahu berehat.", "我累了，我想休息。"},
        {"medicine|pill|ubat|药|吃药", "Is it time for my medicine?", "Sudah masa makan ubat?", "是不是该吃药了？"},
        {"home|go home|balik|rumah|回家", "I want to go home.", "Saya mahu balik rumah.", "我想回家。"},
        {"help|tolong|帮|帮忙", "Can you help me, please?", "Boleh tolong saya?", "可以帮我吗？"},
        {"come|here|sini|datang|过来", "Can you come here, please?", "Boleh datang ke sini?", "可以过来一下吗？"},
        {"nurse|jururawat|护士", "Can you call the nurse, please?", "Boleh panggil jururawat?", "可以帮我叫护士吗？"},
        {"doctor|doktor|医生", "I would like to see the doctor.", "Saya mahu jumpa doktor.", "我想见医生。"},
        {"family|keluarga|家人", "Can you call my family, please?", "Boleh telefon keluarga saya?", "可以帮我打给家人吗？"},
        {"phone|call|telefon|panggil|电话|打电话", "Can you help me make a phone call?", "Boleh tolong saya buat panggilan?", "可以帮我打个电话吗？"},
        {"wait|sekejap|tunggu|等一下", "Please wait a moment. I am still thinking.", "Tunggu sekejap. Saya masih berfikir.", "请等一下，我还在想。"},
        {"slow|slowly|perlahan|慢", "Please speak slowly.", "Tolong cakap perlahan.", "请说慢一点。"},
        {"again|repeat|ulang|重复|再说", "Can you say that again, please?", "Boleh ulang sekali lagi?", "可以再说一次吗？"},
        {"understand|faham|明白|懂", "I don't understand. Please say it another way.", "Saya tak faham. Cuba cakap cara lain.", "我听不懂，请换个说法。"},
        {"thank|thanks|terima kasih|谢谢", "Thank you.", "Terima kasih.", "谢谢。"},
        {"sorry|maaf|对不起", "Sorry.", "Maaf.", "对不起。"},
        {"bath|shower|mandi|洗澡", "I would like to take a bath.", "Saya mahu mandi.", "我想洗澡。"},
        {"clothes|change|baju|tukar|衣服|换", "I would like to change my clothes.", "Saya mahu tukar baju.", "我想换衣服。"},
        {"sit|up|duduk|坐", "Can you help me sit up?", "Boleh tolong saya duduk?", "可以扶我坐起来吗？"},
        {"lie|down|baring|躺", "I want to lie down.", "Saya mahu baring.", "我想躺下。"},
        {"walk|jalan|走|散步", "I want to go for a walk.", "Saya mahu berjalan.", "我想出去走走。"},
        {"light|lampu|灯", "Can you turn the light on or off?", "Boleh buka atau tutup lampu?", "可以开灯或关灯吗？"},
        {"noise|quiet|bising|senyap|吵|安静", "It is too noisy. Can it be quieter?", "Terlalu bising. Boleh senyap sikit?", "太吵了，可以安静一点吗？"},
        {"tv|television|televisyen|电视", "Can you turn on the TV?", "Boleh buka TV?", "可以开电视吗？"},
        {"glasses|spectacles|cermin mata|眼镜", "Can you pass me my glasses?", "Boleh beri cermin mata saya?", "可以把眼镜给我吗？"},
        {"pillow|bantal|枕头", "Can I have another pillow?", "Boleh beri saya bantal lagi?", "可以再给我一个枕头吗？"},
        {"visit|visitor|lawat|melawat|探望", "I would like someone to visit me.", "Saya mahu orang datang melawat.", "我希望有人来看我。"},
        {"later|nanti|等下|待会", "Can we do it later?", "Boleh buat nanti?", "可以等一下再做吗？"},
        {"happy|gembira|开心", "I feel good today.", "Saya rasa baik hari ini.", "我今天感觉很好。"},
        {"sad|lonely|sedih|sunyi|难过|孤单", "I feel sad. Can you stay with me?", "Saya sedih. Boleh temankan saya?", "我很难过，可以陪我吗？"},
        {"scared|afraid|takut|怕|害怕", "I feel scared. Please stay with me.", "Saya takut. Tolong temankan saya.", "我很害怕，请陪着我。"}
    };

    /**
     * V1 uses this smaller, reviewed subset when the hybrid library cannot help.
     * The entire input must match a tag. These entries express a simple request
     * for the named item or a conventional greeting without adding a person,
     * symptom, time, quantity, polarity or another need.
     */
    public Suggestion reviewedPhrase(String requestId, String keywords, String language) {
        if (keywords == null || "my-mix".equals(language)) return null;
        String exact = keywords.strip().toLowerCase(Locale.ROOT).replaceFirst("[.。]$", "").strip();
        if (!exact.matches("rice|nasi|饭|porridge|bubur|粥|kopi|coffee|咖啡|teh|tea|茶|thanks|terima kasih|谢谢|sorry|maaf|对不起")) {
            return null;
        }
        int column = switch (language) {
            case "ms-MY" -> 2;
            case "zh-MY" -> 3;
            default -> 1;
        };
        for (int i = 0; i < PHRASEBOOK.length; i++) {
            for (String tag : PHRASEBOOK[i][0].split("[|]")) {
                if (exact.equals(tag)) {
                    String text = PHRASEBOOK[i][column];
                    // Some Mandarin entries supply a specific bowl or cup.
                    if (column == 3 && (text.contains("一碗") || text.contains("一杯"))) return null;
                    return new Suggestion("BI" + i, requestId, text, Codes.SOURCE_BUILTIN);
                }
            }
        }
        return null;
    }

    /** Saved phrases first, then built-in phrases, then the keywords themselves (always last). */
    public Suggestion[] offline(String requestId, String keywords, String languageStyle, Suggestion[] saved)
    {
        return offline(requestId, keywords, keywords, languageStyle, saved);
    }

    /** D12: matchText may add personal-dictionary meanings so "teh O = tea" also finds the tea sentence. */
    public Suggestion[] offline(String requestId, String keywords, String matchText, String languageStyle, Suggestion[] saved)
    {
        if (!CommunicationRules.hasText(requestId) || !CommunicationRules.isValidKeywords(keywords))
        {
            return new Suggestion[0];
        }
        Suggestion[] result = new Suggestion[MAX_CHOICES];
        int count = 0;
        if (saved != null)
        {
            for (int i = 0; i < saved.length && count < MAX_CHOICES - 1; i++)
            {
                if (saved[i] != null) result[count++] = saved[i];
            }
        }
        int column = column(keywords, languageStyle);
        int[] order = ranked(matchText == null ? keywords : matchText);
        for (int i = 0; i < order.length && count < MAX_CHOICES - 1; i++)
        {
            String text = PHRASEBOOK[order[i]][column];
            if (!contains(result, count, text))
            {
                result[count++] = new Suggestion("BI" + order[i], requestId.trim(), text, Codes.SOURCE_BUILTIN);
            }
        }
        String own = keywordSentence(keywords);
        if (CommunicationRules.isValidSentence(own) && !contains(result, count, own))
        {
            result[count++] = new Suggestion("KW", requestId.trim(), own, Codes.SOURCE_KEYWORDS);
        }
        Suggestion[] trimmed = new Suggestion[count];
        for (int i = 0; i < count; i++) trimmed[i] = result[i];
        return trimmed;
    }

    /** Layer 4: "drink, water" becomes "Drink. Water." so it can be shown and read aloud as it is. */
    public static String keywordSentence(String keywords)
    {
        if (keywords == null) return "";
        String[] parts = keywords.trim().split("[,，、;；/]+");
        StringBuilder sentence = new StringBuilder();
        for (int i = 0; i < parts.length; i++)
        {
            String part = parts[i].trim();
            if (part.isEmpty()) continue;
            boolean chinese = hasChinese(part);
            if (sentence.length() > 0 && !chinese) sentence.append(' ');
            sentence.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
            char last = part.charAt(part.length() - 1);
            if (".!?。！？".indexOf(last) < 0) sentence.append(chinese ? '。' : '.');
        }
        return sentence.toString();
    }

    /** 1 = English, 2 = Malay, 3 = Chinese. Chinese keywords win; otherwise the profile's language style decides. */
    static int column(String keywords, String languageStyle)
    {
        if (hasChinese(keywords)) return 3;
        String style = languageStyle == null ? "" : languageStyle.toLowerCase(Locale.ROOT);
        if (style.contains("chinese") || style.contains("中文") || style.contains("mandarin")) return 3;
        if (style.contains("melayu") || style.contains("malay")) return 2;
        return 1;
    }

    /** Phrasebook rows that share at least one tag with the keywords, best match first. */
    static int[] ranked(String keywords)
    {
        int[] scores = new int[PHRASEBOOK.length];
        int matches = 0;
        String lower = " " + keywords.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ") + " ";
        for (int row = 0; row < PHRASEBOOK.length; row++)
        {
            String[] tags = PHRASEBOOK[row][0].split("\\|");
            for (int t = 0; t < tags.length; t++)
            {
                if (matchesTag(lower, keywords, tags[t])) scores[row]++;
            }
            if (scores[row] > 0) matches++;
        }
        int[] order = new int[matches];
        for (int i = 0; i < matches; i++)
        {
            int best = -1;
            for (int row = 0; row < scores.length; row++)
            {
                if (scores[row] > 0 && (best < 0 || scores[row] > scores[best])) best = row;
            }
            order[i] = best;
            scores[best] = 0; // taken
        }
        return order;
    }

    private static boolean matchesTag(String paddedLower, String original, String tag)
    {
        if (hasChinese(tag)) return original.contains(tag);
        return paddedLower.contains(" " + tag + " ");
    }

    static boolean hasChinese(String text)
    {
        for (int i = 0; text != null && i < text.length(); i++)
        {
            if (Character.UnicodeScript.of(text.charAt(i)) == Character.UnicodeScript.HAN) return true;
        }
        return false;
    }

    private static boolean contains(Suggestion[] list, int count, String text)
    {
        for (int i = 0; i < count; i++)
        {
            if (list[i].getText().trim().equalsIgnoreCase(text.trim())) return true;
        }
        return false;
    }
}
