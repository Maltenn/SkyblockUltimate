package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.StorageStock;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** What the Hunting Toolkit holds and which weapon the Huntaxe absorbed, as their menus last showed it. */
final class HuntingTools {
    enum Place {
        TOOLKIT("Hunting Toolkit"), HUNTAXE("Inside the Huntaxe");

        final String spot;

        Place(String spot) { this.spot = spot; }

        String key() { return "hunt_" + name().toLowerCase(Locale.ROOT); }
    }

    /** Things that lie in every such menu and are no tool. */
    private static final List<String> BUTTONS = List.of("HUNTING_TOOLKIT", "SKYBLOCK_MENU");
    /** Named after the feature that first kept them; whoever looks for items reads and writes the same labels. */
    private static final Id TRACKER = Id.of("items.storage");
    private static final long STEP = 60_000;
    private static final int MOST = 54;

    private final Map<Place, KeptItems> known = new EnumMap<>(Place.class);
    private final Map<Place, Long> saved = new EnumMap<>(Place.class);
    private final Tracker tracker;
    private final SkyblockState game;
    private final InstantSource clock;
    private String profile;

    HuntingTools(FeatureContext context) {
        tracker = context.service(Trackers.class).tracker(TRACKER);
        game = context.service(SkyblockState.class);
        clock = context.service(InstantSource.class);
        context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent()) hide();
        });
        context.own(context.service(Values.class).observe(SkyblockValues.PROFILE_ID,
                id -> id.ifPresentOrElse(this::load, this::hide)));
        context.service(Values.class).get(SkyblockValues.PROFILE_ID).ifPresent(this::load);
        context.own(context.service(MenuPanels.class).add(context.featureId(), this::read));
    }

    /** Null while its menu was never open. */
    KeptItems get(Place place) { return known.get(place); }

    private void hide() {
        profile = null;
        known.clear();
        saved.clear();
    }

    private void load(String id) {
        if (id.equals(profile)) return;
        hide();
        profile = id;
        for (var place : Place.values()) {
            tracker.label(place.key()).flatMap(text -> decode(place, text)).ifPresent(items -> known.put(place, items));
        }
    }

    static Optional<Place> place(String title) {
        if (StoragePatterns.TOOLKIT.compiled().matcher(title).matches()) return Optional.of(Place.TOOLKIT);
        return StoragePatterns.HUNTAXE.compiled().matcher(title).matches() ? Optional.of(Place.HUNTAXE) : Optional.empty();
    }

    /** Asked while a menu is open; nothing is drawn. */
    private Element read(MenuContents contents) {
        var menu = contents.menu().orElse(null);
        if (profile == null || menu == null || menu.items().isEmpty()) return Element.EMPTY;
        place(menu.title()).ifPresent(place -> items(place, menu, contents.items()).ifPresent(items -> keep(place, items)));
        return Element.EMPTY;
    }

    /** Empty while the menu is half changed, or when it is not the menu it looks like. */
    private Optional<List<KeptItems.Item>> items(Place place, Menu menu, List<SkyblockItem> all) {
        var items = new ArrayList<KeptItems.Item>();
        // Full items omit empty slots and buttons: both lists are in slot order.
        var full = all.iterator();
        for (var slot : menu.items()) {
            if (slot.skyblockId().isEmpty()) continue;
            if (!full.hasNext()) return Optional.empty();
            var item = full.next();
            if (!slot.skyblockId().get().equals(item.id())) return Optional.empty();
            if (slot.slot() >= menu.slots() || BUTTONS.contains(item.id())) continue;
            if (place == Place.HUNTAXE && item.name().contains("Huntaxe")) continue;
            var tip = game.menuTooltip(slot.slot());
            items.add(new KeptItems.Item(item.id(), item.name(), tip.isEmpty() ? List.of(item.name()) : tip,
                    item.uuid().filter(id -> !id.isBlank()).map(StorageStock::fingerprint), place.spot, 1, false, false,
                    clock.millis()));
        }
        if (full.hasNext()) return Optional.empty();
        // One weapon fits. More items are a recipe or a list of upgrades.
        return place == Place.HUNTAXE && items.size() > 1 ? Optional.empty() : Optional.of(items);
    }

    private void keep(Place place, List<KeptItems.Item> items) {
        var next = new KeptItems(items, 0);
        var old = known.put(place, next);
        long now = clock.millis();
        if (old != null && same(old, next) && now - saved.getOrDefault(place, 0L) < STEP) {
            // Equal but for the time: the search does not have to look at them again.
            known.put(place, old);
            return;
        }
        saved.put(place, now);
        tracker.setLabel(place.key(), encode(next));
    }

    private static boolean same(KeptItems one, KeptItems two) {
        return one.items().stream().map(HuntingTools::timeless).toList()
                .equals(two.items().stream().map(HuntingTools::timeless).toList());
    }

    private static KeptItems.Item timeless(KeptItems.Item item) {
        return new KeptItems.Item(item.id(), item.name(), item.tip(), item.fingerprint(), item.spot(), item.page(),
                item.armor(), item.worn(), 0);
    }

    // One line an item: id, time, fingerprint, name, then the tooltip.

    private static String safe(String text) { return text.replaceAll("[\\t\\r\\n]", " "); }

    static String encode(KeptItems items) {
        var lines = new ArrayList<String>();
        for (var item : items.items()) {
            var fields = new ArrayList<>(List.of(item.id(), Long.toString(item.seenMillis()), item.fingerprint().orElse(""),
                    item.name()));
            fields.addAll(item.tip());
            lines.add(String.join("\t", fields.stream().map(HuntingTools::safe).toList()));
        }
        return String.join("\n", lines);
    }

    /** A damaged line is left out. */
    static Optional<KeptItems> decode(Place place, String text) {
        var items = new ArrayList<KeptItems.Item>();
        text.lines().limit(MOST).forEach(line -> {
            String[] f = line.split("\t", -1);
            if (f.length < 5 || f[0].isBlank() || f[3].isBlank()) return;
            SavedNumbers.whole(f[1]).ifPresent(seen -> items.add(new KeptItems.Item(f[0], f[3],
                    List.of(f).subList(4, f.length), Optional.of(f[2]).filter(id -> !id.isEmpty()), place.spot, 1, false,
                    false, seen)));
        });
        return Optional.of(new KeptItems(items, 0));
    }
}
