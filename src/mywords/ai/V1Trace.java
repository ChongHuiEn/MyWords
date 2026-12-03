package mywords.ai;

/** Optional diagnostics for one loopback request. The caller clears them when sending its reply. */
public final class V1Trace {
    private static final ThreadLocal<StringBuilder> EVENTS = new ThreadLocal<>();

    private V1Trace() {}

    public static boolean enabled() {
        return Boolean.getBoolean("mywords.v1.trace");
    }

    public static void start() {
        EVENTS.set(new StringBuilder());
    }

    public static void record(String stage, String detail) {
        StringBuilder events = EVENTS.get();
        if (events == null) return;
        if (events.length() > 0) events.append(',');
        events.append("{\"stage\":").append(AIResponseParser.quote(stage))
                .append(",\"detail\":").append(detail == null ? "null" : AIResponseParser.quote(detail)).append('}');
    }

    public static String attach(String response) {
        return response.substring(0, response.length() - 1) + ",\"trace\":[" + EVENTS.get() + "]}";
    }

    public static void clear() {
        EVENTS.remove();
    }
}
