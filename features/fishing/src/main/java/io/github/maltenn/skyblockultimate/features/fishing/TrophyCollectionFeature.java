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
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.item.Tooltips.MenuLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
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
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.fishing.TrophyCatalog.Fish;
import io.github.maltenn.skyblockultimate.features.fishing.TrophyCollection.Rank;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@RegisterFeature(id = "fishing.trophy_collection")
public final class TrophyCollectionFeature implements Feature {
    static final Id TRACKER = Id.of("trophy_collection");
    private static final String PREFIX = "fishing.trophy_collection.";
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    /** The one notice for a catch: a fish or tier never caught before, and every Diamond. */
    public static final Setting<Boolean> CATCH_ALERT = Setting.toggle(PREFIX + "catch_alert", true);
    public static final Setting<Boolean> GOLD_ALERT = Setting.toggle(PREFIX + "gold_alert", false).onlyIf(CATCH_ALERT);
    public static final Setting<Boolean> RANK_ALERT = Setting.toggle(PREFIX + "rank_alert", true);
    public static final Setting<Boolean> KEEP_BAIT = Setting.toggle(PREFIX + "keep_bait", true);
    public static final Setting<Boolean> SLOT_MARKS = Setting.toggle(PREFIX + "slot_marks", true);
    public static final Setting<Boolean> FILLET_TOOLTIP = Setting.toggle(PREFIX + "fillet_tooltip", true);
    public static final Setting<Boolean> MENU_PANEL = Setting.toggle(PREFIX + "menu_panel", true);
    public static final Setting<Long> ROWS = Setting.wholeNumber(PREFIX + "rows", 3, 1, 6);
    public static final Setting<Long> SELL_MARGIN = Setting.wholeNumber(PREFIX + "sell_margin", 20, 0, 500);
    public static final Setting<Long> STALE_HINT_DAYS = Setting.wholeNumber(PREFIX + "stale_hint_days", 7, 1, 60);
    public static final Setting<String> CATCH_LINE = Setting.choice(PREFIX + "catch_line", "count", "count", "off", "compact", "silver");
    public static final Setting<Boolean> ODGER = Setting.toggle(PREFIX + "odger", true);

    static final ValueKey<Long> CELLS = ValueKey.of("trophy.cells", Long.class);
    static final ValueKey<Long> FISH_FOUND = ValueKey.of("trophy.fish_found", Long.class);
    static final ValueKey<Long> TOTAL = ValueKey.of("trophy.total", Long.class);
    static final ValueKey<Long> SESSION_NEW = ValueKey.of("trophy.session_new", Long.class);
    static final ValueKey<Long> NEXT_PROGRESS = ValueKey.of("trophy.next_progress", Long.class);
    static final ValueKey<Long> NEXT_GOAL = ValueKey.of("trophy.next_goal", Long.class);
    static final ValueKey<Long> ODGER_PROGRESS = ValueKey.of("trophy.odger_progress", Long.class);
    static final ValueKey<Long> PITY_LEFT = ValueKey.of("trophy.pity_left", Long.class);
    static final ValueKey<String> PITY_FISH = ValueKey.of("trophy.pity_fish", String.class);
    static final ValueKey<Long> PITY_GOLD_LEFT = ValueKey.of("trophy.pity_gold_left", Long.class);
    static final ValueKey<Long> PITY_DIAMOND_LEFT = ValueKey.of("trophy.pity_diamond_left", Long.class);
    static final ValueKey<Long> DUPLICATES_HELD = ValueKey.of("trophy.duplicates_held", Long.class);
    static final ValueKey<Long> KEEP_HELD = ValueKey.of("trophy.keep_held", Long.class);
    static final ValueKey<Long> SELL_HELD = ValueKey.of("trophy.sell_held", Long.class);
    static final ValueKey<Long> FILLET_MAGMAFISH = ValueKey.of("trophy.fillet_magmafish", Long.class);
    static final ValueKey<Long> FILLET_COINS = ValueKey.of("trophy.fillet_coins", Long.class);
    static final ValueKey<Long> SYNCED_MINUTES = ValueKey.of("trophy.synced_minutes", Long.class);
    static final ValueKey<String> LAST_NEW = ValueKey.of("trophy.last_new", String.class);
    static final ValueKey<String> RANK = ValueKey.of("trophy.rank", String.class);
    static final ValueKey<String> NEXT_RANK = ValueKey.of("trophy.next_rank", String.class);
    static final ValueKey<String> NEXT_MISSING = ValueKey.of("trophy.next_missing", String.class);
    static final ValueKey<String> PITY = ValueKey.of("trophy.pity", String.class);
    static final ValueKey<String> ODGER_RANK = ValueKey.of("trophy.odger_rank", String.class);
    static final ValueKey<String> TIER_MASKS = ValueKey.of("trophy.tier_masks", String.class);
    static final ValueKey<Boolean> MISMATCH = ValueKey.of("trophy.mismatch", Boolean.class);
    static final ValueKey<Boolean> SYNCED = ValueKey.of("trophy.synced", Boolean.class);
    static final ValueKey<Boolean> STALE = ValueKey.of("trophy.stale", Boolean.class);
    static final ValueKey<Boolean> HUD_ENABLED = ValueKey.of("trophy.hud_enabled", Boolean.class);

