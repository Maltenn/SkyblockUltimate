package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Align;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.ui.WornPiece;
import io.github.maltenn.skyblockultimate.features.items.SetBook.Kind;
import io.github.maltenn.skyblockultimate.features.items.SetBook.State;
import io.github.maltenn.skyblockultimate.features.items.WardrobeBook.StoredSet;
import java.util.*;
import java.util.function.Function;

final class WardrobePanel {
    private WardrobePanel() {}

    private static final int ACROSS = 3;

    /**
     * @param strip switches the view, empty where there is only the list
     * @param models what a set looks like when worn, to show this page's sets side by side; null for the list
     */
    static Element overview(WardrobeBook book, Kind kind, int page, SetBook favourites, Settings settings,
                            Map<Element, StoredSet> shown, Element strip, Function<StoredSet, List<WornPiece>> models) {
        var sets = new ArrayList<>(book.known(kind));
        if (!settings.get(Wardrobe.PANEL) || sets.stream().noneMatch(StoredSet::usable)) return Element.EMPTY;
        if (settings.get(Wardrobe.HIDE_EMPTY)) sets.removeIf(s -> s.state() == State.EMPTY);
        if (settings.get(Wardrobe.HIDE_LOCKED)) sets.removeIf(s -> s.state() == State.LOCKED);
        if (settings.get(Wardrobe.FAVOURITES_FIRST)) {
            sets.sort(Comparator.comparing(s -> !favourites.favourite(kind, s.number())));
        }
        int limit = settings.get(Wardrobe.PANEL_ROWS).intValue();
        List<Element> rows = new ArrayList<>();
        if (strip != Element.EMPTY) rows.add(strip);
        var here = models == null ? List.<StoredSet>of() : sets.stream().filter(s -> s.page() == page && s.usable()).toList();
        if (!here.isEmpty()) {
            List<Element> line = new ArrayList<>();
            for (var set : here) {
                boolean equipped = set.state() == State.EQUIPPED;
                boolean favourite = favourites.favourite(kind, set.number());
                var cell = new Element.Flow(false, List.of(Ui.wornSmall(models.apply(set)), Ui.value(set.number()
                        + (equipped ? " ✓" : "") + (favourite ? " ★" : ""),
                        equipped ? Tone.SUCCESS : favourite ? Tone.WARNING : Tone.NEUTRAL)), 1, Align.CENTER);
                shown.put(cell, set);
                line.add(cell);
                if (line.size() == ACROSS || set == here.getLast()) {
                    rows.add(Element.row(Ui.ROW_GAP, line.toArray(Element[]::new)));
                    line.clear();
                }
            }
            return Ui.card(Ui.header("Armor sets"), rows);
        }
        int above = rows.size();
        for (var set : sets) {
            if (rows.size() - above == limit) break;
            boolean favourite = favourites.favourite(kind, set.number());
            boolean equipped = set.state() == State.EQUIPPED;
            Tone tone = equipped ? Tone.SUCCESS : favourite ? Tone.WARNING : Tone.NEUTRAL;
            String tag = set.number() + (equipped ? " ✓" : "") + (favourite ? " ★" : "")
                    + (page == set.page() ? "" : " p" + set.page());
            var parts = new ArrayList<Element>();
            parts.add(Ui.value(tag, tone));
            if (set.usable()) {
                for (var piece : set.pieces()) {
                    parts.add(piece.empty() ? Ui.hint("–") : new Element.ItemIcon(piece.skyblockId(), Ui.ICON_SIZE));
                }
                parts.add(Element.flex(Ui.value(shorten(set.label(), 15), tone)));
                if (settings.get(Wardrobe.VALUES) && set.total() > 0) parts.add(Ui.value(total(set), tone));
            } else parts.add(Ui.hint(set.state() == State.LOCKED ? "Locked" : "Empty"));
            var row = Element.row(Ui.ROW_GAP, parts.toArray(Element[]::new));
            shown.put(row, set);
            rows.add(row);
        }
        if (sets.size() > limit) rows.add(Ui.hint("+" + (sets.size() - limit) + " more"));
        return Ui.card(Ui.header(kind == Kind.ARMOR ? "Armor sets" : "Equipment sets"), rows);
    }

