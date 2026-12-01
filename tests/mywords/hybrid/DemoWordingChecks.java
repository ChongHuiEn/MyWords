package mywords.hybrid;

public final class DemoWordingChecks {
    private static int failures;

    public static void main(String[] args) {
        HybridEngine engine = new HybridEngine();

        var quantity = engine.begin(1, "For the cups, I need another… Wait, let me count the guests.", Language.EN, true);
        check(quantity.action().equals("clarify") && !quantity.modelNeeded()
                && quantity.output().prompt().equals("How many do you need?"),
                "ask for an unfinished quantity before a provider can guess");

        var selection = engine.begin(2, "Ada dua fail. Bagi saya yang… sekejap, saya nak ingat yang mana satu.", Language.MS, false);
        check(selection.action().equals("clarify") && !selection.modelNeeded()
                && selection.output().prompt().equals("Barang yang mana?"),
                "ask which item when the speaker explicitly stops to choose");

        var completeQuantity = engine.begin(3, "I need another two cups. Wait, let me count the guests.", Language.EN, true);
        check(completeQuantity.modelNeeded(), "keep a stated quantity available for generation");

        var completeSelection = engine.begin(4, "Bagi saya yang biru. Sekejap, saya nak ingat sorang lagi.", Language.MS, true);
        check(completeSelection.modelNeeded(), "keep a named selection available for generation");

        var pending = engine.begin(5, "Air dah surut nanti baru alih barang dekat pintu.", Language.MS, true);
        String changed = "Air dah surut, nanti baru alih barang dekat pintu.";
        check(engine.complete(pending, 5, true, suggestion(changed)).candidate() == null,
                "reject an edit that turns a pending Malay condition into an assertion");
        String faithful = "Air dah surut nanti baru alih barang dekat pintu.";
        var retained = engine.complete(pending, 5, true, suggestion(faithful)).candidate();
        check(retained != null && retained.text().equals(faithful), "accept the original Malay timing clause");

        var question = engine.begin(6, "Tolong tambah kerusi untuk tetamu.", Language.MS, true);
        var focused = engine.complete(question, 6, true,
                "{\"version\":1,\"action\":\"clarify\",\"candidates\":[],\"prompt\":\"HOW_MANY?\"}");
        check(focused.action().equals("clarify") && focused.output().prompt().equals("Awak nak berapa?"),
                "localize the approved quantity question code");

        var urgent = engine.begin(7, "I can't breathe. I need another… Wait, let me count the guests.", Language.EN, true);
        check(urgent.action().equals("urgent") && !urgent.modelNeeded(), "keep emergency screening first");

        if (failures > 0) throw new AssertionError(failures + " demo wording checks failed");
        System.out.println("8 demo wording checks passed");
    }

    private static String suggestion(String text) {
        return "{\"version\":1,\"action\":\"suggest\",\"candidates\":["
                + "{\"intent\":\"REQUEST_ACTION\",\"text\":\"" + text + "\"}],\"prompt\":null}";
    }

    private static void check(boolean condition, String label) {
        if (!condition) {
            System.err.println("FAIL: " + label);
            failures++;
        }
    }
}