    private ValuePublisher<Long> cells;
    private ValuePublisher<Long> fishFound;
    private ValuePublisher<Long> total;
    private ValuePublisher<Long> sessionNew;
    private ValuePublisher<Long> nextProgress;
    private ValuePublisher<Long> nextGoal;
    private ValuePublisher<Long> odgerProgress;
    private ValuePublisher<Long> pityLeft;
    private ValuePublisher<String> pityFish;
    private ValuePublisher<Long> pityGoldLeft;
    private ValuePublisher<Long> pityDiamondLeft;
    private ValuePublisher<Long> duplicatesHeld;
    private ValuePublisher<Long> keepHeld;
    private ValuePublisher<Long> sellHeld;
    private ValuePublisher<Long> filletMagmafish;
    private ValuePublisher<Long> filletCoins;
    private ValuePublisher<Long> syncedMinutes;
    private ValuePublisher<String> lastNew;
    private ValuePublisher<String> rank;
    private ValuePublisher<String> nextRank;
    private ValuePublisher<String> nextMissing;
    private ValuePublisher<String> pity;
    private ValuePublisher<String> odgerRank;
    private ValuePublisher<String> tierMasks;
    private ValuePublisher<Boolean> mismatch;
    private ValuePublisher<Boolean> synced;
    private ValuePublisher<Boolean> stale;
    private ValuePublisher<Boolean> hudEnabled;
    private final Set<String> unknown = new HashSet<>();
    private final TrophyCollection book = new TrophyCollection();
    private Tracker tracker;
    private Tracker legacy;
    private Settings settings;
    private Alerts alerts;
    private InstantSource clock;
    private Triggers triggers;
    private TrophyInventory inventory;
    private TrophyInventory.Totals held;
    private final TrophyMenus menus = new TrophyMenus();
    private TrophyMenus.Progress comparison;
    private boolean readThisOpen;
    private boolean firedThisOpen;
    /** How the time since the last Gold and Diamond is kept; another value in the save means it is worked out again. */
    private static final String SINCE = "v2";
    private final Map<String, Long> pending = new HashMap<>();
    /** By fish: the lines on screen whose catch is not in the book yet, in order. */
    private final Map<String, List<TrophyTier>> ahead = new HashMap<>();
    /** What stands under each fish in Odger's list, until a count changes. */
    private final Map<MenuItem, List<MenuLine>> pityLines = new HashMap<>();

