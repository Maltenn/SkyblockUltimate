package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.Plural;
import static io.github.maltenn.skyblockultimate.features.items.SackContents.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.Completion;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

record SackCard(String coins, String stored, List<Element> rows, String hint) {
    static final ValueKey<SackCard> KEY = ValueKey.of("items.sacks_card", SackCard.class);
    private static final String OPEN = "Open it once to remember it";

    static HudWidget widget() {
        return HudWidget.builder("items.sack_contents").name("Sack contents")
                .hiddenByDefault().show(Show.WHEN_ACTIVE).activity(VALUE, FULL)
                .placement(Placement.below(Id.of("items.loadouts"), 4)).content(SackCard::render)
                .preview(VALUE, 1200000.0).preview(ITEMS, 48200L).preview(KINDS, 61L).preview(UNPRICED, 1L)
                .preview(FULL, 1L).preview(NEAR_FULL, 2L).preview(KNOWN, 5L).preview(OLDEST, 3.0)
                .preview(UNACCOUNTED, 0L).preview(TOP, "Coal").preview(FILTERED, 1200000.0)
                .preview(KEY, new SackCard("1.2M+", "48.2k items · 61 kinds",
                        List.of(Ui.itemRow("COAL", "Coal ×20,160", "100% full · 121k")), "1 full · read 3h ago"))
                .build();
    }

    static Element render(ValueReader values) {
        var card = values.get(KEY).orElse(null);
        if (card == null) return Ui.card("Sack contents", Ui.hint("Open /sacks to read your sacks"));
        List<Element> body = new ArrayList<>();
        body.add(Ui.row("Stored", card.stored));
        body.addAll(card.rows);
        body.add(Ui.hint(card.hint));
        return Ui.card(Ui.header("Sack contents", Ui.value(card.coins + (card.coins.startsWith("no") ? "" : " coins"))), body);
    }

    /** The source belongs to a number: "2.4k NPC", but "no price" alone. */
    private static String coins(SackBook.Totals totals, String source) {
        return coins(totals) + (totals.value() == 0 && totals.unpriced() > 0 ? "" : source);
    }

    static String coins(SackBook.Totals totals) {
        if (totals.value() == 0 && totals.unpriced() > 0) return "no price";
        return Format.coins(totals.value()) + (totals.unpriced() > 0 ? "+" : "");
    }

    /** The value for a panel: nothing where nothing has a price. */
    private static String worth(SackBook.Totals totals, String source) {
        return totals.value() == 0 && totals.unpriced() > 0 ? "" : coins(totals) + source;
    }

    private static String joined(String left, String right) {
        return left + (left.isEmpty() || right.isEmpty() ? "" : " · ") + right;
    }

    static String age(long millis) {
        return SkyblockCalendar.rough(millis / 1000);
    }

    static String number(long amount) {
        return String.format(Locale.US, "%,d", amount);
    }

    private static String amount(SackBook book, SackBook.Entry e) {
        return (book.inDoubt(e) ? "~" : "") + number(e.amount()) + more(book, e);
    }

    /** An amount beside its item's name: "×8,400", "~×8,400" when it is in doubt. */
    static String times(SackBook book, SackBook.Entry e) {
        return (book.inDoubt(e) ? "~×" : "×") + number(e.amount()) + more(book, e);
    }

    /** The "+" after an amount that is only known to be at least this much. */
    static String more(SackBook book, SackBook.Entry e) {
        return !book.inDoubt(e) && e.certainty() == SackBook.Certainty.LOWER_BOUND ? "+" : "";
    }

    private static String percent(double fill) {
        return Math.round(fill * 100) + "%";
    }

    private static String fill(SackBook.Entry e) {
        return e.fill() < 0 ? "" : (e.approx() ? "~" : "") + percent(e.fill()) + " full · ";
    }

    static TooltipLine tooltip(SackBook book, SackBook.Entry e) {
        return new TooltipLine("In sacks: " + amount(book, e) + (e.capacity().isPresent() ? " (" + (e.approx() ? "~" : "") + percent(e.fill()) + " full)" : ""),
                TooltipLine.GRAY);
    }

    static Completion completion(SackBook book, SackBook.Entry e, String sack) {
        boolean empty = e.amount() == 0;
        String tip = amount(book, e) + " · " + fill(e) + sack;
        return new Completion(e.name(), Optional.of(tip), empty ? -1 : 2, empty);
    }

    static List<Element> rows(SackBook book, List<SackBook.Entry> items, Map<String, Double> prices, long limit) {
        return items.stream().limit(limit).map(e -> {
            String price = prices.containsKey(e.key()) ? Format.coins(prices.get(e.key())) : "";
            return Ui.itemRow(e.id().orElse("minecraft:chest"), e.name() + " " + times(book, e),
                    joined(e.fill() < 0 ? "" : (e.approx() ? "~" : "") + percent(e.fill()) + " full", price));
        }).toList();
    }

    static SackCard hud(SackBook.Totals total, List<Element> rows, long oldest, long known, String source) {
        String read = known == 0 ? "Not read yet" : "Read " + age(oldest) + " ago";
        return new SackCard(coins(total, source), Format.shortNumber(total.count()) + " " + Plural.of(total.count(), "item") + " · " + total.kinds() + " " + Plural.of(total.kinds(), "kind"),
                rows, total.full() == 0 ? read : total.full() + " full · " + read.toLowerCase(Locale.ROOT));
    }

    static Element hover(String name, SackBook.Group group, List<Element> rows, int more,
                         boolean doubt, long near, long stale, String source) {
        if (group == null || !group.sack().read()) return Ui.card(name, Ui.hint(OPEN));
        var total = group.totals();
        List<Element> body = new ArrayList<>();
        Tone tone = total.full() > 0 ? Tone.DANGER : total.fill() * 100 >= near ? Tone.WARNING : Tone.ACCENT;
        if (total.fill() >= 0) body.add(Ui.meter((float) Math.min(1, total.fill()), tone));
        body.addAll(rows);
        if (more > 0) body.add(Ui.hint("+" + more + " more"));
        String hint = "Read " + age(group.ageMillis()) + " ago" + (doubt ? " · ~ is a guess" : "");
        body.add(group.ageMillis() >= stale * 3600000 ? Ui.chip(hint, Tone.WARNING) : Ui.hint(hint));
        return Ui.card(Ui.header(group.sack().name(), Ui.value(worth(total, source))), body);
    }

    static Element panel(SackBook.Totals total, List<SackBook.Group> groups, List<String> unread, long missing, String source) {
        List<Element> body = new ArrayList<>();
        for (var group : groups) {
            var t = group.totals();
            body.add(Ui.row(group.sack().name(), joined(t.fill() < 0 ? "" : percent(t.fill()) + " full", worth(t, "")),
                    t.full() > 0 ? Tone.DANGER : Tone.NEUTRAL));
        }
        for (String name : unread) body.add(Ui.hint(name + " · open it once"));
        if (missing > 0) body.add(Ui.hint(missing + (missing == 1 ? " change" : " changes") + " missed · open your sacks again"));
        if (body.isEmpty()) body.add(Ui.hint("Open a sack to remember it"));
        return Ui.card(Ui.header("Sacks", Ui.value(worth(total, source))), body);
    }
}
