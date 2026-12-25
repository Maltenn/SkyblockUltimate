package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.ItemTip;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.ui.Align;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.BoxStyle;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Insets;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.items.StorageLayout.Kind;
import io.github.maltenn.skyblockultimate.features.items.StorageLayout.PageId;
import io.github.maltenn.skyblockultimate.features.items.StoragePage.Slot;
import io.github.maltenn.skyblockultimate.features.items.StoragePlaces.Elsewhere;
import io.github.maltenn.skyblockultimate.features.items.StorageSearch.Found;
import io.github.maltenn.skyblockultimate.features.items.StorageSearch.Hit;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** The cards beside a storage menu: what the search box found on every page, or a button for each page. */
final class StoragePanel {
    private static final int CELL = 12;
    private static final int GAP = 1;
    /** Pixels for the words of an item's line in a card 146 wide, the room beside a menu at 480 x 270. */
    private static final int LINE = 114;

    private final StorageStore store;
    private final Map<Element, PanelPart> parts = new IdentityHashMap<>();
    private PageId open;
    private boolean rift;
    private long now;
    private long stale;

    StoragePanel(StorageStore store) {
        this.store = store;
    }

    /** For the page that is open, if one is. */
    StoragePanel at(PageId open, boolean rift, long now, long stale) {
        parts.clear();
        this.open = open;
        this.rift = rift;
        this.now = now;
        this.stale = stale;
        return this;
    }

    Element empty() {
        parts.clear();
        return Element.EMPTY;
    }

    Optional<PanelPart> part(Element element) {
        return Optional.ofNullable(parts.get(element));
    }

    /** @param elsewhere what the same words find outside the storage pages, without what the player holds */
    Element found(Found found, Elsewhere elsewhere, int most) {
        var rows = new ArrayList<Element>();
        int shown = Math.min(found.pages().size(), most / 2);
        int each = shown == 0 ? 0 : Math.max(1, most / shown - 1);
        for (var page : found.pages().subList(0, shown)) {
            var id = page.page();
            rows.add(part(head(id), tip(id), id));
            var groups = new LinkedHashMap<String, List<Hit>>();
            for (var hit : page.hits()) groups.computeIfAbsent(hit.slot().name(), name -> new ArrayList<>()).add(hit);
            int left = groups.size();
            for (var group : groups.values().stream().limit(each).toList()) {
                int more = --left > 0 && groups.size() - left == each ? left : 0;
                Slot slot = group.getFirst().slot();
                int count = group.stream().mapToInt(hit -> hit.slot().count()).sum();
                String value = (count > 1 ? "×" + Format.shortNumber(count) : "") + (more > 0 ? " +" + more : "");
                rows.add(part(Ui.itemRow(slot.icon(), cut(slot.name(), (LINE - 7 * value.length()) / 6), value.strip()),
                        new ItemTip(slot.icon(), slot.title(), slot.lore()), id));
            }
        }
        if (!elsewhere.isEmpty()) {
            Element row = Ui.row("Elsewhere", StorageMenu.count(elsewhere.items(), elsewhere.exact()));
            var lines = new ArrayList<String>();
            for (var section : elsewhere.sections()) {
                lines.add(section.kind().label + " " + StorageMenu.count(section.count(), section.exact()));
            }
            lines.add("/sbu storage shows where");
            parts.put(row, new PanelPart(Optional.of(new ItemTip("minecraft:chest", "Elsewhere", lines)), Optional.empty()));
            rows.add(row);
        }
        int hidden = found.pages().size() - shown;
        if (hidden > 0) rows.add(Ui.hint("+" + hidden + " more: /sbu storage"));
        int unseen = store.unseen().size();
        if (unseen > 0) rows.add(Ui.hint(pages(unseen) + " never opened"));
        int names = store.namesOnly();
        if (names > 0) rows.add(Ui.hint(pages(names) + ": names only"));
        return Ui.card(found.isEmpty() ? Ui.header("Not found") : Ui.header(Format.shortNumber(found.items()) + " found",
                Ui.value(pages(found.pages().size()))), rows);
    }

    static String pages(int count) {
        return count == 1 ? "1 page" : count + " pages";
    }

    private static String cut(String name, int most) {
        return name.length() <= most ? name : name.substring(0, Math.max(1, most - 1)).strip() + "…";
    }