    @Override
    public void activate(FeatureContext context) {
        FishingActivity.READING.join(context);
        context.own(menus::clear);
        var values = context.service(Values.class);
        tracker = context.service(Trackers.class).tracker(TRACKER);
        legacy = context.service(Trackers.class).tracker(FishingTracker.TROPHY_TRACKER);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        inventory = new TrophyInventory(context.service(Prices.class), book);
        cells = context.own(values.publish(CELLS));
        fishFound = context.own(values.publish(FISH_FOUND));
        total = context.own(values.publish(TOTAL));
        sessionNew = context.own(values.publish(SESSION_NEW));
        nextProgress = context.own(values.publish(NEXT_PROGRESS));
        nextGoal = context.own(values.publish(NEXT_GOAL));
        odgerProgress = context.own(values.publish(ODGER_PROGRESS));
        pityLeft = context.own(values.publish(PITY_LEFT));
        pityFish = context.own(values.publish(PITY_FISH));
        pityGoldLeft = context.own(values.publish(PITY_GOLD_LEFT));
        pityDiamondLeft = context.own(values.publish(PITY_DIAMOND_LEFT));
        duplicatesHeld = context.own(values.publish(DUPLICATES_HELD));
        keepHeld = context.own(values.publish(KEEP_HELD));
        sellHeld = context.own(values.publish(SELL_HELD));
        filletMagmafish = context.own(values.publish(FILLET_MAGMAFISH));
        filletCoins = context.own(values.publish(FILLET_COINS));
        syncedMinutes = context.own(values.publish(SYNCED_MINUTES));
        lastNew = context.own(values.publish(LAST_NEW));
        rank = context.own(values.publish(RANK));
        nextRank = context.own(values.publish(NEXT_RANK));
        nextMissing = context.own(values.publish(NEXT_MISSING));
        pity = context.own(values.publish(PITY));
        odgerRank = context.own(values.publish(ODGER_RANK));
        tierMasks = context.own(values.publish(TIER_MASKS));
        mismatch = context.own(values.publish(MISMATCH));
        synced = context.own(values.publish(SYNCED));
        stale = context.own(values.publish(STALE));
        hudEnabled = context.own(values.publish(HUD_ENABLED));

        settings.get(CATCH_ALERT);
        settings.get(GOLD_ALERT);
        settings.get(RANK_ALERT);
        settings.get(CATCH_LINE);
        settings.get(SLOT_MARKS);
        settings.get(FILLET_TOOLTIP);
        settings.get(MENU_PANEL);
        hudEnabled.set(settings.get(HUD));
        context.own(settings.onChange(HUD, ignored -> hudEnabled.set(settings.get(HUD))));
        context.own(settings.onChange(ROWS, ignored -> publish()));
        context.own(settings.onChange(STALE_HINT_DAYS, ignored -> freshness()));
        context.own(settings.onChange(KEEP_BAIT, ignored -> evaluate()));
        context.own(settings.onChange(SELL_MARGIN, ignored -> evaluate()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> restore()));
        restore();
        context.on(MenuChanged.class, this::menu);
        context.on(InventorySnapshot.class, snapshot -> {
            inventory.inventory(snapshot);
            evaluate();
        });
        context.on(PricesUpdated.class, ignored -> evaluate());
        Id owner = context.featureId();
        context.own(context.service(ChatPatterns.class).on(owner, FishingTracker.TROPHY, this::caught));
        context.own(context.service(ChatFilter.class).add(owner, this::filter));
        context.own(context.service(Tooltips.class).addWithShift(owner, (item, shift) ->
                settings.get(FILLET_TOOLTIP) ? inventory.tooltip(item, shift) : List.of()));
        context.own(context.service(SlotOverlays.class).add(owner, (item, menu) ->
                settings.get(SLOT_MARKS) && menu.isPresent() && menus.relevant(menu.get())
                        ? inventory.mark(item) : Optional.empty()));
        context.own(context.service(MenuPanels.class).add(owner, contents ->
                settings.get(MENU_PANEL) && contents.menu().isPresent() && menus.relevant(contents.menu().get())
                        ? TrophyMenus.panel(book, held, settings.get(ROWS).intValue(), comparison)
                        : Element.EMPTY));
        context.own(context.service(Tooltips.class).addMenu(owner, (menu, item) ->
                menus.list(menu) ? pityLines.computeIfAbsent(item, this::pityLines) : List.of()));
        context.own(context.service(Hud.class).add(widget()));
        var odger = new OdgerMark(context, values, clock);
        context.scheduler().every(20, () -> odger.update(settings.get(ODGER), held == null ? 0 : held.fillet()));
        context.scheduler().every(1200, this::freshness);
        // Generic session resets have no event.
        context.scheduler().every(20, () -> sessionNew.set(Math.round(tracker.session("new_cells"))));
    }

