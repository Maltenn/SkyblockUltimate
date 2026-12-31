package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.item.ItemTip;
import io.github.maltenn.skyblockultimate.api.item.MenuClick;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuItemPatterns;
import io.github.maltenn.skyblockultimate.api.item.MenuKeys;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.PetReading;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;

/**
 * The pets the player equips most, beside the Pets menu (Marc, 2026-12-30). One click on a row is one click on that pet in
 * the menu; for a pet on another page it is one click on the page button towards it. On by default, the one exception
 * among the features that click for the player (Marc, 2026-12-30; docs/research/hypixel-rules.md, section 5).
 */
@RegisterFeature(id = "items.frequent_pets", rating = RulesRating.GREY)
public final class FrequentPets implements Feature {
    private static final String ID = "items.frequent_pets";
    public static final Setting<Long> ROWS = Setting.wholeNumber(ID + ".rows", 5, 1, 14);

    /** Longer than any lag between a click and its chat line. */
    private static final long CLICK = 5_000;

    private record Clicked(PetUses.Pet pet, long at) {}

    private Settings settings;
    private Tracker tracker;
    private InstantSource clock;
    private MenuPanels panels;
    private PetUses uses = new PetUses();
    /** Null while the profile id is unknown, as for a moment after each warp. */
    private String profile;
    private Clicked clicked;
    /** The pet clicked in this opening of the menu. Its slot can be empty until the server answers: that pet is not gone. */
    private UUID taken;
    /** The pets of the page that was read last. */
    private Map<UUID, PetUses.Pet> shown = Map.of();
    private Map<Element, PanelPart> parts = Map.of();

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        clock = context.service(InstantSource.class);
        panels = context.service(MenuPanels.class);
        uses = new PetUses();
        profile = null;
        clicked = null;
        taken = null;
        shown = Map.of();
        parts = Map.of();
        Values values = context.service(Values.class);
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(this::identify)));
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::identify);
        var state = context.service(SkyblockState.class);
        context.on(MenuClick.class, click -> clicked(click, state.menu().orElse(null)));
        context.on(MenuChanged.class, change -> {
            // Every opening, also of the same page, begins without items.
            if (change.menu().map(menu -> menu.items().isEmpty()).orElse(true)) taken = null;
        });
        context.on(PetReading.class, this::equipped);
        context.own(panels.add(context.featureId(), this::panel, element -> Optional.ofNullable(parts.get(element))));
        context.own(settings.onChange(ROWS, ignored -> panels.refresh()));
    }

    private void identify(String id) {
        if (id.equals(profile)) return;
        PetUses stored = PetUses.load(tracker.label("pets").orElse(""));
        if (profile == null) stored.merge(uses, clock.millis());
        else clicked = null;
        profile = id;
        uses = stored;
        save();
        panels.refresh();
    }

    private void save() {
        if (profile == null) return;
        String text = uses.save();
        if (!text.equals(tracker.label("pets").orElse(""))) tracker.setLabel("pets", text);
    }

    private void clicked(MenuClick click, Menu menu) {
        if (click.button() != 0 || menu == null || !menu.type().equals("pets")) return;
        MenuItem item = menu.item(click.slot()).orElse(null);
        if (item != null && summons(item)) taken = uuid(item).orElse(taken);
        // A click that favorites, sorts or despawns is no use of a pet.
        clicked = item == null || !summons(item) ? null
                : uuid(item).map(shown::get).map(pet -> new Clicked(pet, clock.millis())).orElse(null);
    }

    /** The chat line proves that the click equipped it. Autopet says its own line and needs no list. */
    private void equipped(PetReading reading) {
        if (clicked == null || reading.dismissed()
                || !reading.equals(PetReading.identity(reading.name(), reading.level(), false))) return;
        long now = clock.millis();
        if (now - clicked.at <= CLICK && now >= clicked.at && clicked.pet.name().equals(reading.name())) {
            uses.used(clicked.pet, now);
            save();
            panels.refresh();
        }
        clicked = null;
    }

    private Element panel(MenuContents contents) {
        parts = Map.of();
        Menu menu = contents.menu().filter(open -> open.type().equals("pets")).orElse(null);
        if (menu == null || menu.items().isEmpty()) return Element.EMPTY;
        int page = page(menu);
        Map<UUID, MenuItem> here = read(menu, contents.items(), page);
        List<Element> rows = new ArrayList<>();
        var found = new IdentityHashMap<Element, PanelPart>();
        for (var pet : uses.top(clock.millis(), settings.get(ROWS).intValue(), here.keySet())) {
            MenuItem item = here.get(pet.uuid());
            boolean on = item != null && active(item);
            String where = on ? "Equipped" : item != null || page == 0 ? "" : "Page " + pet.page();
            // A search shows only some pets and says nothing about pages.
            if (item == null && (page == 0 || pet.page() == page)) continue;
            Element row = Ui.itemRow(pet.icon(), pet.name(), where, on ? Tone.SUCCESS : Tone.NEUTRAL);
            rows.add(row);
            press(menu, pet, item, page).ifPresent(part -> found.put(row, part));
        }
        parts = found;
        return rows.isEmpty() ? Element.EMPTY : Ui.card(Ui.header("Most used"), rows);
    }

    private static Optional<PanelPart> press(Menu menu, PetUses.Pet pet, MenuItem item, int page) {
        if (item != null) {
            return summons(item) ? Optional.of(PanelPart.press(tip(pet, "Click to equip"), item)) : Optional.empty();
        }
        var turn = PageKeys.slot(pet.page() > page ? MenuKeys.Key.NEXT_PAGE : MenuKeys.Key.PREVIOUS_PAGE, menu);
        if (turn.isEmpty()) return Optional.empty();
        return menu.item(turn.getAsInt()).map(button -> PanelPart.press(tip(pet, "Click to turn the page"), button));
    }

    private static ItemTip tip(PetUses.Pet pet, String action) {
        return new ItemTip(pet.icon(), "§f" + pet.name(), List.of("§e" + action));
    }

    /** Notes what this page shows, and returns its pets. */
    private Map<UUID, MenuItem> read(Menu menu, List<SkyblockItem> items, int page) {
        Map<UUID, MenuItem> here = new HashMap<>();
        for (MenuItem item : menu.items()) {
            if (name(item).isPresent()) uuid(item).ifPresent(uuid -> here.put(uuid, item));
        }
        // For a frame or two after a page turn the full items are still the other page's.
        Map<UUID, PetUses.Pet> known = new HashMap<>();
        for (SkyblockItem full : items) {
            UUID uuid = full.pet().flatMap(pet -> pet.uuid()).orElse(null);
            MenuItem item = uuid == null ? null : here.get(uuid);
            if (item == null) continue;
            var pet = PetUses.Pet.shown(uuid, full.iconId(), name(item).orElseThrow(), page,
                    PetItemPatterns.FAVORITE.compiled().matcher(item.name()).matches());
            known.put(uuid, pet);
            if (page > 0) uses.seen(pet, clock.millis());
        }
        shown = known;
        if (page > 0 && !here.isEmpty() && known.keySet().equals(here.keySet())) {
            var there = new HashSet<>(known.keySet());
            if (taken != null) there.add(taken);
            uses.page(page, there);
            save();
        }
        return here;
    }

    /** 0 for a search. */
    private static int page(Menu menu) {
        Matcher title = GeorgePatterns.PETS_PAGE.compiled().matcher(menu.title().strip());
        if (!title.matches()) return 0;
        String page = title.group("page") != null ? title.group("page") : title.group("tail");
        return page == null ? 1 : Integer.parseInt(page);
    }

    private static Optional<UUID> uuid(MenuItem item) {
        return item.pet().map(MenuItem.PetIdentity::uuid);
    }

    private static Optional<String> name(MenuItem item) {
        Matcher label = ExpSharePatterns.PET.compiled().matcher(item.name());
        return label.matches() ? Optional.of(label.group("name")) : Optional.empty();
    }

    private static boolean summons(MenuItem item) {
        return says(PetItemPatterns.SUMMON, item) && !active(item);
    }

    private static boolean active(MenuItem item) {
        Boolean flag = item.pet().map(MenuItem.PetIdentity::active).orElse(null);
        return Boolean.TRUE.equals(flag) || says(MenuItemPatterns.PET_ACTIVE, item);
    }

    private static boolean says(TextPattern pattern, MenuItem item) {
        Matcher line = pattern.compiled().matcher("");
        for (String text : item.lore()) {
            if (line.reset(text.strip()).matches()) return true;
        }
        return false;
    }
}