    private Element head(PageId id) {
        boolean here = id.equals(open);
        long age = age(id);
        return new Element.Flow(true, List.of(
                Ui.flat(new Span(id.label(), here ? ThemeTokens.HUD_LABEL : ThemeTokens.ACCENT_TEXT, true)),
                new Element.Flex(new Element.Spacer(Ui.LABEL_GAP, 0), 1),
                here ? Ui.value("Here") : Ui.value(StorageCard.age(age), age > stale ? Tone.WARNING : Tone.NEUTRAL)),
                0, Align.CENTER);
    }

    private long age(PageId id) {
        return store.get(id).map(page -> Math.max(0, now - page.seenMillis())).orElse(0L);
    }

    /** One known page a button, in the places they have in the Storage menu. */
    Element buttons() {
        var rows = new ArrayList<Element>();
        for (Kind kind : Kind.values()) {
            // Only what a press can open from here: Rift Storage has no command, and the Rift allows no other.
            if (rift || !kind.storage()) continue;
            int last = 0;
            for (int n = 1; n <= kind.limit; n++) if (known(new PageId(kind, n))) last = n;
            for (int from = 1; from <= last; from += 9) {
                var line = new ArrayList<Element>();
                line.add(from > 1 ? new Element.Spacer(CELL, CELL) : new Element.ItemIcon(
                        kind == Kind.ENDER ? "minecraft:ender_chest" : "minecraft:chest", CELL));
                for (int n = from; n <= Math.min(last, from + 8); n++) {
                    var id = new PageId(kind, n);
                    line.add(known(id) ? part(cell(id), tip(id), id) : new Element.Spacer(CELL, CELL));
                }
                rows.add(new Element.Flow(true, line, GAP, Align.CENTER));
            }
        }
        return parts.size() < 2 ? empty()
                : Ui.card(Element.EMPTY, List.of(new Element.Flow(false, rows, GAP, Align.START)));
    }

    private boolean known(PageId id) {
        return store.get(id).isPresent() || store.unseen().contains(id);
    }

    private Element cell(PageId id) {
        var page = store.get(id);
        boolean here = id.equals(open);
        var color = here ? Tone.ACCENT.text() : page.isEmpty() ? ThemeTokens.HUD_LABEL
                : page.get().full() ? Tone.WARNING.text() : ThemeTokens.TEXT;
        Element number = new Element.Stack(List.of(new Element.Spacer(CELL, CELL),
                Ui.flat(Span.of(Integer.toString(id.number()), color))), Anchor.CENTER);
        return new Element.Box(number, new BoxStyle((here ? Tone.ACCENT : Tone.NEUTRAL).soft(),
                null, 0, BoxStyle.RADIUS_THEME_SMALL, Insets.NONE, 0, 0, 0));
    }

    private Element part(Element element, ItemTip tip, PageId id) {
        Optional<MenuButton> click = rift || id.equals(open) ? Optional.empty() : id.open();
        parts.put(element, new PanelPart(Optional.of(tip), click));
        return element;
    }

    private ItemTip tip(PageId id) {
        return new ItemTip(icon(store.get(id), id), id.label(), about(store.get(id), id, now, id.equals(open)));
    }

    /** What a page says of itself: room and how old the reading is. */
    static List<String> about(Optional<StoragePage> page, PageId id, long now, boolean here) {
        var lines = new ArrayList<String>();
        if (page.isEmpty()) lines.add("Never opened");
        else {
            lines.add(page.get().full() ? "§6Full" : !page.get().counted() ? page.get().room()
                    : page.get().free() + " of " + page.get().size() + " free");
            if (!here) lines.add("Seen " + ago(now - page.get().seenMillis()));
        }
        if (!id.kind().storage()) lines.add(StorageLayout.elsewhere(id));
        return lines;
    }

    static String ago(long millis) {
        String age = StorageCard.age(Math.max(0, millis));
        return age.equals("now") ? "just now" : age + " ago";
    }

    /** The backpack of that size, else a chest. */
    static String icon(Optional<StoragePage> page, PageId id) {
        if (id.kind() == Kind.VAULT) return "minecraft:chest";
        if (id.kind() != Kind.BACKPACK) return "minecraft:ender_chest";
        return switch (page.map(StoragePage::size).orElse(0)) {
            case 9 -> "SMALL_BACKPACK";
            case 18 -> "MEDIUM_BACKPACK";
            case 27 -> "LARGE_BACKPACK";
            case 36 -> "GREATER_BACKPACK";
            case 45 -> "JUMBO_BACKPACK";
            default -> "minecraft:chest";
        };
    }
}