    private void restore() {
        comparison = null;
        odgerProgress.clear();
        odgerRank.clear();
        readThisOpen = firedThisOpen = false;
        pending.clear();
        ahead.clear();
        lastNew.clear();
        inventory.inventory(new InventorySnapshot(Map.of()));
        boolean seed = tracker.label("seeded").isEmpty();
        // Counts from before the mod kept the time since the last Gold and Diamond, or counted it too high (v1).
        boolean unknownSince = !tracker.label("since").equals(Optional.of(SINCE));
        long sum = 0;
        for (Fish fish : TrophyCatalog.all()) {
            var row = new EnumMap<TrophyTier, Long>(TrophyTier.class);
            for (TrophyTier tier : TrophyTier.values()) {
                String counter = tier.counter(fish.key());
                long count = Math.round(tracker.total(counter));
                if (seed) {
                    long old = Math.round(legacy.total(tier.counter(fish.legacyKey())));
                    if (!fish.legacyKey().equals(fish.key())) old += Math.round(legacy.total(counter));
                    if (old > 0) {
                        count = old;
                        tracker.replace(counter, count);
                    }
                }
                known(counter, count);
                row.put(tier, count);
                sum += count;
            }
            book.load(fish.key(), row);
            for (TrophyTier tier : TrophyPity.TIERS) {
                // Never caught: every catch counts. Caught at a time nobody knows: 0 is the most we can be sure of.
                boolean owned = book.has(fish.key(), tier);
                if (unknownSince) book.since(fish.key(), tier, owned ? 0 : book.total(fish.key()));
                else book.since(fish.key(), tier, Math.round(tracker.total(tier.since(fish.key()))));
                book.fresh(fish.key(), tier, unknownSince ? owned : tracker.total(tier.fresh(fish.key())) > 0);
            }
            if (unknownSince) keepSince(fish.key());
        }
        if (unknownSince) tracker.setLabel("since", SINCE);
        if (seed) {
            tracker.replace("total", sum);
            tracker.setLabel("seeded", "v1");
        }
        publish();
    }

    private void keepSince(String key) {
        for (TrophyTier tier : TrophyPity.TIERS) {
            long since = book.since(key, tier);
            if (since != Math.round(tracker.total(tier.since(key)))) tracker.replace(tier.since(key), since);
            boolean fresh = book.fresh(key, tier);
            if (fresh != tracker.total(tier.fresh(key)) > 0) tracker.replace(tier.fresh(key), fresh ? 1 : 0);
        }
    }

    /** The fishing panel calls a tier new while its own count is zero, so tell it what Odger showed. */
    private void known(String counter, long count) {
        if (count > 0 && legacy.total(counter) == 0) legacy.replace(counter, count);
    }

    // GameCapture queues the fact first, but the display filter runs before the next tick
    // drains that queue. Predict only the display count. ChatPatterns owns every real catch.
    private Decision filter(String line) {
        var pattern = FishingTracker.TROPHY;
        if (!line.contains(pattern.anchor().orElse(""))) return Decision.KEEP;
        var match = pattern.compiled().matcher(line);
        if (!match.matches()) return Decision.KEEP;
        var fish = TrophyCatalog.byName(match.group("fish"));
        if (fish.isEmpty()) return Decision.KEEP;
        String key = fish.get().key();
        TrophyTier tier = TrophyTier.parse(match.group("tier"));
        long count = match.group("count") == null ? 1 : Math.max(1, Long.parseLong(match.group("count")));
        long after = book.count(key, tier) + pending.merge(tier.counter(key), count, Long::sum);
        ahead.computeIfAbsent(key, k -> new ArrayList<>()).add(tier);
        boolean fresh = after == count;
        Fish kind = fish.get();
        return TrophyLine.decide(settings.get(CATCH_LINE), line, tier, after, fresh,
                TrophyLine.tiers(kind.name(), t -> book.count(key, t), tier, after)
                        + "\nFillet: " + kind.fillet().get(tier.ordinal()) + " Magmafish\n" + kind.how() + pityAfter(key));
    }

    /** What is left after the line on screen, whose catch is not in the book yet. */
    private String pityAfter(String key) {
        var lines = ahead.getOrDefault(key, List.of());
        String both = TrophyPity.both(tier -> {
            int last = lines.lastIndexOf(tier);
            long since = last < 0 ? book.since(key, tier) + lines.size() : lines.size() - 1 - last;
            return TrophyPity.left(TrophyCollection.limit(tier), since);
        });
        return both.isEmpty() ? "" : "\n" + both + " catches";
    }

