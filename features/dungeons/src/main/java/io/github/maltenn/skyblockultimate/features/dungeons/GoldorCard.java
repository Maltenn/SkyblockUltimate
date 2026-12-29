package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.features.dungeons.GoldorBoard.*;
import java.util.*;
import java.util.stream.Collectors;

record GoldorCard(Section section, boolean compact, String nearest, List<Integer> open, List<Player> players, String self,
        List<MelodyCalls.Call> melody) {
    static GoldorCard preview() {
        return new GoldorCard(new Section(2, 5, 8, 3, 1, true, false), false, "Terminal 3 · 14 m", List.of(3, 5),
                List.of(new Player("Alex", 2, 0, 1, 0), new Player("Sam", 1, 0, 0, 0),
                        new Player("Jo", 0, 1, 0, 0)), "Alex",
                List.of(new MelodyCalls.Call("Sam", "2/3")));
    }

    GoldorCard small() {
        return new GoldorCard(section, true, null, open, players, self, melody);
    }

    Element render(boolean expanded) {
        var rows = new ArrayList<Element>();
        if (section != null) progress(rows);
        if (expanded || section == null) {
            for (var p : players) {
                boolean you = p.name().equalsIgnoreCase(self);
                rows.add(Ui.row(p.name() + (you ? " (you)" : ""), did(p)));
            }
        }
        if (section == null) return Ui.card(Ui.value("Terminals done", Tone.SUCCESS), rows);
        String number = section.number() == 0 ? "not known" : section.number() + "/4";
        return Ui.card(Ui.header("Section " + number, Ui.value(section.done() + "/" + section.total() + " done")), rows);
    }

    /** What a player did, in words and without the zeros. */
    private static String did(Player p) {
        var parts = new ArrayList<String>();
        count(parts, p.terminals(), "terminal", "");
        count(parts, p.levers(), "lever", "");
        count(parts, p.devices() - p.early(), "device", "");
        count(parts, p.early(), "device", " early");
        return parts.isEmpty() ? "0 tasks" : String.join(" · ", parts);
    }

    private static void count(List<String> parts, int n, String noun, String suffix) {
        if (n > 0) parts.add(n + " " + noun + (n == 1 ? "" : "s") + suffix);
    }

    private void progress(List<Element> rows) {
        var s = section;
        rows.add(Ui.meter((float) s.done() / s.total(), s.left() == 0 ? Tone.SUCCESS : Tone.ACCENT));
        String terminals = s.terminals() + "/" + (s.total() - 3);
        String levers = s.levers() + "/2";
        if (compact) {
            rows.add(Ui.value("Term " + terminals + " · Lever " + levers + " · Dev " + check(s.device())
                    + (s.number() == 4 ? "" : " · Gate " + check(s.gate()))));
        } else {
            // Numbers of the open ones whose tags we see. Others may be too far away.
            String which = open.isEmpty() || s.terminals() == s.total() - 3 ? ""
                    : " · open " + open.stream().map(String::valueOf).collect(Collectors.joining(", "));
            rows.add(Ui.row("Terminals", terminals + which, tone(s.terminals() == s.total() - 3)));
            rows.add(Ui.row("Levers", levers, tone(s.levers() == 2)));
            rows.add(Ui.row("Device", s.device() ? "Done" : "Open", tone(s.device())));
            if (s.number() != 4) rows.add(Ui.row("Gate", s.gate() ? "Destroyed" :
                    s.left() == 0 ? "Opening" : "Closed", tone(s.gate())));
        }
        if (s.unknown() > 0) rows.add(Ui.hint("+" + s.unknown() + " not read"));
        for (var call : melody) rows.add(Ui.row(call.player(), call.progress().isEmpty() ? "Melody" : "Melody " + call.progress()));
        if (nearest != null) rows.add(Ui.row("Nearest", nearest, Tone.NEUTRAL));
    }

    private static String work(Player p) {
        var parts = new StringJoiner(" · ").setEmptyValue("Nothing yet");
        add(parts, p.terminals(), "terminal", "");
        add(parts, p.levers(), "lever", "");
        add(parts, p.devices() - p.early(), "device", "");
        add(parts, p.early(), "device", " early");
        return parts.toString();
    }

    private static void add(StringJoiner parts, long n, String what, String suffix) {
        if (n > 0) parts.add(n + " " + what + (n == 1 ? "" : "s") + suffix);
    }

    private static String check(boolean done) { return done ? "✔" : "✘"; }
    private static Tone tone(boolean done) { return done ? Tone.SUCCESS : Tone.NEUTRAL; }
}
