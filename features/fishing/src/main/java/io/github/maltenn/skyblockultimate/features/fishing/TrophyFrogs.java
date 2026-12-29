package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips.MenuLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.fishing.FrogCatalog.Frog;
import io.github.maltenn.skyblockultimate.features.fishing.TrophyCollection.Rank;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.stream.Collectors;

/** Read-only trophy frog collection, first-catch alerts and missing tiers. */
@RegisterFeature(id = "fishing.trophy_frogs")
public final class TrophyFrogs implements Feature {
    static final Id TRACKER = Id.of("trophy_frogs");
    private static final String PREFIX = "fishing.trophy_frogs.";
    private static final String UNSEEN = ".unseen";
    private static final String DOUBLED = ".doubled";
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> NEW_FROG_ALERT = Setting.toggle(PREFIX + "new_frog_alert", true);
    public static final Setting<Boolean> NEW_TIER_ALERT = Setting.toggle(PREFIX + "new_tier_alert", false);
    public static final Setting<Boolean> ITEM_FALLBACK = Setting.toggle(PREFIX + "item_fallback", true);
    public static final Setting<Boolean> MENU_PANEL = Setting.toggle(PREFIX + "menu_panel", true);
    public static final Setting<Long> ROWS = Setting.wholeNumber(PREFIX + "rows", 3, 1, 6);
    public static final Setting<String> CATCH_LINE = Setting.choice(PREFIX + "catch_line", "count", "count", "off", "compact", "silver");

    public static final Setting<Boolean> LOTUS_TOOLTIP = Setting.toggle(PREFIX + "lotus_tooltip", true);

    static final ValueKey<Long> HELD_LOTUS = ValueKey.of("trophy_frog.held_lotus", Long.class);
    static final ValueKey<Long> CELLS = ValueKey.of("trophy_frog.cells", Long.class);
    static final ValueKey<Long> FOUND = ValueKey.of("trophy_frog.found", Long.class);
    static final ValueKey<Long> TOTAL = ValueKey.of("trophy_frog.total", Long.class);
    static final ValueKey<Long> SESSION_NEW = ValueKey.of("trophy_frog.session_new", Long.class);
    static final ValueKey<Long> SYNCED_MINUTES = ValueKey.of("trophy_frog.synced_minutes", Long.class);
    static final ValueKey<String> MISSING = ValueKey.of("trophy_frog.missing", String.class);
    static final ValueKey<String> LAST_NEW = ValueKey.of("trophy_frog.last_new", String.class);
    static final ValueKey<String> TIER_MASKS = ValueKey.of("trophy_frog.tier_masks", String.class);
    static final ValueKey<String> PITY = ValueKey.of("trophy_frog.pity", String.class);
    static final ValueKey<Long> PITY_LEFT = ValueKey.of("trophy_frog.pity_left", Long.class);
    static final ValueKey<Boolean> RECENT = ValueKey.of("trophy_frog.recent", Boolean.class);
    static final ValueKey<Boolean> SYNCED = ValueKey.of("trophy_frog.synced", Boolean.class);
    static final ValueKey<Boolean> HUD_ENABLED = ValueKey.of("trophy_frog.hud_enabled", Boolean.class);

    private ValuePublisher<Long> cells;
    private ValuePublisher<Long> heldLotus;
    private ValuePublisher<Long> found;
    private ValuePublisher<Long> total;
    private ValuePublisher<Long> sessionNew;
    private ValuePublisher<Long> syncedMinutes;
    private ValuePublisher<String> missing;
    private ValuePublisher<String> lastNew;
    private ValuePublisher<String> tierMasks;
    private ValuePublisher<String> pity;
    private ValuePublisher<Long> pityLeft;
    private ValuePublisher<Boolean> recent;
    private ValuePublisher<Boolean> synced;
    private ValuePublisher<Boolean> hudEnabled;
    private final FrogMenus menus = new FrogMenus();
    private final Set<String> unknown = new HashSet<>();
    private final FrogBook book = new FrogBook();
    private FrogDedupe dedupe;
    private final Map<String, Long> pending = new HashMap<>();
    /** By frog: the lines on screen whose catch is not in the book yet, in order. */
    private final Map<String, List<TrophyTier>> ahead = new HashMap<>();
    private Values values;
    private Tracker tracker;
    private Prices prices;
    private Settings settings;
    private Alerts alerts;
    private InstantSource clock;
    private Triggers triggers;
    /** What stands under each frog in the game's list, until a count changes. */
    private final Map<MenuItem, List<MenuLine>> pityLines = new HashMap<>();
    private boolean readThisOpen;
    private boolean firedThisOpen;
    private long recentUntil;

