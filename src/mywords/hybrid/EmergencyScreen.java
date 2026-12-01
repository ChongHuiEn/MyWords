package mywords.hybrid;

import java.util.Arrays;
import java.util.regex.Pattern;

/** Offline cue matching for displaying help, with no diagnosis or dialing behavior. */
public final class EmergencyScreen {
    public enum Level { NONE, CHECK, SHOW_HELP }
    public enum Timing { UNSTATED, CURRENT, SUDDEN, PAST }
    public enum Subject { SELF, OTHER, UNSTATED }

    public record Result(Level level, Timing timing, Subject subject, String cue, String quotedInput) {}

    private record Cue(String code, Pattern present, Pattern denied, boolean needsOnset) {}
    private record Match(Result result, int clause) {}

    private static final Pattern SEPARATOR = Pattern.compile(
            "[.!?;,，。！？；…\\n]+|(?iu)\\b(?:but|tapi|tetapi|namun)\\b|但是|不过|可是");
    private static final Pattern SENTENCE_END = Pattern.compile("[.!?。！？…\\n]+|(?iu)\\b(?:but|tapi|tetapi|namun)\\b|但是|不过|可是");
    private static final Pattern QUOTATION = Pattern.compile("\"[^\"]*\"|“[^”]*”|「[^」]*」|『[^』]*』|"
            + "(?<![\\p{L}\\p{N}])['‘][^\\n]+?['’](?![\\p{L}\\p{N}])");
    private static final Pattern SUDDEN = words("sudden(?:ly)?|all of a sudden|tiba tiba|mendadak")
            .patternWithHan("突然|忽然|一下子");
    private static final Pattern CURRENT = words("now|currently|still|just (?:fainted|passed out|collapsed)|"
            + "sekarang|masa ini|baru saja|baru (?:pengsan|pitam|rebah)|sedang|tengah|masih")
            .patternWithHan("现在|現在|刚刚|剛剛|此刻|还在|還在");
    private static final Pattern PAST = words("yesterday|last (?:year|week|month|night)|used to|earlier|"
            + "since last (?:year|week|month)|semalam|dulu|minggu lepas|tadi")
            .patternWithHan("昨天|昨晚|之前|以前|上星期|去年|刚才|剛才");
    private static final Pattern BLEEDING_RESOLVED = words("stopped|dah (?:stop|berhenti)|sudah berhenti")
            .patternWithHan("停了|停止了|止住了");
    private static final Pattern UNCERTAIN = words("maybe|possibly|not sure|what if|if|might|could it be|"
            + "mungkin|tak pasti|kalau|rasanya|unsure").patternWithHan("可能|不确定|不確定|如果|会不会|會不會");
    private static final Pattern REPORT = words("example|translate|movie|fictional|practice|video|what does|what is|meaning of|"
            + "contoh|terjemah|filem|lakonan|apa maksud").patternWithHan("例如|翻译|翻譯|电影|電影|剧本|劇本|不是说|不是說|什么意思|什麼意思");
    private static final Pattern INDIRECT = words("said|told (?:me|us)|reported|texted|messaged|kata|cakap|beritahu|"
            + "dengar daripada|dapat tahu").patternWithHan("听说|聽說|说他|說他|说她|說她|告诉我|告訴我");
    private static final Pattern ATTRIBUTED_MESSAGE = words("(?:message|text|voice (?:memo|note|message)|mesej|whatsapp|"
            + "pesanan) (?:is )?(?:from|dari|daripada)|(?:the|a|this) (?:message|text|recording|voice (?:memo|note)) (?:says|said)")
            .patternWithHan("(?:发|發)来的?(?:消息|讯息|訊息)|(?:消息|讯息|訊息)是.{1,12}(?:发|發)的");
    private static final Pattern LINKED_SOURCE = Pattern.compile("^(?:(?:ni|ini|tu|itu|that is|that was|that's|"
            + "this is|this was|it is|it's) |这是|這是|那是)");
    private static final Pattern UNKNOWN_TIME = words("(?:don't|do not|didn't|did not) know (?:when|how long|if|whether)|"
            + "(?:not sure|unsure) (?:when|how long|if|whether)|(?:tak|tidak) tahu (?:bila|bile|sama ada)|"
            + "(?:tak|tidak) tahu.{1,36}(?:ke tidak|ke tak|atau tidak)")
            .patternWithHan("不知道(?:什么时候|甚麼時候|几时|幾時|是不是|是否)|不确定(?:何时|是否)|不確定(?:何時|是否)");
    private static final Pattern RECORDING = words("recording|voice (?:memo|note|clip)|audio (?:clip|recording)|rakaman|audio")
            .patternWithHan("录音|錄音|语音留言|語音留言");
    private static final Pattern PLAYBACK = words("replay|play back|rewind|pause|transcrib(?:e|ing)|subtitles?|edit|"
            + "checking what|main semula|ulang rakaman|sarikata").patternWithHan("重播|回放|播放|字幕|转录|轉錄");
    private static final Pattern REHEARSAL = words("(?:script|skrip)|rehearsal|lakonan|dialog (?:drama|filem)")
            .patternWithHan("剧本|劇本|排练|排練");
    private static final Pattern OTHER = words("he|she|they|him|her|father|mother|child|children|kid|baby|boy|girl|"
            + "dad|mum|mom|someone|sister|brother|cousin|uncle|aunt|neighbou?r|dia|beliau|mereka|ayah|ibu|mak|bapa|"
            + "adik|abang|kakak|sepupu|pak cik|mak cik|kawan|jiran|budak|kanak kanak")
            .patternWithHan("(?:我(?:的)?爸|我(?:的)?妈|我(?:的)?媽|我(?:的)?朋友|我(?:的)?孩子|他|她|爸爸|妈妈|媽媽|小孩|小朋友|婴儿|嬰兒)");
    private static final Pattern SELF = words("i|i'm|my|me|saya|aku").patternWithHan("我");
    private static final Pattern FALL_FRAGMENT = Pattern.compile(
            "(?:(?:i|he|she|they) (?:just )?)?fell|(?:(?:saya|aku|dia) (?:baru )?)?jatuh|(?:我|他|她)?(?:刚)?(?:跌倒|摔倒)");
    private static final Pattern RISE_FRAGMENT = words("can(?:not|'t) (?:get up|stand|bangun)|tak (?:boleh|dapat) (?:bangun|berdiri)")
            .patternWithHan("起不来|起不來|站不起|无法站|無法站");
    private static final String COLLAPSE_LATIN = "collaps(?:e[ds]?|ing)|(?:tumbang|rebah)";
    private static final String COLLAPSE_HAN = "倒下|倒地|昏倒";
    private static final Pattern COLLAPSE = words(COLLAPSE_LATIN).patternWithHan(COLLAPSE_HAN);
    private static final Pattern NO_RESPONSE = words("(?:didn't|did not|doesn't|does not|won't) (?:answer|respond|react)|"
            + "(?:not|isn't|wasn't) (?:answering|responding|reacting)|no response|unresponsive|"
            + "(?:tak|tidak|tiada) (?:jawab|menjawab|respon|respons|menyahut|sahut)")
            .patternWithHan("没回应|沒回應|没有回应|沒有回應|没反应|沒反應|没有反应|沒有反應|叫不应|叫不應");
    private static final Pattern RESPONSE_ATTEMPT = words("called out|called (?:to|him|her|their name)|shook (?:him|her|them)|"
            + "(?:bila|bila saya|bila aku|saya|aku|i) panggil").patternWithHan("我叫|摇了摇|搖了搖");
    private static final Pattern BODY = words("hand|arm|finger[s]?|leg|foot|feet|head|neck|body|jari|tangan|lengan|kaki|kepala|badan")
            .patternWithHan("手|脚|腳|腿|头|頭|脖子|身体|身體");
    private static final Pattern MACHINE = words("machine|machinery|engine|conveyor|roller[s]?|gear[s]?|press|mesin|jentera|penggelek")
            .patternWithHan("机器|機器|机械|機械|传送带|傳送帶|滚轮|滾輪|引擎");
    private static final Pattern MACHINE_REFERENCE = words("it(?:'s)?|still|masih|mesinnya")
            .patternWithHan("它|还在|還在");
    private static final Pattern RUNNING = words("(?:still |keeps? |is |it's )?(?:moving|running|spinning|operating|turning)|"
            + "(?:masih |tengah |sedang )?(?:bergerak|berputar|berjalan|beroperasi)")
            .patternWithHan("还在转|還在轉|还在动|還在動|正在运转|正在運轉|继续转|繼續轉");
    private static final Pattern STOPPED = words("(?:not|isn't|wasn't|no longer) (?:moving|running|spinning|operating|turning)|"
            + "(?:tak|tidak) (?:bergerak|berputar|berjalan|beroperasi)")
            .patternWithHan("(?:没|沒|不)(?:有)?(?:在)?(?:动|動|转|轉|运转|運轉)");
    private static final Pattern OTHER_TRAP_HAZARD = words("burning|on fire|flood(?:ing|ed)?|underwater|under water|wreckage|rubble|"
            + "terbakar|banjir|dalam air|runtuhan").patternWithHan("着火|著火|火场|火場|水下|洪水|废墟|廢墟");
    private static final String CHEST = "chest (?:pains?|hurt[s]?|tightness)|(?:my )?chest (?:really )?(?:hurts?|aches?)"
            + "|(?:sakit|sesak) dada|dada (?:(?:saya|aku|dia|i) )?(?:sakit|ketat|sesak)|chest (?:is )?sakit";
    private static final String BREATH = "can(?:not|'t) (?:breathe|catch (?:my|their|his|her) breath|get enough air)"
            + "|(?:unable|struggling) to breathe|difficulty breathing|short(?:ness)? of breath"
            + "|(?:not|isn't|aren't|wasn't|weren't) breathing|(?:stopped|stops) breathing|breathing (?:has |had )?stopped"
            + "|no breath(?:ing)?(?! (?:difficult(?:y|ies)|problems?|issues?|trouble|exercises?|techniques?|practice)\\b)"
            + "|susah (?:nak )?(?:breathe|bernafas|tarik nafas)|(?:tak|tidak) (?:boleh |dapat )?(?:tarik nafas|bernafas)"
            + "|(?:tiada|tak ada|tidak ada) nafas|(?:nafas|pernafasan) (?:dah |sudah )?terhenti|sesak nafas";
    private static final String AMBULANCE = "(?:call|get|need|panggil|telefon|hubungi|perlukan) "
            + "(?:(?:an?|the|satu) )?(?:ambulance|ambulans|paramedics)|(?:call|dial|telefon|hubungi) 999";
    private static final String SPEECH = "can(?:not|'t) (?:speak|talk)|unable to (?:speak|talk)|"
            + "(?:tak|tidak) boleh (?:bercakap|cakap)|speech (?:gone|slurred)|(?:speech|percakapan) jadi pelat";

