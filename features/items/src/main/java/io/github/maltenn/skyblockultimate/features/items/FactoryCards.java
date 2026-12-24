package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.*;
import java.time.Duration;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.items.FactoryRank.*;
import static io.github.maltenn.skyblockultimate.features.items.Format.shortNumber;

final class FactoryCards {
    private FactoryCards() {}

    private static final ThreadLocal<java.text.DecimalFormat> NUMBERS = ThreadLocal.withInitial(() ->
            new java.text.DecimalFormat("#,##0.###", java.text.DecimalFormatSymbols.getInstance(Locale.ROOT)));

    private static String duration(long seconds) {
        return SkyblockCalendar.countdown(Duration.ofSeconds(seconds));
    }

    private static String amount(Ranking r) {
        return r.balance() == null ? "" : "~" + shortNumber(r.balance());
    }

    private static String waitFor(Ranking r, Row row) {
        if (row.overCap()) return "over cap";
        Long wait = r.in(row);
        if (wait == null) return "";
        return wait == 0 ? "×" + r.balance() / row.cost() : "in " + duration(wait);
    }

    private static String prestige(Ranking r) {
        return r.ready() ? "ready" : "in " + duration(r.prestigeIn());
    }

    private static void timers(Ranking r, List<Element> lines, boolean panel) {
        if (r.ready() || panel && r.prestigeIn() != null)
            lines.add(Ui.row("Prestige", prestige(r), Tone.INFO));
        if (r.soon()) lines.add(Ui.row("Full", "in " + duration(r.fullIn()), Tone.WARNING));
    }

    private static void barn(Optional<RabbitBarn> barn, List<Element> lines) {
        barn.filter(RabbitBarn::tight).ifPresent(b -> lines.add(Ui.row("Barn",
                b.left() == 0 ? "full" : b.left() + " free", b.left() == 0 ? Tone.DANGER : Tone.WARNING)));
    }

    static Element panel(Ranking r, long limit, Optional<RabbitBarn> barn) {
        var lines = new ArrayList<Element>();
        barn(barn, lines);
        if (r.best() == null) return lines.isEmpty() ? Element.EMPTY : Ui.card(Ui.header("Upgrades"), lines);
        int count = (int) Math.min(limit, r.plan().rows().size());
        for (int index = 0; index < count; index++) {
            var row = r.plan().rows().get(index);
            // Keep an affordable alternative visible even when it would fall below the cutoff.
            if (count > 1 && index == count - 1 && r.buyNow() != null
                    && r.plan().rows().indexOf(r.buyNow()) >= count) row = r.buyNow();
            var tone = row == r.best() ? Tone.SUCCESS : row == r.buyNow() ? Tone.INFO : Tone.NEUTRAL;
            String chip = waitFor(r, row);
            String label = row.target().replace("Coach Jackrabbit ", "Coach ");
            String value = "+" + shortNumber(row.gain()) + "/s · " + duration(row.payback());
            if (chip.isEmpty()) lines.add(Ui.row(label, value, tone));
            else if (label.length() + value.length() + chip.length() <= 29)
                lines.add(Ui.row(label, value + " · " + chip, tone));
            else {
                lines.add(Ui.row(label, value, tone));
                lines.add(Ui.chip(chip, row.overCap() ? Tone.WARNING : tone));
            }
        }
        timers(r, lines, true);
        var hints = new ArrayList<String>();
        if (!r.plan().tower()) hints.add("Time Tower off");
        if (!r.plan().reading().checked()) hints.add("rates unchecked");
        if (r.plan().unread() > 0) hints.add(r.plan().unread() + " unread");
        if (!hints.isEmpty()) lines.add(Ui.hint(String.join(" · ", hints)));
        return Ui.card(Ui.header("Upgrades", Ui.value(amount(r))), lines);
    }