    @Override
    public void activate(FeatureContext context) {
        FishingActivity.READING.join(context);
        values = context.service(Values.class);
        tracker = context.service(Trackers.class).tracker(TRACKER);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        prices = context.service(Prices.class);
        heldLotus = context.own(values.publish(HELD_LOTUS));
        cells = context.own(values.publish(CELLS));
        found = context.own(values.publish(FOUND));
        total = context.own(values.publish(TOTAL));
        sessionNew = context.own(values.publish(SESSION_NEW));
        syncedMinutes = context.own(values.publish(SYNCED_MINUTES));
        missing = context.own(values.publish(MISSING));
        lastNew = context.own(values.publish(LAST_NEW));
        tierMasks = context.own(values.publish(TIER_MASKS));
        pity = context.own(values.publish(PITY));
        pityLeft = context.own(values.publish(PITY_LEFT));
        recent = context.own(values.publish(RECENT));
        synced = context.own(values.publish(SYNCED));
        hudEnabled = context.own(values.publish(HUD_ENABLED));

        settings.get(NEW_FROG_ALERT);
        settings.get(NEW_TIER_ALERT);
        settings.get(ITEM_FALLBACK);
        settings.get(CATCH_LINE);
        settings.get(MENU_PANEL);
        hudEnabled.set(settings.get(HUD));
        context.own(settings.onChange(HUD, ignored -> hudEnabled.set(settings.get(HUD))));
        context.own(settings.onChange(ROWS, ignored -> publish()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> restore()));
        restore();
        context.on(MenuChanged.class, this::menu);
        context.on(InventorySnapshot.class, this::inventory);
        Id owner = context.featureId();
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(owner, FrogPatterns.CATCH, match -> line(match, false)));
        context.own(chat.on(owner, FrogPatterns.DISCOVERY, match -> line(match, true)));
        context.own(context.service(ChatFilter.class).add(owner, this::filter));
        context.own(context.service(MenuPanels.class).add(owner, contents ->
                settings.get(MENU_PANEL) && contents.menu().filter(menus::relevant).isPresent()
                        ? FrogMenus.panel(book) : Element.EMPTY));
        settings.get(LOTUS_TOOLTIP);
        context.own(context.service(Tooltips.class).addWithShift(owner, (item, shift) ->
                settings.get(LOTUS_TOOLTIP) ? tooltip(item, shift) : List.of()));
        context.own(context.service(Tooltips.class).addMenu(owner, (menu, item) ->
                FrogMenus.titled(menu) ? pityLines.computeIfAbsent(item, this::pityLines) : List.of()));
        context.own(context.service(Hud.class).add(widget()));
        context.scheduler().every(20, this::freshness);
    }

    private void restore() {
        readThisOpen = firedThisOpen = false;
        pending.clear();
        dedupe = new FrogDedupe();
        recentUntil = 0;
        lastNew.clear();
        ahead.clear();
        // Counts from before the mod kept which tiers it knows only from the bag: any of them may be one.
        boolean unknownSource = tracker.label("unseen").isEmpty();
        for (Frog frog : FrogCatalog.all()) {
            var row = new EnumMap<TrophyTier, Long>(TrophyTier.class);
            for (var tier : TrophyTier.values()) row.put(tier, Math.round(tracker.total(tier.counter(frog.key()))));
            book.sync(frog.key(), row);
            book.unseen(frog.key(), Math.round(tracker.total(frog.key() + UNSEEN)));
            book.doubled(frog.key(), Math.round(tracker.total(frog.key() + DOUBLED)));
            if (unknownSource) unseen(frog.key(), Integer.bitCount(book.mask(frog.key())));
        }
        if (unknownSource) tracker.setLabel("unseen", "v1");
        publish();
    }

    // GameCapture queues the fact first, but the display filter runs before the next tick
    // drains that queue. Predict only the display count. ChatPatterns owns every real catch.
    private Decision filter(String line) {
        var pattern = FrogPatterns.CATCH;
        if (!line.contains(pattern.anchor().orElse(""))) return Decision.KEEP;
        var match = pattern.compiled().matcher(line);
        if (!match.matches()) return Decision.KEEP;
        var frog = FrogCatalog.byName(match.group("frog"));
        if (frog.isEmpty()) return Decision.KEEP;
        String key = frog.get().key();
        TrophyTier tier = TrophyTier.parse(match.group("tier"));
        String cell = tier.counter(key);
        long after = book.count(key, tier) + pending.merge(cell, count(match.group("count")), Long::sum);
        boolean counted = dedupe.alreadyCounted(cell, clock.millis());
        if (counted) after--;
        var lines = ahead.computeIfAbsent(key, k -> new ArrayList<>());
        lines.add(tier);
        int coming = lines.size() - (counted ? 1 : 0);
        String sure = TrophyPity.both(t -> lines.contains(t) ? 0 : Math.max(0, book.left(frog.get(), t) - coming));
        return TrophyLine.decide(settings.get(CATCH_LINE), line, tier, after, after == 1,
                TrophyLine.tiers(frog.get().name(), t -> book.count(key, t), tier, after)
                        + (sure.isEmpty() ? "" : "\n" + sure + " catches"));
    }

    private List<MenuLine> pityLines(MenuItem item) {
        if (item.lore().isEmpty()) return List.of();
        return FrogCatalog.byName(item.name()).map(frog -> TrophyPity.under(item.lore().size(),
                TrophyPity.both(tier -> book.left(frog, tier)))).orElse(List.of());
    }

    private void line(TextMatch match, boolean discovery) {
        String name = match.group(discovery ? "name" : "frog");
        var known = FrogCatalog.byName(name);
        if (known.isEmpty()) {
            if (discovery && TrophyCatalog.byName(name).isPresent()) return;
            if (unknown.add(name)) System.getLogger(getClass().getName()).log(System.Logger.Level.WARNING,
                    "Unknown trophy frog: " + name);
            return;
        }
        Frog frog = known.get();
        TrophyTier tier = TrophyTier.parse(match.group("tier"));
        String key = frog.key();
        long now = clock.millis();
        recentUntil = now + 600_000;
        recent.set(true);
        if (discovery) {
            if (!dedupe.discovery(key, tier, now)) return;
        } else {
            long caught = count(match.group("count"));
            pending.computeIfPresent(tier.counter(key), (counter, n) -> n <= caught ? null : n - caught);
            var lines = ahead.get(key);
            if (lines != null) lines.remove(tier);
            boolean fresh = dedupe.catchLine(key, tier, now);
            // "Reality Hopper BRONZE x2!" (Feesh) is two catches in one line. An earlier discovery
            // line or item stands for only one of them.
            if (caught > 1) {
                book.doubled(key, book.doubled(key) + caught - 1);
                tracker.replace(key + DOUBLED, book.doubled(key));
            }
            for (long i = 1; i < caught; i++) record(frog, tier, book.caught(key, tier), "chat");
            if (!fresh) return;
        }
        record(frog, tier, book.caught(key, tier), discovery ? "discovery" : "chat");
    }

    private static long count(String suffix) {
        return suffix == null ? 1 : Math.max(1, Long.parseLong(suffix));
    }

    /** Every caught tier is already in the collection, so a frog in the bag is only worth its Lotus. */
    private List<TooltipLine> tooltip(SkyblockItem item, boolean shift) {
        var variant = FrogCatalog.byItemId(item.id()).orElse(null);
        if (variant == null) return List.of();
        long lotus = (long) variant.frog().lotus(variant.tier()) * (shift ? item.count() : 1);
        var price = prices.valuation() == Valuation.NPC ? prices.worthOf("LOTUS") : prices.bazaarSell("LOTUS");
        var coins = price.isPresent() ? OptionalDouble.of(price.getAsDouble() * lotus) : OptionalDouble.empty();
        return List.of(new TooltipLine("Ribery: " + lotus + " Lotus" + TrophyInventory.estimate(coins, 1),
                TooltipLine.GRAY));
    }

    private void held(InventorySnapshot snapshot) {
        long lotus = 0;
        for (int slot = 0; slot < 36; slot++) {
            var item = snapshot.slots().get(slot);
            var variant = item == null ? null : FrogCatalog.byItemId(item.id()).orElse(null);
            if (variant != null) lotus += (long) variant.frog().lotus(variant.tier()) * item.count();
        }
        heldLotus.set(lotus);
    }

    private void inventory(InventorySnapshot snapshot) {
        held(snapshot);
        // After a switch the new profile's items arrive before its id, while the tracker still holds the old
        // profile. The inventory is sent again once the id is known.
        if (!settings.get(ITEM_FALLBACK) || values.get(SkyblockValues.PROFILE_ID).isEmpty()) return;
        for (int slot = 0; slot < 36; slot++) {
            var item = snapshot.slots().get(slot);
            var variant = item == null ? null : FrogCatalog.byItemId(item.id()).orElse(null);
            if (variant == null) continue;
            String key = variant.frog().key();
            boolean first = book.mask(key) == 0;
            if (book.found(key, variant.tier())) {
                dedupe.itemFound(key, variant.tier(), clock.millis());
                unseen(key, book.unseen(key) + 1);
                record(variant.frog(), variant.tier(), new FrogBook.Catch(true, first, 1), "item");
            }
        }
    }

    private void unseen(String key, long items) {
        if (items == book.unseen(key)) return;
        book.unseen(key, items);
        tracker.replace(key + UNSEEN, items);
    }

    private void record(Frog frog, TrophyTier tier, FrogBook.Catch result, String source) {
        tracker.add(tier.counter(frog.key()), 1);
        tracker.add("total", 1);
        if (result.newTier()) {
            tracker.add("new_cells", 1);
            lastNew.set(frog.name() + " " + tier);
        }
        publish();
        if ((result.newFrog() || tier == TrophyTier.DIAMOND) && settings.get(NEW_FROG_ALERT)) {
            alerts.notice("SILVER_TROPHY_FROG_SACK|minecraft:slime_ball",
                    result.newFrog() ? "New frog: " + frog.name() : frog.name() + " " + tier, 3);
            alerts.sound(Alerts.Sound.RARE);
        }
        if (!result.newTier()) {
            triggers.fire(Id.of("trophy_frog.duplicate"), Map.of("frog", frog.name(), "tier", tier.name(),
                    "count", result.countAfter()));
            return;
        }
        if (!result.newFrog() && settings.get(NEW_TIER_ALERT)) {
            alerts.chat("New tier: " + frog.name() + " " + tier + " (" + book.cells() + "/48)");
        }
        triggers.fire(Id.of("trophy_frog.new_tier"), Map.of("frog", frog.name(), "tier", tier.name(),
                "cells", book.cells(), "new_frog", result.newFrog(), "source", source));
        checkComplete();
    }

    private void checkComplete() {
        if (book.cells() != 48 || tracker.label("completed").isPresent()) return;
        tracker.setLabel("completed", "yes");
        triggers.fire(Id.of("trophy_frog.complete"), Map.of());
        alerts.sound(Alerts.Sound.LEVEL_UP);
    }

    private void menu(MenuChanged change) {
        if (change.opened() || change.menu().isEmpty()) readThisOpen = firedThisOpen = false;
        if (change.menu().isEmpty()) {
            pityLines.clear();
            return;
        }
        var rows = menus.read(change.menu().get());
        if (rows.isEmpty()) return;
        int changed = 0;
        for (var entry : rows.entrySet()) {
            String key = entry.getKey();
            unseen(key, 0);
            if (!book.sync(key, entry.getValue())) continue;
            changed++;
            entry.getValue().forEach((tier, n) -> tracker.replace(tier.counter(key), n));
        }
        if (changed > 0) tracker.replace("total", book.total());
        if (!readThisOpen) {
            tracker.setLabel("synced_at", Long.toString(clock.millis()));
            readThisOpen = true;
        }
        publish();
        if (changed > 0 && !firedThisOpen) {
            firedThisOpen = true;
            triggers.fire(Id.of("trophy_frog.synced"), Map.of("changed", changed));
        }
        if (changed > 0) checkComplete();
    }

    private void freshness() {
        sessionNew.set(Math.round(tracker.session("new_cells")));
        recent.set(clock.millis() < recentUntil);
        var stamp = tracker.label("synced_at").flatMap(SavedNumbers::whole);
        synced.set(stamp.isPresent());
        if (stamp.isEmpty()) syncedMinutes.clear();
        else syncedMinutes.set(Math.max(0, clock.millis() - stamp.get()) / 60_000);
    }

    private void publish() {
        cells.set(book.cells());
        found.set(book.frogsFound());
        total.set(Math.round(tracker.total("total")));
        missing.set(book.missing(settings.get(ROWS).intValue()).stream().map(Frog::name)
                .collect(Collectors.joining(" · ")));
        StringBuilder masks = new StringBuilder();
        for (Frog frog : FrogCatalog.all()) masks.append(Integer.toHexString(book.mask(frog.key())));
        tierMasks.set(masks.toString());
        pityLines.clear();
        var closest = book.pity();
        if (closest.isPresent()) {
            pity.set(closest.get().display());
            pityLeft.set(closest.get().left());
        } else {
            pity.clear();
            pityLeft.clear();
        }
        freshness();
    }

    private static boolean happening(ValueReader v) {
        String island = v.get(SkyblockValues.ISLAND).map(Islands::id).orElse("");
        return v.get(HUD_ENABLED).orElse(true) && v.get(FishingTracker.ACTIVE).orElse(false)
                // Feesh TrophyCatchPublisher.kt reads frog catches on Lotus Atoll (mode lotus_atoll).
                && (island.equals("lotus_atoll") || island.equals("galatea") || island.equals("torrhus_canyon")
                        || v.get(RECENT).orElse(false));
    }

    private static HudWidget widget() {
        return HudWidget.builder("fishing.trophy_frogs").hiddenByDefault().name("hud.fishing.trophy_frogs")
                .placement(new Placement(new Placement.Target.Widget(Id.of("fishing.species")),
                        Anchor.BOTTOM_RIGHT, Anchor.TOP_RIGHT, 0, 4, 1f))
                .show(Show.WHEN_ACTIVE).happening(TrophyFrogs::happening)
                .content(TrophyFrogs::content).activity(CELLS, LAST_NEW)
                .preview(SkyblockValues.ISLAND, "galatea").preview(FishingTracker.ACTIVE, true)
                .preview(HUD_ENABLED, true).preview(CELLS, 19L).preview(FOUND, 7L)
                .preview(MISSING, "Common Frog · Leap Frog · Bullfrog").preview(SYNCED, true).preview(HELD_LOTUS, 96L)
                .preview(PITY, "Cave Frog Gold within 12")
                .preview(LAST_NEW, "Cave Frog GOLD").build();
    }

    static Element content(ValueReader v) {
        if (!happening(v)) return Element.EMPTY;
        List<Element> rows = new ArrayList<>();
        long count = v.get(CELLS).orElse(0L);
        rows.add(Ui.meter(count / 48f));
        rows.add(Ui.row("Frogs found", v.get(FOUND).orElse(0L) + "/12"));
        String masks = v.get(TIER_MASKS).orElse("");
        String names = v.get(MISSING).orElse("");
        for (String name : names.split(" · ")) {
            FrogCatalog.byName(name).ifPresent(frog -> {
                int i = FrogCatalog.all().indexOf(frog);
                rows.add(TrophyMenus.row(name, i < masks.length() ? Character.digit(masks.charAt(i), 16) : 0, Rank.NONE));
            });
        }
        // One place to go next. The other rows say what is missing.
        FrogCatalog.byName(names.split(" · ")[0]).ifPresent(frog -> rows.add(Ui.hint("Catch: " + FrogGuide.how(frog))));
        v.get(PITY).ifPresent(text -> rows.add(Ui.row("Next pity", text)));
        v.get(LAST_NEW).ifPresent(text -> rows.add(Ui.row("Last new", VolcanoCard.tierWords(text))));
        long lotus = v.get(HELD_LOTUS).orElse(0L);
        if (lotus > 0) rows.add(Ui.row("In your bag", lotus + " Lotus"));
        if (!v.get(SYNCED).orElse(false)) rows.add(Ui.hint("Open the frog collection to sync"));
        return Ui.card(Ui.header("Trophy Frogs", Ui.value(count + "/48 tiers")), rows);
    }
}
