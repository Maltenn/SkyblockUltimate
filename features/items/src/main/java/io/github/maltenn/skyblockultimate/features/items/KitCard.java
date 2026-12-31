package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.items.KitFinder.Check;
import io.github.maltenn.skyblockultimate.features.items.KitFinder.Found;
import io.github.maltenn.skyblockultimate.features.items.KitFinder.Place;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** What is missing from a kit in words: one line for chat, and the panel beside a menu. */
final class KitCard {
    /** Lines of items in the panel, and names in the chat line. */
    private static final int ROWS = 8, NAMES = 5;
    static final String NOWHERE = "Not found";

    private final Map<Element, PanelPart> parts = new IdentityHashMap<>();

    /** By place, in the order of the kit, what nobody knows a place of last. */
    static Map<String, List<Found>> byPlace(List<Found> missing) {
        var groups = new LinkedHashMap<String, List<Found>>();
        for (var found : missing) if (found.where() != null) {
            groups.computeIfAbsent(found.where().label(), label -> new ArrayList<>()).add(found);
        }
        for (var found : missing) if (found.where() == null) groups.computeIfAbsent(NOWHERE, label -> new ArrayList<>()).add(found);
        return groups;
    }

    /** {@code 3 of 64} for a stack that ran low, else empty. */
    static String amount(Found found) {
        long of = found.item().any() ? 1 : found.item().count();
        return of < 2 ? "" : Format.shortNumber(found.have()) + " of " + Format.shortNumber(of);
    }

    /** One line: {@code fishing: 2 missing. Backpack 3: Rod of the Sea. Sacks: Sea Soup (3 of 64)}. */
    static String line(Check check, long now, long stale) {
        String name = check.kit().name();
        var missing = check.missing();
        if (missing.isEmpty()) return name + ": you have it all";
        var text = new StringBuilder(name).append(": ").append(missing.size()).append(" missing.");
        int left = NAMES;
        for (var group : byPlace(missing).entrySet()) {
            if (left <= 0) break;
            var shown = group.getValue().subList(0, Math.min(left, group.getValue().size()));
            var place = shown.getFirst().where();
            text.append(' ').append(group.getKey()).append(place != null && old(place, now, stale) ? " (seen " + age(place, now) + ")" : "")
                    .append(": ").append(shown.stream().map(found -> found.item().name()
                            + (amount(found).isEmpty() ? "" : " (" + amount(found) + ")")).collect(Collectors.joining(", "))).append('.');
            left -= shown.size();
        }
        if (missing.size() > NAMES) text.append(" +").append(missing.size() - NAMES).append(": /sbu kit");
        return text.toString();
    }

    static boolean old(Place place, long now, long stale) {
        return place.seenMillis() != StoragePlaces.NOW && (place.seenMillis() < 0 || now - place.seenMillis() > stale);
    }

    static String age(Place place, long now) {
        return place.seenMillis() == StoragePlaces.NOW ? "" : place.seenMillis() < 0 ? "long ago"
                : StoragePanel.ago(now - place.seenMillis());
    }

    /** Sacks give out what is missing by a command of their own, everything else opens its place. */
    static Optional<MenuButton> command(Found found, boolean rift) {
        if (found.where() == null || rift) return Optional.empty();
        String id = found.item().id();
        if (!found.where().sacks() || !id.matches("[A-Z0-9_]+(?::[0-9]+)?") || id.equals("POTION")) return found.where().open();
        long take = Math.max(1, Math.min(found.left(), found.stored()));
        return Optional.of(new MenuButton("kit_sacks", "Get " + Format.shortNumber(take) + " from sacks", "MENU_SACKS", "gfs " + id + " " + take,
                MenuButtons.State.NORMAL, false));
    }

    Optional<PanelPart> part(Element element) {
        return Optional.ofNullable(parts.get(element));
    }

    Element empty() {
        parts.clear();
        return Element.EMPTY;
    }

    /**
     * @param here the label of the place that is open, or empty
     * @param slots the menu slots with a missing item in them, for the lines of this place
     * @param outline shows the island chests, or null away from home
     */
    Element panel(Check check, List<String> unseen, String here, List<Integer> slots, boolean rift, long now, long stale,
            Runnable outline, Runnable stop) {
        parts.clear();
        var rows = new ArrayList<Element>();
        var missing = check.missing();
        int left = ROWS;
        for (var group : byPlace(missing).entrySet()) {
            if (left <= 0) break;
            var place = group.getValue().getFirst().where();
            boolean open = group.getKey().equals(here);
            var head = Ui.row(group.getKey(), place == null || place.seenMillis() == StoragePlaces.NOW ? "" : open ? "Here"
                    : place.seenMillis() < 0 ? "" : StorageCard.age(Math.max(0, now - place.seenMillis())),
                    open ? Tone.ACCENT : place != null && old(place, now, stale) ? Tone.WARNING : Tone.NEUTRAL);
            rows.add(head);
            if (open) parts.put(head, new PanelPart(Optional.empty(), Optional.empty()).at(slots));
            else if (place != null && place.chest() != null && outline != null) parts.put(head, PanelPart.local(outline));
            for (var found : group.getValue().subList(0, Math.min(left, group.getValue().size()))) {
                var row = Ui.itemRow(found.item().icon(), found.item().name(), amount(found));
                rows.add(row);
                left--;
                var command = open ? Optional.<MenuButton>empty() : command(found, rift);
                if (command.isPresent()) {
                    parts.put(row, new PanelPart(Optional.empty(), command));
                    parts.putIfAbsent(head, new PanelPart(Optional.empty(), found.where().open()));
                } else if (parts.containsKey(head)) parts.put(row, parts.get(head));
            }
        }
        if (missing.size() > ROWS) rows.add(Ui.hint("+" + (missing.size() - ROWS) + " more: /sbu kit"));
        if (!unseen.isEmpty() && missing.stream().anyMatch(found -> found.where() == null)) {
            rows.add(Ui.hint("Never opened: " + unseen.getFirst() + (unseen.size() > 1 ? " +" + (unseen.size() - 1) : "")));
        }
        var end = Ui.chip("Stop", Tone.ACCENT);
        parts.put(end, PanelPart.local(stop));
        rows.add(end);
        return Ui.card(Ui.header(check.kit().name(), Ui.value(missing.size() + " missing")), rows);
    }
}
