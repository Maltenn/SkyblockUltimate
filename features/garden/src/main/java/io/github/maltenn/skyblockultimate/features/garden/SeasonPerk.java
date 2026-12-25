package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.Instant;
import java.time.InstantSource;
import java.util.*;

/**
 * What the player's own Atmospheric Filter does this season and when that changes. The perks come from the
 * lore of the item in the Accessory Bag or inventory, so nothing shows to players without one, and an
 * upgraded filter shows its own numbers. Runs on every island because the bag is opened anywhere.
 */
@RegisterFeature(id = "garden.season_perk")
public final class SeasonPerk implements Feature {
    public static final Setting<Boolean> ALERT = Setting.toggle("garden.season_perk.alert", true);
    static final ValueKey<String> PERK = ValueKey.of("garden.season_perk", String.class);
    static final ValueKey<String> SEASON = ValueKey.of("garden.season", String.class);
    static final ValueKey<Long> LEFT = ValueKey.of("garden.season_left", Long.class);
    private static final Id CHANGED = Id.of("garden.season_changed");
    private static final String ITEM = "ATMOSPHERIC_FILTER";
    private static final String LABEL = "perks";
    static final List<String> SEASONS = List.of("Spring", "Summer", "Autumn", "Winter");

    private Values values;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource clock;
    private InventoryQuery inventory;
    private Tracker tracker;
    private ValuePublisher<String> perk;
    private ValuePublisher<String> season;
    private ValuePublisher<Long> left;
    private Map<String, String> perks = Map.of();
    /** Bag pages seen in this visit that do not hold the filter. */
    private final Set<String> without = new HashSet<>();
    private String shown;

    @Override
    public void activate(FeatureContext ctx) {
        values = ctx.service(Values.class);
        settings = ctx.service(Settings.class);
        alerts = ctx.service(Alerts.class);
        triggers = ctx.service(Triggers.class);
        clock = ctx.service(InstantSource.class);
        inventory = ctx.service(InventoryQuery.class);
        tracker = ctx.service(Trackers.class).tracker(Id.of("garden_season"));
        perk = ctx.own(values.publish(PERK));
        season = ctx.own(values.publish(SEASON));
        left = ctx.own(values.publish(LEFT));
        load();
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, id -> load()));
        ctx.on(MenuChanged.class, event -> event.menu().ifPresentOrElse(this::menu, without::clear));
        ctx.service(SkyblockState.class).menu().ifPresent(this::menu);
        ctx.on(InventorySnapshot.class, event -> event.slots().values().stream()
                .filter(item -> item.id().equals(ITEM)).findFirst().ifPresent(item -> learn(read(item.lore()))));
        ctx.scheduler().every(20, this::update);
        update();
    }

    private void load() {
        perks = values.get(SkyblockValues.PROFILE_ID).isEmpty() ? Map.of()
                : tracker.label(LABEL).map(SeasonPerk::decode).orElse(Map.of());
        without.clear();
        shown = null;
        update();
    }

    private void menu(Menu menu) {
        // Elsewhere, such as the Auction House, the filter belongs to somebody else.
        if (!menu.type().equals("accessory_bag") || menu.items().isEmpty()) return;
        for (MenuItem item : menu.items()) {
            if (item.skyblockId().filter(ITEM::equals).isEmpty()) continue;
            without.clear();
            learn(read(item.lore()));
            return;
        }
        String[] page = menu.titleDetail().orElse("1/1").split("/");
        without.add(page[0].strip());
        if (perks.isEmpty() || !page[page.length - 1].strip().equals(Integer.toString(without.size()))
                || inventory.contains(item -> item.id().equals(ITEM))) return;
        perks = Map.of(); // sold or put away
        if (values.get(SkyblockValues.PROFILE_ID).isPresent()) tracker.removeLabel(LABEL);
        update();
    }

    private void learn(Map<String, String> read) {
        if (read.size() != SEASONS.size() || read.equals(perks)) return;
        perks = read;
        if (values.get(SkyblockValues.PROFILE_ID).isPresent()) tracker.setLabel(LABEL, encode(read));
        update();
    }

    static Map<String, String> read(List<String> lore) {
        Map<String, String> found = new LinkedHashMap<>();
        String current = null;
        for (String line : lore) {
            var head = GardenPatterns.FILTER_SEASON.compiled().matcher(line.strip());
            if (head.matches()) {
                current = head.group("season");
                continue;
            }
            // Stat icons are Hypixel's own glyphs, which our font does not have.
            String text = line.replaceAll("[^\\p{L}\\p{N}+%.,' -]", "").replaceAll(" +", " ").strip();
            var perk = GardenPatterns.FILTER_PERK.compiled().matcher(text);
            if (current != null && perk.matches()) found.putIfAbsent(current, perk.group("perk"));
            if (text.isEmpty()) current = null;
        }
        return found;
    }

    private static String encode(Map<String, String> perks) {
        return String.join("\n", SEASONS.stream().map(perks::get).toList());
    }

    static Map<String, String> decode(String text) {
        List<String> lines = text.lines().toList();
        if (lines.size() != SEASONS.size() || lines.stream().anyMatch(String::isBlank)) return Map.of();
        Map<String, String> perks = new LinkedHashMap<>();
        for (int i = 0; i < SEASONS.size(); i++) perks.put(SEASONS.get(i), lines.get(i));
        return perks;
    }

    static String season(Instant now) {
        return SEASONS.get(SkyblockCalendar.at(now).date().season().ordinal() / 3);
    }

    static Instant next(Instant now) {
        var time = SkyblockCalendar.at(now);
        int index = time.date().season().ordinal() / 3 + 1;
        var first = SkyblockDate.Season.values()[index % SEASONS.size() * 3];
        return SkyblockCalendar.startOf(time.year() + index / SEASONS.size(), new SkyblockDate(first, 1));
    }

    private void update() {
        if (perks.isEmpty()) {
            perk.clear();
            season.clear();
            left.clear();
            shown = null;
            return;
        }
        Instant now = clock.instant();
        String current = season(now);
        String text = perks.get(current);
        perk.set(text);
        season.set(current);
        left.set(next(now).getEpochSecond() - now.getEpochSecond());
        if (shown != null && !shown.equals(current)) {
            triggers.fire(CHANGED, Map.of("season", current, "perk", text));
            boolean garden = Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("garden");
            if (garden && settings.get(ALERT)) alerts.notice("minecraft:clock", current + " · " + text, 3);
        }
        shown = current;
    }
}
