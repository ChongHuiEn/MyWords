package mywords.hybrid;

public final class TimingAnchorChecks {
    private static int failures;
    private static int checks;

    public static void main(String[] args) {
        expect(true, "提醒姐姐明早带钥匙，也跟她说我今晚不回家",
                "请提醒姐姐明天早上带钥匙，也跟她说我今晚不回家。");
        expect(true, "明早交表格", "明天早上交表格");
        expect(true, "明天早上交表格", "明早交表格");
        expect(true, "明早先开窗，今晚才关门", "明天早上先开窗，今晚才关门");
        expect(false, "明早交表格", "交表格");
        expect(false, "交表格", "明早交表格");
        expect(false, "明早交表格", "今晚交表格");
        expect(false, "明早交表格", "明天下午交表格");
        expect(false, "明早交表格", "明天交表格");
        expect(false, "明早交表格", "早上交表格");
        expect(false, "明早先开窗，今晚才关门", "今晚先开窗，明天早上才关门");
        expect(false, "明早交表格", "明天早上交表格，明天早上查收");
        expect(false, "明早出门 tanpa air", "明天早上出门 tanpa makanan");
        expect(false, "明早交表格 lah", "明天早上交表格 lor");
        expect(false, "tomorrow morning send the letter", "tonight send the letter");
        expect(false, "esok hantar surat", "nanti hantar surat");
        expect(true, "今天，讲错，明早交表格", "明天早上交表格");
        expect(false, "今天，讲错，明早交表格", "今天交表格");
        if (failures != 0) throw new AssertionError(failures + " of " + checks + " timing checks failed");
        System.out.println(checks + " timing anchor checks passed");
    }

    private static void expect(boolean expected, String input, String candidate) {
        checks++;
        boolean accepted = Text.preservesAnchors(Text.normalize(input), Text.activeWording(input),
                Text.normalize(candidate));
        if (accepted != expected) {
            failures++;
            System.out.println("Expected " + expected + ", got " + accepted + ": " + input + " -> " + candidate);
        }
    }
}