    private List<MenuLine> pityLines(MenuItem item) {
        if (item.lore().isEmpty()) return List.of();
        return TrophyCatalog.byName(item.name()).map(fish -> TrophyPity.under(item.lore().size(),
                TrophyPity.both(tier -> book.left(fish.key(), tier)))).orElse(List.of());
    }

    private void caught(TextMatch match) {
        String name = match.group("fish");
        var found = TrophyCatalog.byName(name);
        if (found.isEmpty()) {
            if (unknown.add(name)) System.getLogger(getClass().getName()).log(System.Logger.Level.WARNING,
                    "Unknown trophy fish: " + name);
            return;
        }
        Fish fish = found.get();
        TrophyTier tier = TrophyTier.parse(match.group("tier"));
        int count = FishingTracker.trophyCount(match);
        pending.computeIfPresent(tier.counter(fish.key()), (key, n) -> n <= count ? null : n - count);
        Rank before = book.rank();
        var lines = ahead.get(fish.key());
        if (lines != null) lines.remove(tier);
        var result = book.caught(fish.key(), tier, count);
        tracker.add(tier.counter(fish.key()), count);
        tracker.add("total", count);
        keepSince(fish.key());
        tracker.setLabel("last_fish", fish.key());
        if (result.newTier()) {
            tracker.add("new_cells", 1);
            lastNew.set(fish.name() + " " + tier);
        }
        if (result.newTier()) comparison = null;
        publish();
        if (!result.newTier()) {
            triggers.fire(Id.of("trophy.duplicate"), Map.of("fish", fish.name(), "tier", tier.name(),
                    "count", result.countAfter()));
            if (tier == TrophyTier.DIAMOND || tier == TrophyTier.GOLD && settings.get(GOLD_ALERT)) announce(fish, tier, false);
            return;
        }
        triggers.fire(Id.of("trophy.new_tier"), Map.of("fish", fish.name(), "tier", tier.name(),
                "cells", book.cells(), "new_fish", result.newFish()));
        Rank earned = book.rank();
        boolean ranked = earned.ordinal() > before.ordinal();
        // One catch, one notice: a rank to claim says more than the fish that completed it.
        if (!ranked || !settings.get(RANK_ALERT)) announce(fish, tier, true);
        if (ranked) {
            triggers.fire(Id.of("trophy.rank_ready"), Map.of("rank", earned.key(),
                    "progress", book.progress(earned), "goal", book.goal(earned)));
            if (settings.get(RANK_ALERT)) {
                alerts.notice("GOLD_TROPHY_FISHING_SACK|minecraft:tropical_fish", TrophyMenus.title(earned.key()) + " ready at Odger", 3);
                alerts.sound(Alerts.Sound.LEVEL_UP);
            }
        }
        if (book.cells() == 72) complete();
    }

    private void announce(Fish fish, TrophyTier tier, boolean first) {
        if (!settings.get(CATCH_ALERT)) return;
        alerts.notice("GOLD_TROPHY_FISHING_SACK|minecraft:tropical_fish", (first ? "New: " : "") + fish.name() + " " + tier, 3);
        alerts.sound(tier == TrophyTier.DIAMOND ? Alerts.Sound.RARE : Alerts.Sound.LEVEL_UP);
    }

    private void complete() {
        triggers.fire(Id.of("trophy.complete"), Map.of());
        if (settings.get(RANK_ALERT)) alerts.sound(Alerts.Sound.RARE);
    }

    private void menu(MenuChanged change) {
        if (change.opened() || change.menu().isEmpty()) readThisOpen = firedThisOpen = false;
        if (change.menu().isEmpty()) {
            menus.clear();
            pityLines.clear();
            return;
        }
        var menu = change.menu().get();
        int changed = 0;
        var rows = TrophyMenus.read(menu);
        boolean incomplete = !rows.isEmpty() && book.cells() < 72;
        for (var entry : rows.entrySet()) {
            String key = entry.getKey();
            boolean corrected = book.sync(key, entry.getValue());
            keepSince(key);
            if (!corrected) continue;
            changed++;
            entry.getValue().forEach((tier, n) -> {
                tracker.replace(tier.counter(key), n);
                known(tier.counter(key), n);
            });
        }
        if (changed > 0) {
            tracker.replace("total", TrophyCatalog.all().stream().mapToLong(f -> book.total(f.key())).sum());
        }
        if (!rows.isEmpty() && !readThisOpen) {
            tracker.setLabel("synced_at", Long.toString(clock.millis()));
            readThisOpen = true;
            comparison = null;
        }
        var reward = TrophyMenus.progress(menu, book.next());
        reward.ifPresent(p -> comparison = p);
        if (rows.isEmpty() && reward.isEmpty()) {
            if (change.opened() || menus.relevant(menu)) evaluate();
            return;
        }
        publish();
        if (changed > 0 && !firedThisOpen) {
            firedThisOpen = true;
            triggers.fire(Id.of("trophy.synced"), Map.of("changed", changed));
        }
        if (incomplete && book.cells() == 72) complete();
    }

