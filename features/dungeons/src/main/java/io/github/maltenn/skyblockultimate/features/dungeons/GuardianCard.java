package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;

/** Only display data goes into the HUD value, never a timestamp or mutable board. */
record GuardianCard(String title, String total, Call call, Rows rows, Float meter) {
    record Call(String text, Tone tone) {}
    /** One guardian by its name: a letter would leave the player guessing. */
    record Cell(String name, String value, Tone tone) {}
    record Rows(List<Cell> cells, String detail, List<Cell> health, String hint) {}

    static final GuardianCard PREVIEW = new GuardianCard("Guardians", "2.5M · 53%",
            new Call("Hold Laser", Tone.WARNING),
            new Rows(cells("68%", "71%", "12%", "70%"), "59% apart · 0 revived",
                    cells("820k", "850k", "140k", "700k"), null), null);

    private static List<Cell> cells(String... values) {
        var cells = new ArrayList<Cell>();
        for (var kind : GuardianKind.values()) {
            cells.add(new Cell(kind.display, values[kind.ordinal()], kind == GuardianKind.LASER ? Tone.WARNING : Tone.NEUTRAL));
        }
        return List.copyOf(cells);
    }

    static GuardianCard fight(GuardianBoard board, String numbers) {
        boolean hp = numbers.equals("health");
        boolean both = numbers.equals("both");
        String total = board.rows.isEmpty() ? "–" : amount(board.total, numbers);
        String detail = Math.round(board.spread()) + "% apart · " + board.revives + " revived"
                + (board.falling == null || board.pace < 0.5 ? "" : " · " + board.falling.display + " −"
                + Math.round(board.pace) + "%/s");
        long sidebar = board.rows.values().stream().filter(GuardianBoard.Reading::sidebar).count();
        String hint = board.tags.size() == 4 ? null : sidebar + " read from the sidebar";
        var rows = new Rows(row(board, hp), detail,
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

    private static List<Cell> row(GuardianBoard board, boolean hp) {
        var row = new ArrayList<Cell>();
        for (var kind : GuardianKind.values()) {
            var reading = board.rows.get(kind);
            String value = reading == null ? "–" : hp ? shortHealth(reading.hp())
                    : Math.round(reading.percent()) + "%";
            Tone tone = board.late || board.ahead.contains(kind) ? Tone.WARNING
                    : board.ready ? Tone.SUCCESS : Tone.NEUTRAL;
            row.add(new Cell(kind.display, value, tone));
        }
        return List.copyOf(row);
    }

    static GuardianCard professor(GuardianBoard.Reading reading) {
        return new GuardianCard("Professor", amount(reading, "both"), null, null, (float) (reading.percent() / 100));
    }

    static GuardianCard summary(long seconds, long revives) {
        String text = SkyblockCalendar.countdown(seconds) + " · " + revives + (revives == 1 ? " revive" : " revives");
        return new GuardianCard("Done", text, null, null, null);
    }

    private static String amount(GuardianBoard.Reading reading, String numbers) {
        String percent = Math.round(reading.percent()) + "%";
        return switch (numbers) {
            case "percent" -> percent;
            case "health" -> shortHealth(reading.hp()) + " HP";
            default -> shortHealth(reading.hp()) + " · " + percent;
        };
    }

    static String shortHealth(long hp) {
        if (hp < 1000) return Long.toString(hp);
        int unit = hp >= 999_500_000 ? 1000000000 : hp >= 999_500 ? 1000000 : 1000;
        String suffix = unit == 1000 ? "k" : unit == 1000000 ? "M" : "B";
        long tenths = Math.round(10.0 * hp / unit);
        if (tenths < 100 && tenths % 10 != 0) return tenths / 10 + "." + tenths % 10 + suffix;
        return Math.round((double) hp / unit) + suffix;
    }

    /** Two guardians on a line, as one block that never folds apart. */
    private static Element pairs(List<Cell> cells) {
        var lines = new ArrayList<Element>();
        for (int i = 0; i < cells.size(); i += 2) {
            var a = cells.get(i);
            var b = cells.get(i + 1);
            lines.add(Ui.flat(Span.of(a.name + " ", ThemeTokens.HUD_LABEL), Span.of(a.value, a.tone.text()),
                    Span.of(" · " + b.name + " ", ThemeTokens.HUD_LABEL), Span.of(b.value, b.tone.text())));
        }
        return new Element.Flow(false, lines, Ui.ROW_GAP, Align.STRETCH);
    }

    Element render(boolean expanded) {
        var body = new ArrayList<Element>();
        if (rows != null) {
            body.add(pairs(rows.cells));
            if (expanded) {
                body.add(Ui.line(rows.detail));
                if (rows.hint != null) body.add(Ui.hint(rows.hint));
                else if (rows.health != null) body.add(pairs(rows.health));
            }
        }
        if (meter != null) body.add(Ui.meter(meter));
        // The runtime measures natural width. Keep the total and chip in the same horizontal flow.
        Element trailing = call == null ? Ui.value(total) : Ui.header(total, Ui.chip(call.text, call.tone));
        return Ui.card(Ui.header(title, trailing), body);
    }
}