    static Element hud(Ranking r) {
        if (!r.ready() && r.buyNow() == null && (!r.soon() || r.best() == null)) return Element.EMPTY;
        var lines = new ArrayList<Element>();
        if (r.buyNow() != null) lines.add(Ui.row("Buy " + r.buyNow().target(),
                "pays back in " + duration(r.buyNow().payback()), Tone.SUCCESS));
        if (r.savingFor() != null) {
            var row = r.savingFor();
            String label = row.target().replace("Coach Jackrabbit ", "Coach ");
            lines.add(Ui.row(row.overCap() ? label : "Save for " + label, waitFor(r, row),
                    row.overCap() ? Tone.WARNING : Tone.INFO));
        }
        timers(r, lines, false);
        return Ui.card(Ui.header("Chocolate Factory", Ui.value(amount(r))), lines);
    }

    static Element preview() {
        return Ui.card(Ui.header("Chocolate Factory", Ui.value("~55.5B")), List.of(
                Ui.row("Buy Rabbit Dog 221", "pays back in 2d 3h", Tone.SUCCESS),
                Ui.row("Save for Coach XXI", "in 1h 12m", Tone.INFO)));
    }

    static Map<Integer, Optional<SlotDecoration>> marks(Ranking r) {
        var marks = new HashMap<Integer, Optional<SlotDecoration>>();
        if (r.buyNow() != null) marks.put(r.buyNow().upgrade().slot(), Optional.of(
                new SlotDecoration(Optional.of("#1"), SlotText.GREEN, OptionalInt.of(0x60000000 | SlotText.GREEN))));
        if (r.savingFor() != null) {
            String text = duration(r.best().payback());
            int space = text.indexOf(' ');
            if (space > 0) text = text.substring(0, space);
            marks.put(r.best().upgrade().slot(), Optional.of(
                    SlotDecoration.text(text.length() > 4 ? "999+" : text, SlotText.GOLD)));
        }
        return marks;
    }

    private static String number(double value) {
        return NUMBERS.get().format(value);
    }

    static List<TooltipLine> tooltip(Ranking r, int slot, boolean shift) {
        var lines = new ArrayList<TooltipLine>();
        var data = r.plan().reading();
        if (data.prestige() != null && data.prestige().slot() == slot && r.prestigeIn() != null)
            lines.add(new TooltipLine("Prestige " + prestige(r), TooltipLine.AQUA));
        for (var row : r.plan().rows()) {
            if (row.upgrade().slot() != slot) continue;
            lines.add(new TooltipLine("+" + number(row.gain()) + " per second · pays back "
                    + duration(row.payback()), TooltipLine.AQUA));
            lines.add(new TooltipLine(row == r.best() ? "Best upgrade" : row == r.buyNow()
                    ? "Best you can afford" : Math.round(100 * r.best().seconds() / row.seconds()) + "% of best",
                    TooltipLine.GREEN));
            Long wait = r.in(row);
            if (row.overCap()) lines.add(new TooltipLine("Over the " + shortNumber(data.cap()) + " cap", TooltipLine.GOLD));
            else if (wait != null && wait > 0) lines.add(new TooltipLine("Affordable in " + duration(wait), TooltipLine.GRAY));
        }
        for (var u : data.upgrades()) {
            if (u.slot() != slot) continue;
            if (u.kind() == FactoryRead.Kind.TOWER && u.maxed() && u.current() > 0 && data.base() > 0)
                lines.add(new TooltipLine("One charge: +" + number(data.base() * u.current() * u.hours() * 3600)
                        + " chocolate", TooltipLine.AQUA));
            if (!u.maxed() && u.kind() != FactoryRead.Kind.OTHER && u.gain(data, 8) == 0)
                lines.add(new TooltipLine("Gain unread", TooltipLine.GRAY));
        }
        if (shift && !lines.isEmpty()) {
            lines.add(new TooltipLine("M " + number(data.multiplier()) + "x · base " + number(data.base())
                    + "/s" + (data.cookie() ? " · with Cookie Buff" : ""), TooltipLine.GRAY));
            for (var u : data.upgrades()) {
                if (u.kind() == FactoryRead.Kind.OTHER && !u.maxed())
                    lines.add(new TooltipLine("Other · " + u.target() + " · " + shortNumber(u.cost()), TooltipLine.GRAY));
            }
        }
        return List.copyOf(lines);
    }
}