    private void freshness() {
        var stamp = tracker.label("synced_at").flatMap(SavedNumbers::whole);
        synced.set(stamp.isPresent());
        if (stamp.isEmpty()) {
            syncedMinutes.clear();
            stale.set(true);
        } else {
            long minutes = Math.max(0, clock.millis() - stamp.get()) / 60_000;
            syncedMinutes.set(minutes);
            stale.set(minutes >= settings.get(STALE_HINT_DAYS) * 1440);
        }
    }

    private void evaluate() {
        book.keepBait(settings.get(KEEP_BAIT));
        held = inventory.evaluate(settings.get(SELL_MARGIN));
        duplicatesHeld.set(held.fillet());
        keepHeld.set(held.keep());
        sellHeld.set(held.sell());
        filletMagmafish.set(held.magma());
        if (held.coins().isPresent()) filletCoins.set(Math.round(held.coins().getAsDouble()));
        else filletCoins.clear();
    }

    private void publish() {
        cells.set(book.cells());
        fishFound.set(book.fishFound());
        total.set(Math.round(tracker.total("total")));
        sessionNew.set(Math.round(tracker.session("new_cells")));
        rank.set(book.rank().key());
        Rank next = book.next();
        if (next == Rank.NONE) {
            nextRank.clear();
            nextProgress.clear();
            nextGoal.clear();
            nextMissing.clear();
        } else {
            nextRank.set(next.key());
            nextProgress.set(book.progress(next));
            nextGoal.set(book.goal(next));
            nextMissing.set(TrophyMenus.missing(book, next, settings.get(ROWS).intValue()));
        }
        // One hex digit per fish in catalogue order keeps the static HUD independent of mutable state.
        StringBuilder masks = new StringBuilder();
        for (Fish fish : TrophyCatalog.all()) masks.append(Long.toHexString(TrophyMenus.mask(book, fish)));
        tierMasks.set(masks.toString());
        if (comparison != null) {
            odgerProgress.set(comparison.caught());
            odgerRank.set(comparison.rank().key());
        }
        mismatch.set(comparison != null && comparison.mismatch(book));
        var closest = book.pity();
        if (closest.isPresent()) {
            pity.set(closest.get().display());
            pityLeft.set(closest.get().left());
        } else {
            pity.clear();
            pityLeft.clear();
        }
        pityLines.clear();
        var last = tracker.label("last_fish").flatMap(TrophyCatalog::byKey);
        if (last.isPresent()) {
            pityFish.set(last.get().name());
            left(pityGoldLeft, book.left(last.get().key(), TrophyTier.GOLD));
            left(pityDiamondLeft, book.left(last.get().key(), TrophyTier.DIAMOND));
        } else {
            pityFish.clear();
            pityGoldLeft.clear();
            pityDiamondLeft.clear();
        }
        freshness();
        evaluate();
    }

    private static void left(ValuePublisher<Long> value, long left) {
        if (left > 0) value.set(left);
        else value.clear();
    }

    private static boolean happening(ValueReader v) {
        return v.get(HUD_ENABLED).orElse(true) && v.get(SkyblockValues.ISLAND).orElse("").equals("crimson_isle")
                && (v.get(FishingTracker.ACTIVE).orElse(false)
                || v.get(SkyblockValues.BOBBER_LIQUID).orElse("").equals("lava"));
    }