    private static final Cue[] CUES = {
            cue("BREATHING", BREATH, "呼吸(?:不到气|不到氣|困难|困難)|喘不过气|喘不過氣|"
                    + "不能呼吸|吸不到气|吸不到氣|透不过气|透不過氣|没有呼吸(?!困难|困難)|沒有呼吸(?!困难|困難)|呼吸停止|停止呼吸",
                    "(?:no|without) (?:difficulty breathing|shortness of breath)|(?:not|never) unable to breathe|"
                    + "(?:tidak|tak) (?:sesak nafas|susah (?:nak )?bernafas)|(?:hasn't|has not|hadn't|had not|never) stopped breathing",
                    "没有呼吸困难|沒有呼吸困難|并非不能呼吸|並非不能呼吸", false),
            cue("CHOKING", "chok(?:e[ds]?|ing)(?! (?:up|back|under (?:the )?pressure)\\b)|"
                    + "(?:blocked|obstructed) airway|airway (?:is )?(?:blocked|obstructed)|"
                    + "(?:something|food) (?:is )?(?:stuck|lodged) in (?:my |his |her |their |the )?throat|"
                    + "tersedak|tercekik|(?:benda|makanan) tersekat (?:di|dalam) tekak",
                    "噎住|哽住|呛住|嗆住|卡住(?:了)?(?:喉咙|喉嚨|气管|氣管)|(?:喉咙|喉嚨|气管|氣管).{0,9}(?:卡住|堵住|塞住)",
                    "(?:not|never|no longer|wasn't|isn't) (?:really )?choking|(?:didn't|did not) choke|"
                    + "(?:bukan|tak|tidak) (?:tersedak|tercekik)",
                    "(?:没|沒|没有|沒有|不是)(?:被)?(?:噎住|哽住|呛住|嗆住|卡住)", false),
            cue("CHEST", CHEST, "胸(?:口|部)?(?:很|有点|有點)?(?:疼|痛|疼痛|紧|緊)",
                    "(?:no|without|denies|don't have|do not have|not having|not experiencing) (?:any )?chest (?:pain|tightness)"
                    + "|chest (?:does not|doesn't) hurt|(?:tiada|tak(?: ada)?|tidak(?: ada)?) sakit dada"
                    + "|dada (?:(?:saya|aku|dia|i) )?(?:tak|tidak) sakit|chest (?:tak|tidak) sakit",
                    "胸(?:口|部)?(?:不|没|沒)(?:疼|痛|疼痛)|(?:没有|沒有|无|無)胸(?:口|部)?(?:疼|痛)", false),
            cue("AMBULANCE", AMBULANCE, "(?:叫|喊|联系|聯繫|呼叫)救护车|(?:叫|喊|联系|聯繫|呼叫)救護車",
                    "(?:do not|don't|no need to|never) (?:call|get|dial) (?:an? |the )?(?:ambulance|paramedics|999)"
                    + "|(?:jangan|tak perlu) (?:panggil|telefon|hubungi) (?:ambulans|999)",
                    "(?:不要|不用|不必)(?:帮我|幫我)?(?:叫|喊|联系|聯繫)救(?:护车|護車)", false),
            cue("FALL", "(?:fell|fall|jatuh)(?: [\\p{L}']+){0,8} "
                    + "(?:can(?:not|'t) (?:get up|stand|bangun)|tak (?:boleh|dapat) (?:bangun|berdiri))",
                    "(?:跌倒|摔倒|摔了).{0,14}(?:起不来|起不來|站不起|无法站|無法站)",
                    "did not fall|didn't fall|tak jatuh|tidak jatuh", "没有跌倒|沒有跌倒|没摔倒|沒摔倒", false),
            cue("SPEECH_CHANGE", SPEECH, "说不出话|說不出話|不能说话|不能說話|不会说话|不會說話|说不清楚话|說不清楚話",
                    "(?:no|without) (?:slurred speech|speech difficulties)", "没有说话困难|沒有說話困難", true),
            cue("ONE_SIDED_CHANGE", "(?:one|left|right) (?:arm|hand|leg)(?: (?:is|feels|became|now)){0,2} "
                    + "(?:weak|numb|can(?:not|'t) move)|sebelah (?:lengan|tangan|kaki) (?:jadi )?lemah|"
                    + "(?:lengan|tangan|kaki) (?:kiri|kanan) (?:tak boleh gerak|lemah)",
                    "(?:一边|一邊|一侧|一側|左|右)(?:手臂|胳膊|手|腿|脚|腳).{0,10}(?:无力|無力|没力|沒力|不能动|不能動|cannot move)"
                    + "|(?:one|left|right) (?:arm|hand|leg)\\s*(?:没力|沒力|无力|無力)|(?:一边|一邊)的(?:手|胳膊)(?:突然)?(?:没力|沒力)",
                    "no arm weakness|no one sided weakness|lengan tak lemah",
                    "单侧没有无力|單側沒有無力|手臂没有无力|手臂沒有無力", true),
            cue("HEAVY_BLEEDING", "bleeding (?:heavily|a lot|won't stop|banyak)|(?:heavy|a lot of) bleeding|"
                    + "darah (?:banyak|tak berhenti)|berdarah banyak|pendarahan banyak",
                    "大量流血|流了?很多血|流血不止|血止不住",
                    "no heavy bleeding|bleeding stopped|darah sudah berhenti", "流血已经停止|流血已停止", false),
            cue("UNRESPONSIVE", "unresponsive|(?:won't|wouldn't|can't|couldn't|cannot|could not|would not) wake up|"
                    + "(?:cannot|can't|couldn't|could not) wake (?:him|her|them) up|"
                    + "(?:tak|tidak) (?:sedar(?:kan diri)?|bangun bila dipanggil)|pengsan tak sedar",
                    "叫不醒|无反应|無反應|失去意识|失去意識",
                    "(?:not|no longer) unresponsive|awake now|dah sedar", "已经醒了|已經醒了", false),
            cue("FAINTING", "faint(?:s|ed|ing)|pass(?:ed|es|ing) out|pengsan|pitam",
                    "晕倒|暈倒|昏过去|昏過去", "(?:didn't|did not) (?:faint|pass out)|(?:not|isn't|wasn't|no) (?:fainting|passing out)"
                    + "|(?:tak|tidak|bukan) (?:pengsan|pitam)",
                    "(?:没|沒|没有|沒有)有?(?:晕倒|暈倒|昏过去|昏過去)", false),
            cue("COLLAPSE", COLLAPSE_LATIN, COLLAPSE_HAN, "(?:didn't|did not) collapse|(?:tak|tidak|bukan) (?:tumbang|rebah)",
                    "(?:没|沒|没有|沒有)(?:倒下|倒地|昏倒)", false),
            cue("ENTRAPMENT", "(?:stuck|trapped|caught|wedged|pinned|jammed)|(?:tersangkut|tersepit|terperangkap|terjepit)",
                    "卡住|被困|困住|夹住|夾住|压住|壓住", "(?:isn't|wasn't|not|no longer) (?:stuck|trapped|caught|wedged|pinned|jammed)|"
                    + "(?:tak|tidak|bukan) (?:tersangkut|tersepit|terperangkap|terjepit)",
                    "(?:没|沒|没有|沒有)(?:被困|卡住|困住|夹住|夾住|压住|壓住)", false)
    };

