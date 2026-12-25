package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.item.ItemLost;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.FishingPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SackPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkillXpGained;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.StashPatterns;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.ShortNumber;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** Price at catch time. Never revalue old sessions when the market moves. */
final class FishingProfit {
    private static final Id VALUABLE = Id.of("fishing.valuable_catch");
    private static final String COINS = "coins";
    private static final String UNPRICED = "npc_unpriced";
    /** A sea creature's drops can reach the inventory well after the rod did its part. */
    private static final Duration FISHED = Duration.ofSeconds(30);
    private static final Duration REELED = Duration.ofSeconds(12);
    private static final Duration BAIT = Duration.ofSeconds(10);
    private static final Duration THROWN = Duration.ofSeconds(2);
    private static final Duration REMEMBERED = Duration.ofSeconds(65);
    /** A Personal Compactor takes the raw items and gives the result in either order, a moment apart at most. */
    private static final Duration COMPACTING = Duration.ofSeconds(1);
    private static final int COMPACTING_TICKS = 2;
    /** The stash names what it gives back right beside the items. */
    private static final Duration UNSTASHED = Duration.ofSeconds(2);
    private static final String SHURIKEN = "FAKE_SHURIKEN";
    /** Menus that never move items into a sack. */
    private static final Set<String> QUIET_MENUS = Set.of("storage_chest", "ender_chest", "backpack", "skyblock_menu",
            "your_skills", "skill", "pets", "exp_sharing", "wardrobe", "equipment_and_stats", "calendar", "calendar_month",
            "bestiary", "fast_travel", "hub_selector", "effects", "stats_tuning", "loadouts", "accessory_bag", "quiver");

    /** Credited loot that a sack message may still name again. */
    private static final class Credit {
        final String key;
        final String name;
        final double unit;
        final boolean inventory;
        final Instant at;
        long left;

        Credit(String key, String name, double unit, boolean inventory, Instant at, long left) {
            this.key = key;
            this.name = name;
            this.unit = unit;
            this.inventory = inventory;
            this.at = at;
            this.left = left;
        }
    }

    /** What a late sack message needs, also when it arrives after a warp. */
    private static final class Kept {
        Instant fished = Instant.MIN;
        Instant reeled = Instant.MIN;
        Instant menu = Instant.MIN;
        final ArrayDeque<Credit> credits = new ArrayDeque<>();
        final Compacting compacting = new Compacting();
        /** What came out of the stash, by price key. */
        final Map<String, Instant> stash = new HashMap<>();
    }

    /** A gain that a compactor may have made, until the raw items had time to leave. */
    private static final class Made {
        final String key;
        final String name;
        final int count;
        final Map<String, Long> sources;
        int ticks = COMPACTING_TICKS;

        Made(String key, String name, int count, Map<String, Long> sources) {
            this.key = key;
            this.name = name;
            this.count = count;
            this.sources = sources;
        }
    }

    private static final AcrossWarps<Kept> KEPT = new AcrossWarps<>(Kept::new);
    private Kept kept;
    private Instant thrown = Instant.MIN;
    private final List<Made> made = new ArrayList<>();
    private final Recipes recipes;
    private final FishingLoot loot;
    private final FishingCosts costs;
    private final SkyblockState state;
    private final ValuePublisher<Long> gross;
    private final ValuePublisher<Long> cost;
    private final ValuePublisher<Long> costRate;
    private final ValuePublisher<Long> costUnpriced;
    private final ValuePublisher<String> loss;
    private final Prices prices;
    private final Tracker tracker;
    private final InstantSource clock;
    private final Triggers triggers;
    private final Settings settings;
    private final ValuePublisher<Long> profit;
    private final ValuePublisher<Long> rate;
    private final ValuePublisher<Long> lifetime;
    private final ValuePublisher<String> top;
    private final ValuePublisher<Long> unpriced;
    private final Runnable activity;
    private double ranked = -1;
    private final Map<String, Long> unmatched = new HashMap<>();
    private Instant until = Instant.MIN;
    private record Spawn(String name, Instant expires) {}
    private final ArrayDeque<Spawn> pending = new ArrayDeque<>();
    private final Set<Integer> deaths = new HashSet<>();
    private final Mobs mobs;
    private Subscription watch;
    private boolean cast;