    private static HudWidget widget() {
        return HudWidget.builder("fishing.trophy_collection").hiddenByDefault().name("hud.fishing.trophy_collection")
                .placement(new Placement(new Placement.Target.Widget(Id.of("fishing.species")),
                        Anchor.BOTTOM_RIGHT, Anchor.TOP_RIGHT, 0, 4, 1f))
                .show(Show.WHEN_ACTIVE).happening(TrophyCollectionFeature::happening)
                .content(TrophyCollectionFeature::content).activity(CELLS, NEXT_PROGRESS, LAST_NEW)
                .preview(SkyblockValues.ISLAND, "crimson_isle").preview(FishingTracker.ACTIVE, true)
                .preview(SkyblockValues.BOBBER_LIQUID, "lava").preview(HUD_ENABLED, true)
                .preview(CELLS, 41L).preview(RANK, "novice").preview(NEXT_RANK, "adept")
                .preview(NEXT_PROGRESS, 14L).preview(NEXT_GOAL, 18L).preview(ODGER_PROGRESS, 14L)
                .preview(ODGER_RANK, "adept").preview(MISMATCH, false).preview(STALE, false)
                .preview(SYNCED, true).preview(TIER_MASKS, "fff31ff1ff1fffffff")
                .preview(NEXT_MISSING, "Moldfin · Soul Fish · Karate Fish").preview(PITY, "Moldfin Gold within 12")
                .preview(PITY_FISH, "Vanille").preview(PITY_GOLD_LEFT, 37L).preview(PITY_DIAMOND_LEFT, 412L)
                .preview(DUPLICATES_HELD, 37L).preview(KEEP_HELD, 2L).preview(LAST_NEW, "Moldfin BRONZE")
                .build();
    }

    static Element content(ValueReader v) {
        if (!happening(v)) return Element.EMPTY;
        List<Element> rows = new ArrayList<>();
        boolean mismatch = v.get(MISMATCH).orElse(false);
        String next = v.get(NEXT_RANK).orElse("");
        if (next.isEmpty()) rows.add(Ui.row("Collection", "Complete", Tone.SUCCESS));
        else {
            long goal = v.get(NEXT_GOAL).orElse(18L);
            long progress = v.get(NEXT_PROGRESS).orElse(0L);
            if (mismatch && v.get(ODGER_RANK).orElse("").equals(next)) {
                progress = v.get(ODGER_PROGRESS).orElse(progress);
            }
            rows.add(Ui.row(TrophyMenus.title(next) + " rank", progress + "/" + goal + " fish"));
            rows.add(Ui.meter((float) progress / goal));
            String masks = v.get(TIER_MASKS).orElse("");
            Rank target = Rank.valueOf(next.toUpperCase(Locale.ROOT));
            for (String name : v.get(NEXT_MISSING).orElse("").split(" · ")) {
                TrophyCatalog.byName(name).ifPresent(fish -> {
                    int i = TrophyCatalog.all().indexOf(fish);
                    rows.add(TrophyMenus.row(name, i < masks.length() ? Character.digit(masks.charAt(i), 16) : 0, target));
                });
            }
        }
        v.get(PITY).ifPresent(text -> rows.add(Ui.row("Next pity", text)));
        v.get(PITY_FISH).ifPresent(fish -> {
            String both = TrophyPity.both(tier -> v.get(tier == TrophyTier.GOLD ? PITY_GOLD_LEFT : PITY_DIAMOND_LEFT).orElse(0L));
            if (!both.isEmpty()) rows.add(Ui.row(fish, both));
        });
        long duplicates = v.get(DUPLICATES_HELD).orElse(0L);
        long keep = v.get(KEEP_HELD).orElse(0L);
        if (duplicates > 0 || keep > 0) {
            rows.add(Ui.row("Odger", duplicates + " to fillet" + (keep > 0 ? " · " + keep + " to keep" : "")));
        }
        if (!v.get(SYNCED).orElse(false) || v.get(STALE).orElse(false)) {
            rows.add(Ui.hint("Open Odger's Trophy Fish to sync"));
        }
        if (mismatch) {
            v.get(ODGER_RANK).filter(key -> !key.equals(next)).ifPresent(key ->
                    rows.add(Ui.row("Odger · " + TrophyMenus.title(key), v.get(ODGER_PROGRESS).orElse(0L)
                            + (key.equals("novice") ? "/15" : "/18"), Tone.WARNING)));
            rows.add(Ui.chip("Odger counts differently", Tone.WARNING));
        }
        return Ui.card(Ui.header("Trophy Fish", Ui.value(v.get(CELLS).orElse(0L) + "/72 tiers")), rows);
    }
}
