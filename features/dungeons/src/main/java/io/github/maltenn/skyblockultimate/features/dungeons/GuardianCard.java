package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;

/** Only display data goes into the HUD value, never a timestamp or mutable board. */
record GuardianCard(String title, String total, Call call, Rows rows, Float meter) {
    record Call(String text, Tone tone) {}
    record Rows(String units, String readings, Tone tone, String detail, String health, String hint) {}

    static final GuardianCard PREVIEW = new GuardianCard("Guardians", "2.5M · 53%",
            new Call("Hold Laser", Tone.WARNING),
            new Rows("HP %", "H 68 · R 71 · L 12 · C 70", Tone.WARNING, "59% apart · 0 revived",
                    "H 820k · R 850k · L 140k · C 700k", null), null);

    static GuardianCard fight(GuardianBoard board, String numbers) {
        boolean hp = numbers.equals("health");
        boolean both = numbers.equals("both");
        String total = board.rows.isEmpty() ? "—" : amount(board.total, numbers);
        Tone tone = board.late || !board.ahead.isEmpty() ? Tone.WARNING : board.ready ? Tone.SUCCESS : Tone.NEUTRAL;
        String detail = Math.round(board.spread()) + "% apart · " + board.revives + " revived";
        long sidebar = board.rows.values().stream().filter(GuardianBoard.Reading::sidebar).count();
        String hint = board.tags.size() == 4 ? null : sidebar + " read from the sidebar";
        var rows = new Rows(hp ? "HP" : "HP %", row(board, hp), tone, detail,
                both && hint == null ? row(board, true) : null, hint);
        return new GuardianCard("Guardians", total, call(board), rows, null);
    }

    private static Call call(GuardianBoard board) {
        if (board.revived != null) return new Call(board.revived.display + " revived", Tone.DANGER);
        if (board.tenths != null)
            return new Call("Revive in " + board.tenths / 10 + "." + board.tenths % 10 + "s", Tone.DANGER);
        if (board.late) return new Call("Too late", Tone.DANGER);
        if (!board.ahead.isEmpty()) return new Call("Hold " + board.low.display, Tone.WARNING);
        return board.ready ? new Call("Kill now", Tone.SUCCESS) : null;
    }

    private static String row(GuardianBoard board, boolean hp) {
        var row = new StringJoiner(" · ");
        for (var kind : GuardianKind.values()) {
            var reading = board.rows.get(kind);
            String value = reading == null ? "—" : hp ? shortHealth(reading.hp())
                    : Long.toString(Math.round(reading.percent()));
            row.add(kind.display.charAt(0) + " " + value);
        }
        return row.toString();
    }

    static GuardianCard professor(GuardianBoard.Reading reading) {
        return new GuardianCard("Professor", amount(reading, "both"), null, null, (float) (reading.percent() / 100));
    }

    static GuardianCard summary(long seconds, long revives) {
        String text = String.format(Locale.ROOT, "%d:%02d · %d revive%s", seconds / 60, seconds % 60,
                revives, revives == 1 ? "" : "s");
        return new GuardianCard("Done", text, null, null, null);
    }

    private static String amount(GuardianBoard.Reading reading, String numbers) {
        String percent = Math.round(reading.percent()) + "%";
        return switch (numbers) {
            case "percent" -> percent;
            case "health" -> shortHealth(reading.hp());
            default -> shortHealth(reading.hp()) + " · " + percent;
        };
    }

    static String shortHealth(long hp) {
        if (hp < 1000) return Long.toString(hp);
        int unit = hp >= 1000000000 ? 1000000000 : hp >= 1000000 ? 1000000 : 1000;
        String suffix = unit == 1000 ? "k" : unit == 1000000 ? "M" : "B";
        long tenths = Math.round(10.0 * hp / unit);
        if (tenths < 100 && tenths % 10 != 0) return tenths / 10 + "." + tenths % 10 + suffix;
        return Math.round((double) hp / unit) + suffix;
    }

    Element render(boolean expanded) {
        var body = new ArrayList<Element>();
        if (rows != null) {
            body.add(Ui.row(rows.units, rows.readings, rows.tone));
            if (expanded) {
                body.add(Ui.line(rows.detail));
                if (rows.hint != null) body.add(Ui.hint(rows.hint));
                else if (rows.health != null) body.add(Ui.row("HP", rows.health));
            }
        }
        if (meter != null) body.add(Ui.meter(meter));
        // The runtime measures natural width. Keep the total and chip in the same horizontal flow.
        Element trailing = call == null ? Ui.value(total, Tone.ACCENT) : Ui.header(total, Ui.chip(call.text, call.tone));
        return Ui.card(Ui.header(title, trailing), body);
    }
}