    public Result evaluate(String input) {
        if (input == null || input.isBlank() || input.length() > Text.MAX_INPUT) {
            return new Result(Level.NONE, Timing.UNSTATED, Subject.UNSTATED, null, null);
        }
        String[] clauses = clauses(withoutRecordedQuotes(input));
        Subject overallSubject = subject(String.join(" ", clauses));
        Result best = new Result(Level.NONE, Timing.UNSTATED, overallSubject, null, null);
        int subjectCount = Subject.values().length;
        Match[][] urgent = new Match[CUES.length][subjectCount];
        Match[][] denials = new Match[CUES.length][subjectCount];
        String quote = input.strip();
        for (int position = 0; position < clauses.length; position++) {
            String clause = clauses[position];
            String previous = position > 0 ? clauses[position - 1] : "";
            boolean joinFall = FALL_FRAGMENT.matcher(previous).matches() && RISE_FRAGMENT.matcher(clause).find()
                    && (subject(clause) == Subject.UNSTATED || subject(clause) == subject(previous));
            if (joinFall) clause = previous + " " + clause;
            Subject localSubject = subject(clause);
            Timing clauseTime = timing(clause);
            boolean qualified = UNCERTAIN.matcher(clause).find() || REPORT.matcher(clause).find()
                    || UNKNOWN_TIME.matcher(clause).find();
            String following = position + 1 < clauses.length ? clauses[position + 1] : null;
            boolean messageFollows = following != null && mentionsSourceOfPreviousClause(following, clauseTime);
            boolean attributed = messageFollows || ATTRIBUTED_MESSAGE.matcher(clause).find()
                    || INDIRECT.matcher(clause).find();
            boolean timeUnknown = attributed && hasUnknownTiming(clauses, position);
            String collapseContext = position > 1 && RESPONSE_ATTEMPT.matcher(previous).find()
                    ? clauses[position - 2] : previous;
            for (int i = 0; i < CUES.length; i++) {
                Cue cue = CUES[i];
                String evidence = clause;
                Timing time = clauseTime;
                Subject subject = localSubject;
                boolean collapse = cue.code().equals("COLLAPSE");
                if (collapse && joinsCollapse(collapseContext, clause)) {
                    evidence = collapseContext + " " + clause;
                    if (subject(collapseContext) != Subject.UNSTATED) subject = subject(collapseContext);
                    if (time == Timing.UNSTATED) time = timing(collapseContext);
                }
                if (messageFollows && subject(following) != Subject.UNSTATED) subject = subject(following);
                if (timeUnknown) time = Timing.UNSTATED;

                boolean denied = cue.denied().matcher(evidence).find();
                boolean present = cue.present().matcher(evidence).find();
                boolean entrapment = cue.code().equals("ENTRAPMENT");
                boolean fainting = cue.code().equals("FAINTING");
                if (!denied && !present) continue;
                if (entrapment && !hasTrapContext(evidence, previous, time, subject)) continue;
                if (entrapment && time != Timing.PAST && hasFollowingMachineMovement(evidence, following)) {
                    evidence += " " + following;
                    if (time == Timing.UNSTATED) time = timing(following);
                }
                if (collapse && !NO_RESPONSE.matcher(evidence).find()) continue;

                if (present && cue.code().equals("HEAVY_BLEEDING")
                        && lastStart(BLEEDING_RESOLVED, evidence) > lastStart(cue.present(), evidence)) {
                    time = Timing.PAST;
                }
                boolean uncertainCue = qualified || timeUnknown || attributed && time == Timing.UNSTATED
                        || fainting && (subject == Subject.UNSTATED || time == Timing.UNSTATED)
                        || entrapment && !hasActiveHazard(evidence, time);
                if (subject == Subject.UNSTATED && !fainting && !collapse) subject = overallSubject;

                Level level;
                if (denied) {
                    // A second occurrence of the cue in the same clause may contradict the denial.
                    String remaining = cue.denied().matcher(evidence).replaceAll(" ");
                    level = cue.present().matcher(remaining).find() || qualified ? Level.CHECK : Level.NONE;
                } else {
                    level = uncertainCue || time == Timing.PAST || (cue.needsOnset() && time != Timing.SUDDEN)
                            ? Level.CHECK : Level.SHOW_HELP;
                }
                Result result = new Result(level, time, subject, cue.code(), level == Level.NONE ? null : quote);
                if (denied && !uncertainCue) denials[i][subject.ordinal()] = new Match(result, position);
                if (level == Level.SHOW_HELP) urgent[i][subject.ordinal()] = new Match(result, position);
                else if (level.ordinal() >= best.level().ordinal()) best = result;
            }
        }
        int latestUrgent = -1;
        for (int i = 0; i < urgent.length; i++) {
            for (Match match : urgent[i]) {
                if (match == null) continue;
                if (conflicts(match, denials[i])) {
                    if (best.level() == Level.NONE) {
                        Result result = match.result();
                        best = new Result(Level.CHECK, result.timing(), result.subject(), result.cue(), quote);
                    }
                } else if (match.clause() >= latestUrgent) {
                    latestUrgent = match.clause();
                    best = match.result();
                }
            }
        }
        return best;
    }