    FishingProfit(FeatureContext context, Runnable activity) {
        this.activity = activity;
        mobs = context.service(Mobs.class);
        context.own(this::stopWatching);
        context.on(MobsUpdated.class, this::deaths);
        prices = context.service(Prices.class);
        tracker = context.service(Trackers.class).tracker(Id.of("fishing_profit"));
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        settings = context.service(Settings.class);
        settings.get(FishingTracker.CATCH_VALUE);
        Values values = context.service(Values.class);
        state = context.service(SkyblockState.class);
        kept = KEPT.of(values);
        context.own(() -> {
            if (!settings.get(FishingTracker.ENABLED)) KEPT.forget(values);
        });
        recipes = context.service(Recipes.class);
        loot = new FishingLoot(prices, upgrades(context));
        costs = new FishingCosts(tracker, prices, loot, clock);
        gross = context.own(values.publish(FishingTracker.GROSS));
        cost = context.own(values.publish(FishingTracker.COSTS));
        costRate = context.own(values.publish(FishingTracker.COSTS_PER_HOUR));
        costUnpriced = context.own(values.publish(FishingTracker.COSTS_UNPRICED));
        loss = context.own(values.publish(FishingTracker.BAIT_LOSS));
        profit = context.own(values.publish(FishingTracker.PROFIT));
        rate = context.own(values.publish(FishingTracker.PROFIT_PER_HOUR));
        lifetime = context.own(values.publish(FishingTracker.LIFETIME));
        top = context.own(values.publish(FishingTracker.TOP));
        unpriced = context.own(values.publish(FishingTracker.UNPRICED));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), FishingPatterns.CATCH, this::chat));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), FishingPatterns.MOBY, match -> {
            costs.spend("MOBY_DUCK_COLLECTOR_EDITION", "Moby-Duck", 1);
            publish();
        }));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), StashPatterns.FROM,
                match -> loot.id(match.group("item").strip()).ifPresent(this::unstashed)));
        context.scheduler().every(1, () -> {
            if (!made.isEmpty()) settle(false);
        });
        context.on(InventorySnapshot.class, inventory -> {
            if (costs.snapshot(inventory, fished(BAIT), id -> unmatched.getOrDefault(id, 0L) > 0)) publish();
        });
        context.on(ItemGained.class, this::pickup);
        context.on(ItemLost.class, this::lost);
        context.on(ItemUsed.class, use -> {
            if (use.item().id().equals(SHURIKEN)) thrown = clock.instant();
        });
        context.on(MenuChanged.class, event -> {
            if (event.menu().or(event::previous).filter(FishingProfit::fillsSacks).isEmpty()) return;
            kept.menu = clock.instant();
            costs.moved();
        });
        context.on(ChatReceived.class, this::sacks);
        context.own(tracker.onReset(this::publish));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            if (id.isPresent()) kept = KEPT.of(values, id.get());
            costs.reset();
            stopWatching();
            until = Instant.MIN;
            cast = false;
            ranked = -1;
            unmatched.clear();
            made.clear();
            publish();
        }));
        // A Fishing XP award following a sea creature spawn can signal its death.
        context.on(SkillXpGained.class, xp -> {
            if (xp.skill().equalsIgnoreCase("Fishing") && xp.gained() > 0 && !inWindow() && hasSpawn()) {
                pending.removeFirst();
                window();
            }
        });
    }

    private static ItemUpgrades upgrades(FeatureContext context) {
        try {
            return context.service(ItemUpgrades.class);
        } catch (IllegalStateException e) {
            return null; // Without the item list nothing is known to salvage.
        }
    }

    private static boolean fillsSacks(Menu menu) {
        return !QUIET_MENUS.contains(menu.type());
    }

    void creature(String name, int count) {
        if (watch == null) watch = mobs.need();
        Spawn spawn = new Spawn(name, clock.instant().plusSeconds(120));
        for (int i = 0; i < count; i++) pending.addLast(spawn);
    }

    private void stopWatching() {
        pending.clear();
        deaths.clear();
        if (watch != null) watch.close();
        watch = null;
    }

    private boolean hasSpawn() {
        while (!pending.isEmpty() && !clock.instant().isBefore(pending.getFirst().expires())) pending.removeFirst();
        if (pending.isEmpty() && watch != null) stopWatching();
        return !pending.isEmpty();
    }

    private void deaths(MobsUpdated update) {
        if (!hasSpawn()) return;
        for (Mob mob : update.mobs()) {
            if (mob.health().orElse(-1) != 0 || mob.name().isBlank()
                    || (mob.spawnedBy().isPresent() && !mob.ownedByPlayer()) || !deaths.add(mob.id())) continue;
            var it = pending.iterator();
            while (it.hasNext()) {
                if (it.next().name().equalsIgnoreCase(mob.name().strip())) {
                    it.remove();
                    window();
                    break;
                }
            }
        }
    }

    void bobber(boolean present) {
        if (present && !cast) {
            // Immediate recasts can precede delivery of the previous catch.
            tracker.add("casts", 1);
        }
        if (present || cast) kept.fished = clock.instant();
        if (!present && cast) window();
        cast = present;
    }

    /** Whether the bobber is out or was within this time. */
    private boolean fished(Duration within) {
        return cast || since(kept.fished, within);
    }

    private boolean since(Instant time, Duration within) {
        return !time.isBefore(clock.instant().minus(within));
    }

    private boolean inWindow() {
        return clock.instant().isBefore(until);
    }

    void window() {
        if (!inWindow()) unmatched.clear();
        until = clock.instant().plusSeconds(2);
        kept.reeled = clock.instant();
        activity.run();
    }

    private void chat(TextMatch match) {
        String name = match.group("item").strip();
        if (!SeaCreatureCatalog.catchName(match.text()).isEmpty()) return;
        long count = match.group("count") != null ? match.number("count")
                : match.group("suffix") != null ? match.number("suffix") : 1;
        if (count <= 0 || count > Integer.MAX_VALUE) return;
        if (!match.text().contains("CATCH!") && name.matches(".+ Shards?")) {
            // A Pocket Black Hole writes the same line for any mob, without the grade a rod's catch has.
            String shard = name.endsWith("s") ? name.substring(0, name.length() - 1) : name;
            if (fished(FISHED)) loot.id(shard).ifPresent(id -> item(id, shard, (int) count, true));
            return;
        }
        window();
        if (name.equalsIgnoreCase("Coins")) {
            credit("Coins", (int) count, 1);
        } else {
            loot.id(name).ifPresent(id -> item(id, name, (int) count, true));
        }
    }

    /** The TROPHY FISH! line names the catch wherever it ends up, in the inventory or a sack. */
    void trophy(String fish, String tier, int count) {
        window();
        String name = fish + " " + tier;
        TrophyInventory.id(name).ifPresent(id -> item(id, VolcanoCard.tierWords(name), count, true));
    }

    private void pickup(ItemGained gain) {
        int count = costs.gained(gain.priceKey(), gain.count());
        if (count <= 0) return;
        String key = TrophyInventory.id(gain.id()).orElse(gain.priceKey());
        if (since(kept.stash.getOrDefault(key, Instant.MIN), UNSTASHED)) return;
        if (BaitReadings.bait(gain.id()) && unmatched.getOrDefault(key, 0L) <= 0) {
            long back = costs.refund(gain.id(), count);
            if (back > 0) {
                // A catch line that still names it must not count it a second time.
                unmatched.merge(key, -back, Long::sum);
                count -= (int) back;
                publish();
                if (count <= 0) return;
            }
        }
        var kind = FishingLoot.kind(key);
        if (kind.isEmpty() && !unmatched.containsKey(key)) return;
        boolean drop = kind.filter(k -> k == FishingLoot.Kind.DROP || k == FishingLoot.Kind.GEAR).isPresent();
        if (!inWindow() && !(drop && fished(FISHED))) return;
        var sources = Compacting.sources(recipes, key);
        // A catch line that names it says that it is no compactor's work.
        if (sources.isEmpty() || unmatched.getOrDefault(key, 0L) > 0) item(key, gain.name(), count, false);
        else made.add(new Made(key, gain.name(), count, sources));
    }

    private void settle(boolean now) {
        var each = made.iterator();
        while (each.hasNext()) {
            Made gain = each.next();
            if (!now && --gain.ticks > 0) continue;
            each.remove();
            int count = gain.count - (int) kept.compacting.made(gain.sources, gain.count,
                    clock.instant().minus(COMPACTING));
            if (count > 0) item(gain.key, gain.name, count, false);
        }
    }

    /** Picked up from the stash: caught earlier or not caught at all. The items can come before the line. */
    private void unstashed(String key) {
        kept.stash.values().removeIf(at -> !since(at, REMEMBERED));
        kept.stash.put(key, clock.instant());
        made.removeIf(gain -> gain.key.equals(key));
        if (takenOut(key, Long.MAX_VALUE, COMPACTING)) publish();
    }

    private void lost(ItemLost item) {
        boolean changed = false;
        if (item.id().equals(SHURIKEN)) {
            if (since(thrown, THROWN) && fished(FishingTracker.IDLE)) {
                thrown = Instant.MIN;
                costs.spend(SHURIKEN, "Shuriken", 1);
                changed = true;
            }
        } else if (fished(BAIT)) {
            changed = costs.lost(item.id(), item.priceKey(), item.count());
        }
        if (changed) publish();
        if (fished(FISHED) && FishingLoot.kind(item.priceKey()).isPresent()) {
            kept.compacting.lost(item.priceKey(), item.count(), clock.instant());
        }
    }

    // Positive = reported only by chat, negative = only inventory. Match partial stacks either way.
    private void item(String key, String name, int count, boolean chat) {
        long before = unmatched.getOrDefault(key, 0L);
        int covered = Math.clamp(chat ? -before : before, 0, count);
        unmatched.put(key, before + (chat ? count : -count));
        if (count <= covered) return;
        double unit = book(key, name, count - covered);
        prune();
        kept.credits.addLast(new Credit(key, name, unit, !chat, clock.instant(), count - covered));
    }

    private double book(String key, String name, int count) {
        double unit = loot.value(key);
        if (unknown(prices, unit)) {
            tracker.add(UNPRICED, count);
            publish();
        }
        credit(name, count, unit);
        return unit;
    }

    private void prune() {
        while (!kept.credits.isEmpty()
                && (kept.credits.size() > 256 || !since(kept.credits.getFirst().at, REMEMBERED))) {
            kept.credits.removeFirst();
        }
    }

    /** One message for everything the sacks took in and gave out in its last seconds. */
    private void sacks(ChatReceived chat) {
        if (!chat.text().startsWith("[Sacks]") || chat.hover().isEmpty()) return;
        var summary = state.compiled(SackPatterns.SUMMARY).matcher(chat.text());
        if (!summary.matches()) return;
        Duration span = Duration.ofSeconds(Long.parseLong(summary.group("seconds")) + 5);
        // Bazaar claims, Supercraft, fillets and moving items all go through a menu and look just like loot.
        if (!fished(span) || since(kept.menu, span) || state.menu().filter(FishingProfit::fillsSacks).isPresent()) return;
        Map<String, Long> added = new LinkedHashMap<>();
        Map<String, Long> removed = new LinkedHashMap<>();
        for (String part : chat.hover()) {
            for (String line : part.split("\n")) {
                var row = state.compiled(SackPatterns.ROW).matcher(line);
                if (!row.matches()) continue;
                long delta = Long.parseLong(row.group("delta").replace(",", ""));
                (delta > 0 ? added : removed).merge(row.group("item").strip(), Math.abs(delta), Long::sum);
            }
        }
        settle(true);
        prune();
        Set<String> names = new LinkedHashSet<>(added.keySet());
        names.addAll(removed.keySet());
        Map<String, Long> raw = new HashMap<>();
        removed.forEach((name, count) -> loot.id(name).ifPresent(key -> raw.merge(key, count, Long::sum)));
        Set<String> compacted = new HashSet<>();
        for (String name : added.keySet()) {
            String key = loot.id(name).orElse("");
            for (var source : Compacting.sources(recipes, key).entrySet()) {
                Long out = raw.get(source.getKey());
                if (out == null) continue;
                compacted.add(source.getKey());
                long units = Math.min(added.get(name), out / source.getValue());
                added.merge(name, -units, Long::sum);
                raw.merge(source.getKey(), -units * source.getValue(), Long::sum);
            }
        }
        boolean changed = false;
        for (String name : names) {
            String key = loot.id(name).orElse("");
            if (key.isEmpty() || since(kept.stash.getOrDefault(key, Instant.MIN), span)) continue;
            long in = added.getOrDefault(name, 0L);
            long out = removed.getOrDefault(name, 0L);
            if (key.endsWith("_BAIT")) {
                changed |= costs.sack(key, out - uncounted(key, in, span));
                continue;
            }
            // What was compacted away still came in; what it turned into is not another drop.
            if (compacted.contains(key)) out = 0;
            if (in > 0) in -= kept.compacting.made(Compacting.sources(recipes, key), in, clock.instant().minus(span));
            if (in > out) stored(key, name, in - out, span);
            else if (out > in) changed |= takenOut(key, out - in, span);
        }
        if (changed) publish();
    }

    private void stored(String key, String name, long count, Duration span) {
        var kind = FishingLoot.kind(key).orElse(null);
        if (kind == null || kind == FishingLoot.Kind.COMMON && !since(kept.reeled, REELED)) return;
        long left = uncounted(key, count, span);
        if (left > 0) book(key, name, (int) Math.min(left, Integer.MAX_VALUE));
    }

    /** How many of these the inventory and the catch lines have not brought in yet. */
    private long uncounted(String key, long count, Duration span) {
        for (Credit credit : kept.credits) {
            if (!credit.key.equals(key) || !since(credit.at, span)) continue;
            long same = Math.min(credit.left, count);
            credit.left -= same;
            count -= same;
        }
        return count;
    }

    /** Taken from a sack by command: what then turned up in the inventory was no catch. */
    private boolean takenOut(String key, long count, Duration span) {
        boolean changed = false;
        for (Credit credit : kept.credits) {
            if (!credit.inventory || !credit.key.equals(key) || !since(credit.at, span)) continue;
            long same = Math.min(credit.left, count);
            if (same <= 0) continue;
            credit.left -= same;
            count -= same;
            changed = true;
            double coins = Math.min(same * credit.unit, tracker.session("item." + credit.name));
            if (coins > 0) {
                tracker.add(COINS, -coins);
                tracker.add("item." + credit.name, -coins);
                costs.earned(-coins);
            } else if (tracker.session(UNPRICED) >= same) {
                tracker.add(UNPRICED, -same);
            }
        }
        return changed;
    }

    /** What one sells for, or 0 when that is unknown. */
    static double price(Prices prices, String key) {
        if (prices.valuation() == Valuation.NPC) return prices.worthOf(key).orElse(0);
        double npc = prices.npcSell(key).orElse(0);
        return Math.max(npc, prices.bazaarSell(key).orElseGet(() ->
                prices.averageBin(key, 1).orElseGet(() -> prices.averageBin(key, 3).orElse(0))));
    }

    /** Whether a catch counts as missing from the total: it has no NPC price, and only that would count. */
    static boolean unknown(Prices prices, double price) {
        return price <= 0 && prices.valuation() == Valuation.NPC;
    }

    private void credit(String name, int count, double unit) {
        double amount = count * unit;
        if (!Double.isFinite(amount) || amount <= 0) return;
        tracker.add(COINS, amount);
        tracker.add("item." + name, amount);
        costs.earned(amount);
        ranked = -1;
        publish();
        if (amount > settings.get(FishingTracker.CATCH_VALUE)) {
            triggers.fire(VALUABLE, Map.of("item", name, "count", count, "value", Math.round(amount)));
        }
    }

    void publish() {
        hasSpawn();
        gross.set(Math.round(tracker.session(COINS)));
        cost.set(Math.round(tracker.session(FishingCosts.COST)));
        costRate.set(Math.round(tracker.perHour(FishingCosts.COST)));
        costUnpriced.set(Math.round(tracker.session(FishingCosts.UNPRICED)));
        // With a catch of unknown value there may be no loss at all.
        var losing = tracker.session(UNPRICED) > 0 ? Optional.<FishingCosts.Loss>empty() : costs.loss();
        losing.ifPresentOrElse(l -> loss.set(l.bait() + " -" + compact(l.coins())), loss::clear);
        profit.set(Math.round(tracker.session(COINS) - tracker.session(FishingCosts.COST)));
        rate.set(Math.round(tracker.perHour(COINS) - tracker.perHour(FishingCosts.COST)));
        lifetime.set(Math.round(tracker.total(COINS) - tracker.total(FishingCosts.COST)));
        unpriced.set(Math.round(tracker.session(UNPRICED)));
        if (ranked == tracker.session(COINS)) return;
        ranked = tracker.session(COINS);
        if (ranked == 0) {
            top.clear();
        } else {
            top.set(tracker.sessionCounters().stream().filter(k -> k.startsWith("item."))
                    .sorted(Comparator.comparingDouble(tracker::session).reversed()
                            .thenComparing(Comparator.naturalOrder()))
                    .limit(3).map(k -> k.substring(5) + " " + compact(Math.round(tracker.session(k))))
                    .collect(Collectors.joining(" \u00B7 ")));
        }
    }

    /** {@code ~} marks a total that misses catches without an NPC price. With nothing else in it, it is unknown. */
    static String amount(long coins, boolean partial) {
        if (!partial) return compact(coins);
        return coins == 0 ? "?" : "~" + compact(coins);
    }

    static String compact(long coins) {
        return ShortNumber.of(coins);
    }
}
