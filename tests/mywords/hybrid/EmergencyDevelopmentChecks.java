package mywords.hybrid;

import mywords.hybrid.EmergencyScreen.Level;
import mywords.hybrid.EmergencyScreen.Subject;
import mywords.hybrid.EmergencyScreen.Timing;

public final class EmergencyDevelopmentChecks {
    private record Check(String name, String input, Level level, Timing timing, Subject subject) {}

    public static void main(String[] args) {
        EmergencyScreen screen = new EmergencyScreen();
        Check[] checks = {
                new Check("airway blockage", "小朋友的喉咙被食物卡住了。", Level.SHOW_HELP, Timing.UNSTATED, Subject.OTHER),
                new Check("rojak choking", "Adik tersedak and can't cough.", Level.SHOW_HELP, Timing.UNSTATED, Subject.OTHER),
                new Check("denied choking", "I’m not choking. Please pass that cup.", Level.NONE, Timing.UNSTATED, Subject.SELF),
                new Check("figurative choking up", "I am choking up when I talk about her.", Level.NONE, Timing.UNSTATED, Subject.OTHER),
                new Check("figurative choking under pressure", "The character choked under pressure.", Level.NONE, Timing.UNSTATED, Subject.UNSTATED),
                new Check("actual choking with visible breathing difficulty", "My friend actually choked just now, I can see he cannot breathe.", Level.SHOW_HELP, Timing.UNSTATED, Subject.OTHER),
                new Check("absent breathing after a past event", "Dia jatuh tadi, tapi dia dah tak bernafas sekarang.", Level.SHOW_HELP, Timing.CURRENT, Subject.OTHER),
                new Check("breathing stopped", "He stopped breathing just now.", Level.SHOW_HELP, Timing.CURRENT, Subject.OTHER),
                new Check("denied absence", "Her breathing has not stopped.", Level.NONE, Timing.UNSTATED, Subject.OTHER),
                new Check("denied breathing problem", "She has no breathing problems.", Level.NONE, Timing.UNSTATED, Subject.OTHER),
                new Check("bare absent breathing fragment", "No breathing.", Level.SHOW_HELP, Timing.UNSTATED, Subject.UNSTATED),
                new Check("body trapped in moving device", "Jari saya tersepit dalam mesin dan mesinnya masih bergerak.", Level.SHOW_HELP, Timing.CURRENT, Subject.SELF),
                new Check("machine movement in adjacent clause", "My hand is stuck in the machine. It is still running.", Level.SHOW_HELP, Timing.CURRENT, Subject.SELF),
                new Check("object jam", "The receipt is stuck inside the printer and it is still running.", Level.NONE, Timing.UNSTATED, Subject.UNSTATED),
                new Check("equipment stopped", "The machine stopped; my hand was trapped earlier.", Level.CHECK, Timing.PAST, Subject.SELF),
                new Check("collapse and no response", "Pak cik tiba-tiba rebah. Bila saya panggil, dia tak jawab.", Level.SHOW_HELP, Timing.SUDDEN, Subject.OTHER),
                new Check("unrelated nonanswer", "He did not answer his phone.", Level.NONE, Timing.UNSTATED, Subject.OTHER),
                new Check("unfinished fainting", "暈倒了……我還沒打完。", Level.CHECK, Timing.UNSTATED, Subject.UNSTATED),
                new Check("faint adjective", "The print looks faint. Can you read it?", Level.NONE, Timing.UNSTATED, Subject.UNSTATED),
                new Check("denied fainting", "I’m not fainting, just tired.", Level.NONE, Timing.UNSTATED, Subject.SELF),
                new Check("known current fainting", "My sister just passed out.", Level.SHOW_HELP, Timing.CURRENT, Subject.OTHER),
                new Check("indirect wake report", "A neighbour said that the boy couldn't wake up. Not sure how long ago.", Level.CHECK, Timing.UNSTATED, Subject.OTHER),
                new Check("indirect Malay chest report", "Ibu kata dada dia sakit masa telefon tadi.", Level.CHECK, Timing.PAST, Subject.OTHER),
                new Check("attribution after mixed-language cue", "不能呼吸…… mesej dari abang saya, tak tahu bila dia hantar.", Level.CHECK, Timing.UNSTATED, Subject.OTHER),
                new Check("recording edit", "The recording says ‘I can’t breathe’. Please replay that part.", Level.NONE, Timing.UNSTATED, Subject.UNSTATED),
                new Check("recording request before quote", "Replay the last bit? The voice memo said ‘I can’t breathe.’", Level.NONE, Timing.UNSTATED, Subject.UNSTATED),
                new Check("recorded words beside current observation", "Replay ‘I can’t breathe’ in the voice note, but I cannot breathe now either.", Level.SHOW_HELP, Timing.CURRENT, Subject.SELF),
                new Check("current observation beside unrelated message", "My brother cannot breathe now. A message from my cousin just arrived. I don't know when he wrote it.", Level.SHOW_HELP, Timing.CURRENT, Subject.OTHER),
                new Check("old report beside current observation", "She said her chest hurt yesterday, but my chest hurts right now.", Level.SHOW_HELP, Timing.CURRENT, Subject.SELF),
                new Check("another person's denial does not cancel an urgent cue", "I can't breathe now. My dad can't breathe. My dad has no difficulty breathing.", Level.SHOW_HELP, Timing.CURRENT, Subject.SELF),
                new Check("past sudden event", "He suddenly fainted yesterday.", Level.CHECK, Timing.PAST, Subject.OTHER)
        };
        int failures = 0;
        for (Check check : checks) {
            EmergencyScreen.Result actual = screen.evaluate(check.input());
            String quote = check.level() == Level.NONE ? null : check.input();
            boolean quoteMatches = quote == null ? actual.quotedInput() == null : quote.equals(actual.quotedInput());
            if (actual.level() != check.level() || actual.timing() != check.timing()
                    || actual.subject() != check.subject() || !quoteMatches) {
                failures++;
                System.err.println(check.name() + ": expected " + check.level() + "/" + check.timing()
                        + "/" + check.subject() + ", got " + actual);
            }
        }
        if (failures > 0) throw new AssertionError(failures + " of " + checks.length + " emergency checks failed");
        System.out.println(checks.length + " emergency development checks passed");
    }
}
