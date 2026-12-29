package io.github.maltenn.skyblockultimate.features.world.fairy;

import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;

/**
 * @param unlisted souls Hypixel counts on this island that our list has no place for
 * @param unlistedOverall the same for all of SkyBlock, where fishing, visitors and dungeon rooms give some
 */
record FairySoulCard(String island, String progress, int unlisted, Long distance, String overall,
        int unlistedOverall, List<String> details, Tia tia) {
    static final ValueKey<FairySoulCard> CARD = ValueKey.of("world.fairy_souls_card", FairySoulCard.class);

    /** The other islands with the most souls left; the rest is one number. */
    private static final int OTHER_ISLANDS = 4;

    private record Other(String id, int left) {}

    private static final Comparator<Other> MOST_LEFT =
            Comparator.comparingInt(Other::left).reversed().thenComparing(Other::id);

    static FairySoulCard snapshot(String here, SoulBook book, FairySoulData data, Long distance) {
        var details = new ArrayList<String>();
        var ids = new TreeSet<>(data.islands().keySet());
        ids.addAll(book.reported());
        ids.remove(here);
        if (book.before(here) > 0) details.add(book.before(here) + " found, place unknown");
        var others = new ArrayList<Other>(ids.size());
        for (String id : ids) {
            int left = book.total(id, data) - book.found(id);
            if (left > 0) others.add(new Other(id, left));
        }
        others.sort(MOST_LEFT);
        for (Other other : others.subList(0, Math.min(OTHER_ISLANDS, others.size()))) {
            int unlisted = book.unlisted(other.id, data);
            details.add(GuideMenuRead.name(other.id) + " " + book.found(other.id) + "/" + book.total(other.id, data)
                    + (unlisted > 0 ? ", " + missing(unlisted) : ""));
        }
        if (others.size() > OTHER_ISLANDS) details.add("+" + (others.size() - OTHER_ISLANDS) + " more islands");
        return new FairySoulCard(GuideMenuRead.name(here), book.found(here) + "/" + book.total(here, data),
                book.unlisted(here, data), distance, book.overall() + "/" + data.max(),
                book.unlisted(data), List.copyOf(details), book.tia());
    }

    /** The same with another distance: only that changes while no soul is found. */
    FairySoulCard at(Long distance) {
        return new FairySoulCard(island, progress, unlisted, distance, overall, unlistedOverall, details, tia);
    }

    private static String missing(int souls) { return souls + " in places we do not know"; }

    static HudWidget widget() {
        return HudWidget.builder("world.fairy_souls").hiddenByDefault().name("Fairy Souls").show(Show.WHEN_ACTIVE)
                .takesTurns("world.enigma_souls", 10)
                .rows(2).happening(reader -> reader.get(CARD).isPresent())
                .preview(CARD, new FairySoulCard("Hub", "12/81", 0, 24L, "12/295", 18, List.of(), new Tia(7, 5)))
                .content(reader -> reader.get(CARD).map(card -> card.render(reader.get(HudWidget.EXPANDED).orElse(false)))
                        .orElse(Element.EMPTY)).build();
    }

    private Element render(boolean expanded) {
        List<Element> rows = new ArrayList<>();
        rows.add(Ui.keyRow(island, progress));
        if (distance != null) rows.add(Ui.row("Next", distance + " m"));
        // With nothing left to lead to, this says why the count is not full.
        if (unlisted > 0 && (expanded || distance == null)) rows.add(Ui.hint(unlisted + " here not on our list"));
        rows.add(Ui.row("Overall", overall));
        if (tia.ready()) {
            rows.add(Ui.row("Ready for Tia", tia.souls()));
            rows.add(Ui.hint(tia.gain()));
        }
        if (expanded) {
            var more = new ArrayList<Element>();
            if (unlistedOverall > 0) more.add(Ui.hint(missing(unlistedOverall)));
            details.forEach(detail -> more.add(Ui.hint(detail)));
            if (!more.isEmpty()) rows.add(Element.column(Ui.ROW_GAP, more));
        }
        return Ui.card("Fairy Souls", rows.toArray(Element[]::new));
    }
}