    private String[] clauses(String input) {
        String[] parts = SEPARATOR.split(input);
        String[] clauses = new String[parts.length];
        int count = 0;
        for (String part : parts) {
            String normalized = Text.normalize(part).replaceAll("\\bcan not\\b", "cannot");
            if (!normalized.isEmpty()) clauses[count++] = normalized;
        }
        return Arrays.copyOf(clauses, count);
    }

    private String withoutRecordedQuotes(String input) {
        char[] visible = input.toCharArray();
        var quotes = QUOTATION.matcher(input);
        while (quotes.find()) {
            var boundaries = SENTENCE_END.matcher(input);
            int before = 0;
            int left = 0;
            int right = input.length();
            int after = input.length();
            while (boundaries.find()) {
                if (boundaries.end() <= quotes.start()) {
                    before = left;
                    left = boundaries.end();
                } else if (boundaries.start() >= quotes.end()) {
                    right = boundaries.start();
                    if (boundaries.find()) after = boundaries.start();
                    break;
                }
            }
            String aroundQuote = Text.normalize(input.substring(left, quotes.start()) + " "
                    + input.substring(quotes.end(), right));
            String nearby = Text.normalize(input.substring(before, left)) + " " + aroundQuote
                    + " " + Text.normalize(input.substring(right, after));
            if (REHEARSAL.matcher(aroundQuote).find()
                    || RECORDING.matcher(aroundQuote).find() && PLAYBACK.matcher(nearby).find()) {
                for (int i = quotes.start(); i < quotes.end(); i++) visible[i] = ' ';
            }
        }
        return new String(visible);
    }

