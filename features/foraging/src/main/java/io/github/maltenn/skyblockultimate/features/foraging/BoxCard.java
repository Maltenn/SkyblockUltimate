package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.HuntingBox.*;
import static io.github.maltenn.skyblockultimate.features.foraging.WoodCard.number;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.text.Plural;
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
        return new BoxCard(pricing ? number(t.value()) + (t.unpriced() > 0 ? "+ coins" : " coins") : number(t.shards()) + " " + Plural.of(t.shards(), "shard"),
                pricing ? number(t.surplusValue()) + (missing ? "+ coins" : " coins") : number(t.surplus()) + " " + Plural.of(t.surplus(), "shard"),
                stale, !coverage.complete());
    }

    private Element header() {
        return Ui.header("Hunting Box", Ui.value(value));
    }

    static Element render(ValueReader reader) {
        var card = reader.get(KEY).orElse(null);
        if (card == null) return Element.EMPTY;
        long minutes = reader.get(READ_AGE_MINUTES).orElse(0L);
        long unread = reader.get(PAGES_UNREAD).orElse(0L);
        var lines = new ArrayList<Element>();
        lines.add(Ui.row("Spare", card.surplus));
        long ready = reader.get(READY).orElse(0L);
        if (ready > 0) lines.add(Ui.row("Ready to level", number(ready) + (ready == 1 ? " shard" : " shards"), Tone.SUCCESS));
        lines.add(Ui.row("Oldest read", minutes < 1 ? "Just now" : (minutes < 60 ? minutes + "m" : minutes / 60 + "h") + " ago"));
        if (card.partial) lines.add(Ui.hint(unread > 0 ? unread + (unread == 1 ? " page" : " pages") + " not read yet" : "Not every page read"));
        if (minutes >= card.staleHours * 60) lines.add(Ui.chip("Old count · reopen the box", Tone.WARNING));
        return Ui.card(card.header(), lines);
    }

    Element panel(BoxBook.Totals t, BoxBook.Coverage c, String sort, long limit, boolean pricing, boolean include) {
        var lines = new ArrayList<Element>();
        lines.add(Ui.row("Stored", number(t.shards()) + " shards · " + t.kinds() + " kinds"));
        lines.add(Ui.row("Spare", pricing ? number(t.surplus()) + " · " + surplus : surplus));
        if (t.ready() > 0) lines.add(Ui.row("Ready to level", number(t.ready()), Tone.SUCCESS));
        boolean sell = sort.equals("surplus");
        for (var row : t.sorted(sort).stream().limit(limit).toList()) {
            String count = "×" + number(sell ? row.surplus() : row.amount());
            if (pricing && row.price().isPresent()) count += " · " + coins(sell ? row.sell() : row.value());
            lines.add(Ui.row(row.shard().name(), count));
        }
        if (!c.complete() || c.searching()) lines.add(Ui.hint(c.read() + "/" + c.pages() + " pages read" + (c.searching() ? " · clear the search to see all" : "")));
        if (c.skipped() > 0) lines.add(Ui.hint(c.skipped() + " not readable"));
        if (t.pending() > 0) lines.add(Ui.hint("+" + number(t.pending()) + " sent to the box since" + (include ? "" : ", not counted")));
        if (pricing && t.unpriced() > 0) lines.add(Ui.hint(number(t.unpriced()) + " without a price"));
        return Ui.card(header(), lines);
    }

    private static String coins(double amount) {
        return number(Math.round(amount));
    }

    /** @param island where the player is, or null for no word on who drops the shard */
    static Element hover(BoxBook.Row row, boolean pricing, boolean include, String island) {
        var s = row.shard();
        var lines = new ArrayList<Element>();
        String pending = row.pending() == 0 ? "" : " +" + row.pending() + (include ? " on the way" : " on the way, not counted");
        s.rarity().ifPresent(r -> lines.add(Ui.row("Rarity", r.word())));
        lines.add(Ui.row("Level", s.level() + "/10"));
        if (s.locked()) lines.add(Ui.chip("Locked", Tone.NEUTRAL));
        lines.add(Ui.row("Owned", number(s.owned()) + pending));
        if (!s.maxed()) {
            if (row.hunting() > 0) lines.add(Ui.row("Needs", "Hunting " + row.hunting(), Tone.WARNING));
            s.need().ifPresent(n -> lines.add(Ui.row("To next level", number(n), row.ready() ? Tone.SUCCESS : Tone.NEUTRAL)));
            s.toMax().ifPresent(n -> lines.add(Ui.row("To max", number(n))));
        }
        lines.add(Ui.row("Spare", row.surplus() == 0 ? "Keep all" : number(row.surplus())));
        if (pricing && row.price().isPresent()) {
            lines.add(Ui.row("Price each", coins(row.price().orElse(0))));
            lines.add(Ui.row("Worth of all", coins(row.value())));
            if (row.surplus() > 0) lines.add(Ui.row("Worth of spare", coins(row.sell())));
        } else if (pricing) lines.add(Ui.hint("No price"));
        if (island != null && !s.maxed()) lines.addAll(ShardCatalog.rows(s.id(), island, 3));
        return Ui.card(Ui.header(s.name()), lines);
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
