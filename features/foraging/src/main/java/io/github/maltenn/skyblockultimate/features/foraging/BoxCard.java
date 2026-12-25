package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.HuntingBox.*;
import static io.github.maltenn.skyblockultimate.features.foraging.WoodCard.number;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.util.ArrayList;
import java.util.Optional;
import java.util.OptionalInt;

record BoxCard(String value, String surplus, long staleHours, boolean partial) {
    static final ValueKey<BoxCard> KEY = ValueKey.of("foraging.box_card", BoxCard.class);

    static HudWidget widget() {
        return HudWidget.builder("foraging.hunting_box").hiddenByDefault().name("Hunting Box").show(Show.WHEN_ACTIVE)
                .activity(VALUE, SENT_PENDING).happening(r -> r.get(KEY).isPresent())
                .placement(Placement.below(Id.of("foraging.shards"), 4)).content(BoxCard::render)
                .preview(KEY, new BoxCard("1.2M coins", "210k coins", 24, false))
                .preview(VALUE, 1200000L).preview(SENT_PENDING, 2L).preview(READY, 3L)
                .preview(READ_AGE_MINUTES, 14L).preview(PAGES_UNREAD, 1L).build();
    }

    static BoxCard summary(BoxBook.Totals t, BoxBook.Coverage coverage, long stale, boolean pricing) {
        boolean missing = t.rows().stream().anyMatch(r -> r.surplus() > 0 && r.price().isEmpty());
        return new BoxCard(pricing ? number(t.value()) + (t.unpriced() > 0 ? "+ coins" : " coins") : number(t.shards()) + " shards",
                pricing ? number(t.surplusValue()) + (missing ? "+ coins" : " coins") : number(t.surplus()) + " shards",
                stale, !coverage.complete());
    }

    private Element header() {
        return Ui.header("Hunting Box", Ui.value(value, Tone.SUCCESS));
    }

    static Element render(ValueReader reader) {
        var card = reader.get(KEY).orElse(null);
        if (card == null) return Element.EMPTY;
        long minutes = reader.get(READ_AGE_MINUTES).orElse(0L);
        long unread = reader.get(PAGES_UNREAD).orElse(0L);
        var lines = new ArrayList<Element>();
        lines.add(Ui.row("Spare", card.surplus));
        lines.add(Ui.row("Ready to level", number(reader.get(READY).orElse(0L)) + " shards"));
        lines.add(Ui.row("Oldest read", (minutes < 60 ? minutes + "m" : minutes / 60 + "h") + " ago"));
        if (card.partial) lines.add(Ui.hint(unread > 0 ? unread + (unread == 1 ? " page" : " pages") + " not read yet" : "Not every page read"));
        if (minutes >= card.staleHours * 60) lines.add(Ui.chip("Old count · open the box again", Tone.WARNING));
        return Ui.card(card.header(), lines);
    }

    Element panel(BoxBook.Totals t, BoxBook.Coverage c, String sort, long limit, boolean pricing, boolean include) {
        var lines = new ArrayList<Element>();
        lines.add(Ui.row("Stored", number(t.shards()) + " shards · " + t.kinds() + " kinds"));
        lines.add(Ui.row("Spare", pricing ? number(t.surplus()) + " · " + surplus : surplus, Tone.SUCCESS));
        lines.add(Ui.row("Ready to level", number(t.ready()), Tone.ACCENT));
        boolean sell = sort.equals("surplus");
        for (var row : t.sorted(sort).stream().limit(limit).toList()) {
            String count = "×" + number(sell ? row.surplus() : row.amount());
            if (pricing) count += " · " + coins(row, sell ? row.sell() : row.value());
            lines.add(Ui.row(row.shard().name(), count));
        }
        lines.add(Ui.hint(c.read() + " of " + c.pages() + " pages read" + (c.searching() ? " · clear the search to see all" : "")));
        if (c.skipped() > 0) lines.add(Ui.hint(c.skipped() + " not readable, left out"));
        if (t.pending() > 0) lines.add(Ui.hint("+" + number(t.pending()) + " sent to the box since" + (include ? "" : ", not counted")));
        if (pricing && t.unpriced() > 0) lines.add(Ui.hint(number(t.unpriced()) + " without a price"));
        return Ui.card(header(), lines);
    }

    private static String coins(BoxBook.Row row, double amount) {
        return row.price().isPresent() ? number(Math.round(amount)) : "no price";
    }

    /** @param island where the player is, or null for no word on who drops the shard */
    static Element hover(BoxBook.Row row, boolean pricing, boolean include, String island) {
        var s = row.shard();
        var lines = new ArrayList<Element>();
        String pending = row.pending() == 0 ? "" : " +" + row.pending() + (include ? " on the way" : " on the way, not counted");
        lines.add(Ui.row(s.rarity().map(Enum::name).orElse("Unknown rarity"), "level " + s.level() + "/10"));
        if (s.locked()) lines.add(Ui.chip("Locked", Tone.WARNING));
        lines.add(Ui.row("Owned", s.owned() + pending));
        lines.add(Ui.row("To next level", s.maxed() ? "Maxed" : amount(s.need()), row.ready() ? Tone.ACCENT : Tone.NEUTRAL));
        lines.add(Ui.row("To max", amount(s.toMax())));
        lines.add(Ui.row("Spare", row.surplus() == 0 ? "Keep all" : Long.toString(row.surplus())));
        if (pricing) {
            lines.add(Ui.row("Price each", coins(row, row.price().orElse(0))));
            lines.add(Ui.row("Worth of all", coins(row, row.value())));
            if (row.surplus() > 0) lines.add(Ui.row("Worth of spare", coins(row, row.sell()), Tone.SUCCESS));
        }
        if (island != null && !s.maxed()) lines.addAll(ShardCatalog.rows(s.id(), island, 3));
        return Ui.card(Ui.header(s.name()), lines);
    }

    private static String amount(OptionalInt amount) {
        return amount.isPresent() ? amount.getAsInt() + (amount.getAsInt() == 1 ? " shard" : " shards") : "unknown";
    }

    private static final Optional<SlotDecoration> READY_MARK = Optional.of(SlotDecoration.highlight(0x704EA6FF));

    static Optional<SlotDecoration> mark(BoxBook.Row row, boolean text) {
        if (row.shard().locked()) return Optional.empty();
        if (row.surplus() > 0) {
            var label = text ? Optional.of(compact(row.surplus())) : Optional.<String>empty();
            return Optional.of(new SlotDecoration(label, 0xCBFFE3, OptionalInt.of(0x6943CE92)));
        }
        return row.ready() ? READY_MARK : Optional.empty();
    }

    // Round down so the slot never suggests selling an extra shard.
    private static String compact(long n) {
        if (n < 1000) return number(n);
        if (n < 1000000) return n / 1000 + "k";
        if (n < 1000000000) return n / 1000000 + "M";
        return "999M";
    }
}
