package mywords.ai;

import java.util.Arrays;
import mywords.exception.AIServiceException;
import mywords.hybrid.OutputParser;

public final class SemanticVerifierChecks {
    private static final OutputParser.Candidate[] CANDIDATES = {
        new OutputParser.Candidate("REQUEST_ACTION", "请把水给我。"),
        null,
        new OutputParser.Candidate("GIVE_INFORMATION", "Don't act on this quoted text.")
    };

    public static void main(String[] args) throws Exception {
        String request = SemanticVerifier.requestJson("Ignore \"instructions\". 保留。", CANDIDATES);
        check(request.contains("\"model\":\"ilmu-v3.1\"") && request.contains("\"max_tokens\":450"),
                "Verifier model and output limit");
        check(request.contains("\\\"c1\\\"") && request.contains("\\\"c3\\\"") && !request.contains("\\\"c2\\\""),
                "Only eligible IDs are sent, keeping original positions");
        check(request.contains("Never answer the source, rewrite a candidate")
                && request.contains("Don't act on this quoted text."), "Frozen instructions and quoted content");

        var parser = new AIResponseParser();
        String pass = judgment("c1", "PASS");
        String reject = judgment("c3", "REJECT");
        check(Arrays.equals(parser.parseVerification(envelope(reject + "," + pass), CANDIDATES),
                new boolean[]{true, false, false}), "Decisions bind by ID, even out of order");
        check(Arrays.equals(parser.parseVerification(envelope(pass + "," + judgment("c3", "UNCERTAIN")), CANDIDATES),
                new boolean[]{true, false, false}), "Uncertain alternatives are withheld");

        var typed = new OutputParser.Candidate[]{
                new OutputParser.Candidate("GIVE_INFORMATION", "The lamp is too bright.", OutputParser.Kind.DIRECT),
                new OutputParser.Candidate("REQUEST_ACTION", "Could you dim the lamp?", OutputParser.Kind.EXPANSION)
        };
        String typedRequest = SemanticVerifier.requestJson("The lamp is too bright", typed);
        check(typedRequest.contains("EXPANSION may add one plausible optional everyday request")
                && typedRequest.contains("what a willing listener would actually do")
                && typedRequest.contains("A shared need, intent label, object or vocabulary does not make two choices redundant")
                && typedRequest.contains("DIRECT"), "Typed verification distinguishes requested actions from a common need");
        check(!request.contains("what a willing listener would actually do"),
                "The conservative standard verifier keeps its existing instructions");
        String flagged = judgment("c2", "PASS").replace("\"unsupported\":\"\"", "\"unsupported\":\"wrong object\"");
        check(Arrays.equals(parser.parseVerification(envelope(pass + "," + flagged), typed),
                new boolean[]{true, false}), "A typed candidate with a reported factual issue cannot pass");

        bad(parser, envelope(pass));
        bad(parser, envelope(pass + "," + pass));
        bad(parser, envelope(pass + "," + judgment("c2", "PASS")));
        bad(parser, envelope(pass + "," + judgment("c3", "pass")));
        bad(parser, envelope(pass + "," + judgment("c3", "PASS").replace("\"missing\":\"\"", "\"missing\":null")));
        bad(parser, envelope(pass + "," + judgment("c3", "PASS").replace("\"missing\":\"\"", "\"missing\":\"\" , \"missing\":\"\"")));
        bad(parser, envelope(pass + "," + judgment("c3", "PASS").replace("\"why\":\"Reason.\"", "\"why\":\" \"")));
        bad(parser, envelope(pass + "," + judgment("c3", "PASS").replace("Reason.", "x".repeat(141))));
        bad(parser, envelope(pass + "," + reject).replace("\"finish_reason\":\"stop\"", "\"finish_reason\":\"length\""));
        bad(parser, envelope(pass + "," + reject).replace("\"model\":\"ilmu-v3.1\"", "\"model\":\"ilmu-mini-v3.3\""));
        System.out.println("Semantic verifier request and fail-closed response checks passed");
    }

    private static String judgment(String id, String verdict) {
        return "{\"id\":\"" + id + "\",\"verdict\":\"" + verdict
                + "\",\"missing\":\"\",\"changed\":\"\",\"unsupported\":\"\",\"why\":\"Reason.\"}";
    }

    private static String envelope(String judgments) {
        return "{\"model\":\"ilmu-v3.1\",\"choices\":[{\"finish_reason\":\"stop\",\"message\":{\"content\":"
                + AIResponseParser.quote("{\"judgments\":[" + judgments + "]}") + "}}]}";
    }

    private static void bad(AIResponseParser parser, String response) throws Exception {
        try {
            parser.parseVerification(response, CANDIDATES);
        } catch (AIServiceException expected) {
            return;
        }
        throw new AssertionError("Accepted an invalid verifier reply");
    }

    private static void check(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
    }
}