    private static String shorten(String text, int limit) {
        return text.codePointCount(0, text.length()) > limit ? text.substring(0, text.offsetByCodePoints(0, limit - 1)) + "…" : text;
    }

    private static String total(StoredSet set) {
        return Format.coins(set.total()) + (set.complete() ? "" : "+");
    }

    /** The words every piece's name starts with ("Hot Crimson"), or empty when the pieces are of different sets. */
    static String family(List<WardrobeBook.Piece> pieces) {
        String[] common = null;
        for (var piece : pieces) {
            if (piece.empty()) continue;
            int stars = piece.name().indexOf(" ✪");
            String[] words = (stars < 0 ? piece.name() : piece.name().substring(0, stars)).split(" ");
            if (common == null) {
                common = Arrays.copyOf(words, words.length - 1); // the last word is the piece's own
                continue;
            }
            int same = 0;
            while (same < Math.min(common.length, words.length - 1) && common[same].equals(words[same])) same++;
            common = Arrays.copyOf(common, same);
        }
        return common == null ? "" : String.join(" ", common);
    }

    /** What a piece is called under its set's name: "Helmet". */
    private static String own(WardrobeBook.Piece piece, String family) {
        return shorten(piece.name().substring(family.length()).strip().split(" ")[0], 15);
    }

    /** The pieces beside the model: "Helmet" under the set's name, or whole names on lines of their own. */
    private static List<Element> beside(StoredSet set, String family, boolean values) {
        List<Element> lines = new ArrayList<>();
        for (var piece : set.pieces()) {
            if (piece.empty()) {
                lines.add(Ui.hint("–"));
                continue;
            }
            String value = !values ? "" : piece.value().isEmpty() ? "no price" : Format.coins(piece.value().getAsDouble());
            if (!family.isEmpty()) {
                lines.add(Ui.row(own(piece, family), value));
            } else {
                lines.add(Ui.hint(shorten(piece.name(), 14)));
                if (values) lines.add(Ui.row("", value));
            }
        }
        return lines;
    }

    /** @param worn the set for the player's model, or empty to show icons */
    static Element hover(StoredSet set, Optional<StoredSet> equipped, boolean shift, Settings settings, List<WornPiece> worn) {
        if (set == null || !set.usable() || !settings.get(Wardrobe.HOVER)) return Element.EMPTY;
        List<Element> rows = new ArrayList<>();
        boolean values = settings.get(Wardrobe.VALUES);
        String family = family(set.pieces());
        if (!worn.isEmpty()) {
            rows.add(Element.row(5, Ui.worn(worn), Element.flex(new Element.Flow(false,
                    beside(set, family, values), Ui.ROW_GAP, Align.STRETCH))));
        } else for (var piece : set.pieces()) {
            if (piece.empty()) rows.add(Ui.hint("–"));
            else rows.add(Ui.itemRow(piece.skyblockId(), family.isEmpty() ? shorten(piece.name(), 15) : own(piece, family),
                    !values ? "" : piece.value().isEmpty() ? "no price" : Format.coins(piece.value().getAsDouble())));
        }
        if (values && set.total() > 0) rows.add(Ui.row("Total", total(set)));
        if (settings.get(Wardrobe.STATS)) {
            var stats = WardrobeStats.sum(set.pieces());
            var against = equipped.filter(s -> s.number() != set.number() && s.usable());
            var base = against.map(s -> WardrobeStats.sum(s.pieces())).orElse(Map.of());
            for (String key : WardrobeStats.keys(stats, base, shift)) {
                double delta = against.isEmpty() ? 0 : WardrobeStats.delta(key, stats, base);
                String unit = key.endsWith("%") ? "%" : key.endsWith(" s") ? "s" : "";
                String label = key.substring(0, key.length() - unit.length()).strip();
                String change = delta == 0 ? "" : "  " + (delta > 0 ? "+" : "−") + Format.shortNumber(Math.abs(delta)) + unit;
                rows.add(Ui.row(label, Format.shortNumber(stats.getOrDefault(key, 0d)) + unit + change,
                        delta > 0 ? Tone.SUCCESS : delta < 0 ? Tone.DANGER : Tone.NEUTRAL));
            }
        }
        return Ui.card(family.isEmpty() ? Ui.header("Set " + set.number())
                : Ui.header("Set " + set.number(), Ui.value(shorten(family, 18))), rows);
    }
}