    private boolean hasUnknownTiming(String[] clauses, int position) {
        for (int i = position; i < clauses.length && i <= position + 3; i++) {
            if (UNKNOWN_TIME.matcher(clauses[i]).find()) return true;
        }
        return false;
    }

    private boolean mentionsSourceOfPreviousClause(String following, Timing time) {
        String source = LINKED_SOURCE.matcher(following).replaceFirst("");
        return (time == Timing.UNSTATED || !source.equals(following))
                && ATTRIBUTED_MESSAGE.matcher(source).lookingAt();
    }

    private boolean joinsCollapse(String previous, String clause) {
        if (!COLLAPSE.matcher(previous).find() || !NO_RESPONSE.matcher(clause).find()) return false;
        Subject before = subject(previous);
        Subject after = subject(clause);
        return before == Subject.UNSTATED || after == Subject.UNSTATED || before == after;
    }

    private boolean hasTrapContext(String clause, String previous, Timing time, Subject subject) {
        return (subject != Subject.UNSTATED || BODY.matcher(clause).find())
                && (OTHER_TRAP_HAZARD.matcher(clause).find() || MACHINE.matcher(clause).find()
                || time == Timing.PAST && MACHINE.matcher(previous).find());
    }

    private boolean hasActiveHazard(String clause, Timing time) {
        return time != Timing.PAST && (OTHER_TRAP_HAZARD.matcher(clause).find()
                || !STOPPED.matcher(clause).find()
                && (RUNNING.matcher(clause).find() || time == Timing.CURRENT || time == Timing.SUDDEN));
    }

