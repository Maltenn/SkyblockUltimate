package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.ui.Align;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.BoxStyle;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Insets;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Supplier;

/**
 * The unlock banner: a card at the top of the screen when a drop fills a new slot of the
 * collection log (or, with {@code banner = all}, any slot). It names the item, its source, how
 * far that source is filled, the kill count it came at and how lucky that was.
 *
 * @param row the row of the log the item falls into, or null when it has none
 * @param rgb the colour of the item's rarity
 * @param millis how long it stays, 0 for the example in the editor
 */
record CollectionBanner(String itemId, String item, String source, int filled, int size, String kcLabel,
                        long kc, Optional<Long> oneIn, boolean first, long count, int logFilled, int logSize, Row row, int rgb, long millis) {
    static final ValueKey<CollectionBanner> VIEW = ValueKey.of("collection.banner", CollectionBanner.class);

    /** The most slots side by side; a longer row shows the part around the new one. */
    static final int ACROSS = 9;
    private static final float ICON = 16;
    private static final BoxStyle CARD = BoxStyle.HUD_PANEL.withPadding(new Insets(7, 6, 7, 7)).withMinSize(132, 0);
    private static final BoxStyle WELL = new BoxStyle(ThemeTokens.SURFACE_SUNKEN, null, 0, 0, Insets.all(1), ICON + 2, ICON + 2, 0);

    /** @param at which of {@code slots} the item falls into
     *  @param rgb the colour of its rarity */
    record Row(List<Slot> slots, int at, int rgb) {
        Row {
            slots = List.copyOf(slots);
        }

        /** The part of a source's row around the slot of {@code itemId}. */
        static Row of(List<CollectionView.Item> items, String itemId, int rgb) {
            int at = 0;
            while (at < items.size() - 1 && !items.get(at).id().equals(itemId)) at++;
            int from = Math.clamp(at - ACROSS / 2, 0, Math.max(0, items.size() - ACROSS));
            return new Row(items.subList(from, Math.min(items.size(), from + ACROSS)).stream()
                    .map(item -> new Slot(item.id(), item.obtained())).toList(), at - from, rgb);
        }
    }

    record Slot(String itemId, boolean filled) {
    }

    /** @param look slot, card, party or door */
    Element content(String look) {
        return switch (look) {
            case "party" -> reveal(Element.Reveal.Scene.PARTY);
            case "door" -> reveal(Element.Reveal.Scene.DOOR);
            case "slot" -> row == null ? card() : intoTheSlot();
            default -> card();
        };
    }

    private Element reveal(Element.Reveal.Scene scene) {
        String where = source + " " + filled + "/" + size;
        if (kc > 0 && !kcLabel.isEmpty()) where += " · " + counted();
        String name = count > 1 ? item + " ×" + number(count) : item;
        if (row == null) return new Element.Reveal(scene, itemId, name, where, rgb, millis);
        return new Element.Reveal(scene, itemId, name, where, rgb, millis,
                row.slots.stream().map(slot -> new Element.Reveal.Slot(slot.itemId, slot.filled)).toList(), row.at);
    }

    /** The log's own row: name and source over it, how full it is at the right, and the item falls into its slot. */
    private Element intoTheSlot() {
        var name = new Span(count > 1 ? item + " ×" + number(count) : item, ColorRef.rgb(light(row.rgb)), true);
        String where = kc > 0 && !kcLabel.isEmpty() ? source + " · " + counted() : source;
        String side = filled == size ? "Complete" : oneIn.map(n -> "1 in " + number(n)).orElse("");
        var right = new ArrayList<Element>();
        right.add(Ui.flat(new Span(filled + "/" + size, filled == size ? ThemeTokens.SUCCESS : ThemeTokens.TEXT, true)));
        if (!side.isEmpty()) right.add(Ui.flat(Span.of(side, ThemeTokens.HUD_LABEL)));
        return new Element.Box(new Element.Flow(false, List.of(
                Element.row(10, Element.flex(new Element.Flow(false, List.of(Ui.flat(name), Ui.flat(Span.of(where, ThemeTokens.HUD_LABEL))), 1,
                        Align.START)), new Element.Flow(false, right, 1, Align.END)),
                slots()), 6, Align.STRETCH), CARD);
    }

    /** The row of the log, and the item on its way into its own slot. */
    private Element slots() {
        var slots = new ArrayList<Element>();
        for (int i = 0; i < row.slots.size(); i++) {
            Slot slot = row.slots.get(i);
            slots.add(new Element.Box(i == row.at ? Element.ItemIcon.landing(itemId, ICON, row.rgb)
                    : new Element.ItemIcon(slot.itemId, ICON, slot.filled ? 1 : 0.3f), WELL));
        }
        return new Element.Flow(false, List.of(new Element.Flow(true, slots, 2, Align.CENTER)), 0, Align.CENTER);
    }

    /** Readable on the card: the dark rarities are nearly as dark as it. */
    private static int light(int rgb) {
        int out = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int part = rgb >> shift & 0xFF;
            out |= Math.round(part + (255 - part) * 0.35f) << shift;
        }
        return out;
    }

    private Element card() {
        var rows = new ArrayList<Element>();
        rows.add(Element.row(6, new Element.ItemIcon(itemId, 16),
                Element.flex(Element.column(1,
                        Ui.flat(new Span(item, ThemeTokens.TEXT, true)),
                        Ui.flat(Span.of(source + "  " + filled + "/" + size, ThemeTokens.TEXT_MUTED))))));
        String title = first ? (filled == size ? "All drops found" : "New in your log") : "Collection log ×" + count;
        if (row != null) {
            // A box of its own: a card of the HUD keeps two lines and would leave out the row the item falls into.
            rows.addFirst(Element.row(10, Element.flex(Ui.flat(Span.of(title, ThemeTokens.HUD_LABEL))),
                    Ui.flat(Span.of(logFilled + "/" + logSize, ThemeTokens.HUD_LABEL))));
            rows.add(slots());
            return new Element.Box(new Element.Flow(false, rows, 5, Align.STRETCH), CARD);
        }
        rows.add(Ui.meter(size == 0 ? 0 : (float) filled / size, filled == size ? Tone.SUCCESS : Tone.ACCENT));
        String luck = luck();
        if (!luck.isEmpty()) rows.add(Ui.hint(luck));
        return Ui.card(Ui.header(title, Ui.chip(logFilled + "/" + logSize, Tone.ACCENT)), rows);
    }

    /** "At 1,532 kills · 1 in 1,000" with a lucky or dry word when the rate is known. */
    String luck() {
        var parts = new ArrayList<String>();
        if (kc > 0 && !kcLabel.isEmpty()) parts.add("At " + counted());
        oneIn.ifPresent(n -> {
            parts.add("1 in " + number(n));
            if (kc > 0 && first) parts.add(kc <= n ? "lucky" : "unlucky ×" + String.format(Locale.ROOT, "%.1f", (double) kc / n));
        });
        return String.join(" · ", parts);
    }

    /** "1,532 kills", and "1 kill" for the first. */
    private String counted() {
        String word = kcLabel.toLowerCase(Locale.ROOT);
        return number(kc) + " " + (kc == 1 && word.endsWith("s") ? word.substring(0, word.length() - 1) : word);
    }

    static String number(long n) {
        return NumberFormat.getIntegerInstance(Locale.ROOT).format(n);
    }

    /** @param look what the player picked: slot, card, party or door */
    static HudWidget widget(Supplier<String> look) {
        var row = new ArrayList<CollectionView.Item>();
        for (String id : List.of("REVENANT_FLESH", "FOUL_FLESH", "REVENANT_CATALYST", "UNDEAD_CATALYST", "BEHEADED_HORROR",
                "SCYTHE_BLADE", "SNAKE_RUNE", "WARDEN_HEART", "SHARD_OF_THE_SHREDDED")) {
            row.add(new CollectionView.Item(id, id, OptionalDouble.empty(), id.startsWith("S") && !id.startsWith("SC") || id.startsWith("W")
                    ? 0 : 1, 0, 0, 0, 0));
        }
        var example = new CollectionBanner("SCYTHE_BLADE", "Scythe Blade", "Revenant Horror", 7, 12, "Kills", 1532,
                Optional.of(500L), true, 1, 112, 554, Row.of(row, "SCYTHE_BLADE", 0xFFAA00), 0xFFAA00, 0);
        return HudWidget.builder("everyday.collection_banner").name("Collection log banner")
                .settings("everyday.collection_log").rows(2)
                .placement(Placement.screen(Anchor.TOP_CENTER, 0, 24))
                .activity(VIEW).happening(v -> v.get(VIEW).isPresent())
                .content(v -> v.get(VIEW).map(b -> b.content(look.get())).orElse(Element.EMPTY))
                .preview(VIEW, example).build();
    }
}
