package mywords.hybrid;

import java.util.Locale;
import java.util.regex.Pattern;

/** Restricts V1 optional requests to ordinary language without sensitive or unresolved details. */
public final class IntentExpansion {
    private static final EmergencyScreen EMERGENCY = new EmergencyScreen();
    private static final Pattern CAUTION = Pattern.compile(
            "\\b(?:bill|bills|bank|invoice|invoices|paid|pay|payment|payments|cash|money|price|prices|refund|"
            + "debt|loan|transfer|ringgit|credit card|duit|wang|hutang|bayar|bil|akaun|harga|resit|"
            + "doctor|nurse|clinic|medical|patient|allerg\\w*|fever|vomit\\w*|diarrh\\w*|diabet\\w*|"
            + "asthma|infection|injur\\w*|insulin|demam|muntah|cirit\\w*|kencing manis|alahan|doktor|klinik|pesakit|"
            + "police|fire|gas leak|danger|password|pin code|passport|police report|sue|court|"
            + "polis|bahaya|bomba|kebakaran|kata laluan|mahkamah|"
            + "maybe|perhaps|unsure|uncertain|not sure|which (?:one|thing)|that one|"
            + "mungkin|entah|mana satu|yang tu)\\b"
            + "|付款|付钱|付錢|还钱|還錢|缴费|繳費|银行|銀行|账单|帳單|轉帳|转账|欠钱|欠錢|退款|"
            + "上药|上藥|醫生|医生|病人|看病|過敏|过敏|發燒|发烧|糖尿病|呕吐|嘔吐|拉肚子|受伤|受傷|"
            + "报警|報警|警察|火灾|火災|煤气|煤氣|密碼|密码|護照|护照|法院|"
            + "可能|也许|也許|不确定|不確定|(?:那个|那個|这个|這個)$");
    private static final Pattern QUANTITY = Pattern.compile(
            "\\p{N}|[$£€¥￥]|\\b(?:zero|one|two|three|four|five|six|seven|eight|nine|ten|"
            + "eleven|twelve|hundred|thousand|half|double|single|pair|couple|few|several|"
            + "first|second|third|once|twice|"
            + "satu|dua|tiga|empat|lima|enam|tujuh|lapan|sembilan|sepuluh|setengah|pasang|belas|"
            + "pertama|kedua|ketiga)\\b"
            + "|[零一二两兩三四五六七八九十百千万萬]+(?:[个個杯碗件张張份瓶位粒盒次岁歲元]|点钟|點鐘)|"
            + "半[个個杯碗份瓶]|(?:第[一二三四五六七八九十]+)");
    private static final Pattern REQUEST = Pattern.compile(
            "(?iu)^(?:(?:can|could|would|may|will|do you know|do you mind|is there|are there|"
            + "what|where|how|boleh|sudi|ada|apa|mana|bagaimana|macam mana)\\b"
            + "|(?:(?:我|你)[们們]?|您)?(?:可以|能|方便|愿意|願意)"
            + "|请问|請問|有|哪里|哪裡|怎么|怎麼)[^.?!。？！;；]+[?？]$");
    private static final Pattern END_PUNCTUATION = Pattern.compile("[.!?。！？]+$");

    private IntentExpansion() {}

    public static boolean allows(String text) {
        if (text == null || text.isBlank()) return false;
        String normalized = Text.normalize(text);
        return !Text.hasNegation(normalized) && !Text.hasTiming(normalized)
                && !Text.sensitiveWording(normalized) && !HybridEngine.mentionsMedication(normalized)
                && !CAUTION.matcher(normalized).find() && !QUANTITY.matcher(text.toLowerCase(Locale.ROOT)).find()
                && Text.interruptedFocus(text) == null && EMERGENCY.evaluate(text).level() == EmergencyScreen.Level.NONE;
    }

    static boolean optionalRequest(String direct, String text) {
        return REQUEST.matcher(requestClause(direct, text)).matches();
    }

    /** Separate the optional question from an exact repetition of the direct sentence. */
    static String requestClause(String direct, String text) {
        String stem = END_PUNCTUATION.matcher(direct).replaceFirst("");
        if (text.startsWith(stem) && text.length() > stem.length()
                && ".,。！，".indexOf(text.charAt(stem.length())) >= 0) {
            return text.substring(stem.length() + 1).strip();
        }
        if (text.endsWith(direct)) {
            return text.substring(0, text.length() - direct.length()).strip();
        }
        return text;
    }
}