    private boolean hasFollowingMachineMovement(String clause, String following) {
        return following != null && MACHINE.matcher(clause).find()
                && (MACHINE.matcher(following).find() || MACHINE_REFERENCE.matcher(following).lookingAt())
                && RUNNING.matcher(following).find() && !STOPPED.matcher(following).find();
    }

    private boolean conflicts(Match positive, Match[] denials) {
        Subject first = positive.result().subject();
        Timing onset = positive.result().timing();
        for (Match denial : denials) {
            if (denial == null || denial.result().timing() == Timing.PAST) continue;
            Subject second = denial.result().subject();
            if (first != Subject.UNSTATED && second != Subject.UNSTATED && first != second) continue;
            if (positive.clause() <= denial.clause() || onset == Timing.UNSTATED) return true;
        }
        return false;
    }

    private Timing timing(String clause) {
        boolean past = PAST.matcher(clause).find();
        if (!past && SUDDEN.matcher(clause).find()) return Timing.SUDDEN;
        if (CURRENT.matcher(clause).find()) return Timing.CURRENT;
        return past ? Timing.PAST : Timing.UNSTATED;
    }

    private Subject subject(String clause) {
        if (OTHER.matcher(clause).find()) return Subject.OTHER;
        return SELF.matcher(clause).find() ? Subject.SELF : Subject.UNSTATED;
    }

    private int lastStart(Pattern pattern, String clause) {
        var matches = pattern.matcher(clause);
        int last = -1;
        while (matches.find()) last = matches.start();
        return last;
    }

    private static Cue cue(String code, String latin, String han, String negLatin, String negHan, boolean needsOnset) {
        return new Cue(code, words(latin).patternWithHan(han), words(negLatin).patternWithHan(negHan), needsOnset);
    }

    private record Words(String latin) {
        Pattern patternWithHan(String han) {
            return Pattern.compile("(?<![a-z0-9])(?:" + latin + ")(?![a-z0-9])|(?:" + han + ")");
        }
    }

    private static Words words(String latin) { return new Words(latin); }
}
