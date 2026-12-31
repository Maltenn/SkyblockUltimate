package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.item.ItemLost;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.ProductNames;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.FishingPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.HelmetDrops;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SackPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.ShardLines;
import io.github.maltenn.skyblockultimate.api.skyblock.SkillXpGained;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.StarlynPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.StashPatterns;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.ShortNumber;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.track.CountedOnce;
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
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** Price at catch time. Never revalue old sessions when the market moves. */
final class FishingProfit {
    private static final Id VALUABLE = Id.of("fishing.valuable_catch");
    static final Id TRACKER = Id.of("fishing_profit");
    static final String COINS = "coins";
    static final String BAIT_USED = FishingCosts.BAIT_USED;
    static final String BAIT_COST = FishingCosts.BAIT_COST;
    private static final String UNPRICED = "npc_unpriced";
    /** A sea creature's drops can reach the inventory well after the rod did its part. */
    private static final Duration FISHED = Duration.ofSeconds(30);
    private static final Duration WINDOW = Duration.ofSeconds(2);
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
    private final ValuePublisher<Long> net;
    private final ValuePublisher<Long> netRate;
    private final ValuePublisher<Long> netTotal;
    private final ValuePublisher<Long> baitCost;
    private final ValuePublisher<Long> baitUsed;
    private final ValuePublisher<Long> cost;
    private final ValuePublisher<Long> costRate;
    private final ValuePublisher<Long> costUnpriced;
    private final ValuePublisher<String> loss;
    private final Prices prices;
    private final Trackers trackers;
    private final Tracker tracker;
    private final InstantSource clock;
    private final Triggers triggers;
    private final Settings settings;
    private final ValuePublisher<Long> profit;
    private final ValuePublisher<Long> rate;
    private final ValuePublisher<Long> lifetime;
    private final ValuePublisher<String> top;
    private final ValuePublisher<String> groups;
    private final ValuePublisher<Long> unpriced;
    private final Runnable activity;
    private double ranked = -1;
    /** What only chat (positive) or only the inventory (negative) told so far. */
    private final Map<String, Long> unmatched = new HashMap<>();
    private Instant matched = Instant.MIN;
    private Instant until = Instant.MIN;
    private record Spawn(String name, Instant expires) {}
    private final ArrayDeque<Spawn> pending = new ArrayDeque<>();
    private final Set<Integer> deaths = new HashSet<>();
    private final Mobs mobs;
    private CountedOnce counted;
    private Subscription watch;
    private boolean cast;
    private List<String> leftOut = List.of();
    private boolean open;
    private final HelmetDrops helmet;

    FishingProfit(FeatureContext context, Runnable activity) {
        this.activity = activity;
        mobs = context.service(Mobs.class);
        context.own(this::stopWatching);
        context.on(MobsUpdated.class, this::deaths);
        prices = context.service(Prices.class);
        trackers = context.service(Trackers.class);
        tracker = trackers.tracker(TRACKER);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        settings = context.service(Settings.class);
        settings.get(FishingTracker.CATCH_VALUE);
        leaveOut();
        context.own(settings.onChange(FishingTracker.LEAVE_OUT, ignored -> leaveOut()));
        Values values = context.service(Values.class);
        state = context.service(SkyblockState.class);
        kept = KEPT.of(values);
        context.own(() -> {
            if (!settings.get(FishingTracker.ENABLED)) KEPT.forget(values);
        });
        recipes = context.service(Recipes.class);
        loot = new FishingLoot(prices, upgrades(context));
        costs = new FishingCosts(tracker, prices, loot, clock);
        net = context.own(values.publish(FishingTracker.NET));
        netRate = context.own(values.publish(FishingTracker.NET_PER_HOUR));
        netTotal = context.own(values.publish(FishingTracker.NET_TOTAL));
        baitCost = context.own(values.publish(FishingTracker.BAIT_COST));
        baitUsed = context.own(values.publish(FishingTracker.BAIT_USED));
        cost = context.own(values.publish(FishingTracker.COSTS));
        costRate = context.own(values.publish(FishingTracker.COSTS_PER_HOUR));
        costUnpriced = context.own(values.publish(FishingTracker.COSTS_UNPRICED));
        loss = context.own(values.publish(FishingTracker.BAIT_LOSS));
        profit = context.own(values.publish(FishingTracker.PROFIT));
        rate = context.own(values.publish(FishingTracker.PROFIT_PER_HOUR));
        lifetime = context.own(values.publish(FishingTracker.LIFETIME));
        top = context.own(values.publish(FishingTracker.TOP));
        groups = context.own(values.publish(FishingTracker.GROUPS));
        unpriced = context.own(values.publish(FishingTracker.UNPRICED));
        context.own(settings.onChange(FishingTracker.BAIT_COSTS, ignored -> publish()));
        counted = CountedOnce.of(context);
        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), FishingPatterns.CATCH, this::chat));
        context.own(chat.on(context.featureId(), AreaPatterns.DROP, this::drop));
        context.own(chat.on(context.featureId(), ShardLines.CHARM, this::charmed));
        // A shared shard goes to the Hunting Box. One that lands in the inventory is still no catch.
        context.own(chat.on(context.featureId(), ShardLines.LOOT_SHARE,
                match -> ShardLines.read(ShardLines.Source.LOOT_SHARE, match)
                        .flatMap(gain -> loot.id(gain.name() + " Shard")).ifPresent(this::unstashed)));
        context.own(triggers.listen(Id.of("fishing.bottle_charged"), fields -> bottle(fields.get("kind"))));
        context.own(chat.on(context.featureId(), StarlynPatterns.BRACKET, this::contest));
        context.own(chat.on(context.featureId(), FishingPatterns.MOBY, match -> {
            costs.spend("MOBY_DUCK_COLLECTOR_EDITION", "Moby-Duck", 1);
            publish();
        }));
        context.own(chat.on(context.featureId(), StashPatterns.FROM,
                match -> loot.id(match.group("item").strip()).ifPresent(this::unstashed)));
        context.scheduler().every(1, () -> {
            if (!made.isEmpty()) settle(false);
        });
        context.on(InventorySnapshot.class, inventory -> {
            forget();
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
        helmet = HelmetDrops.open(context);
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
                if (it.next().name().equalsIgnoreCase(SeaCreatureCatalog.plain(mob.name()))) {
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
            tracker.count("casts", 1);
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

    private void forget() {
        if (inWindow() || since(matched, WINDOW)) return;
        // A creature's drop can still arrive long after its RARE DROP! line.
        boolean waiting = since(matched, FISHED);
        unmatched.entrySet().removeIf(entry -> !waiting || entry.getValue() <= 0 || !late(entry.getKey()));
    }

    /** Whether it may come well after the bobber did. */
    private static boolean late(String key) {
        return FishingLoot.kind(key).filter(k -> k == FishingLoot.Kind.DROP || k == FishingLoot.Kind.GEAR).isPresent();
    }

    void window() {
        forget();
        until = clock.instant().plus(WINDOW);
        kept.reeled = clock.instant();
        activity.run();
    }

    private void chat(TextMatch match) {
        String name = match.group("item").strip();
        if (!SeaCreatureCatalog.catchName(match.text()).isEmpty()) return;
        long count = match.group("count") != null ? match.number("count")
                : match.group("suffix") != null ? match.number("suffix") : 1;
        if (count <= 0 || count > Integer.MAX_VALUE) return;
        // A lasso or a net says "You caught a Birries Shard!" too. Only what the rod brought up is fishing.
        boolean shards = name.endsWith(" Shards");
        if ((shards || name.endsWith(" Shard")) && !match.text().contains(" CATCH! ") && !inWindow() && !hasSpawn()) return;
        window();
        if (name.equalsIgnoreCase("Coins")) {
            credit("Coins", CatchGroup.COINS, (int) count, 1);
        } else if (!FishingLoot.petName(name)) { // The pet itself says its rarity.
            // "You caught x2 Loch Emperor Shards!"
            String one = shards ? name.substring(0, name.length() - 1) : name;
            loot.id(one).ifPresent(id -> {
                claim(id, one, count);
                item(id, one, (int) count, true);
            });
        }
    }

    /** "RARE DROP! Thunder Shard" goes to the Hunting Box, and some drops go to a sack without a word in its summary. */
    private void drop(TextMatch match) {
        if (!inWindow() && !hasSpawn()) return;
        long count = match.group("count") == null ? 1 : match.number("count");
        String name = match.group("item").strip();
        if (count <= 0 || count > 1_000) return;
        if (FishingLoot.petName(name)) {
            window(); // The pet itself says its rarity.
            return;
        }
        String key = loot.id(name).filter(id -> FishingLoot.kind(id).isPresent()).orElse(null);
        if (key == null) return;
        window();
        helmet.offer(name, settled -> {
            long got = settled.outcome().count(count);
            if (got > 0) item(key, name, (int) got, true);
        });
    }

    /** "CHARM! You charmed the Haggard and received 3 Haggard Shards!" when it was a sea creature of ours. */
    private void charmed(TextMatch match) {
        if (!inWindow() && !hasSpawn()) return;
        ShardLines.read(ShardLines.Source.CHARM, match).ifPresent(gain -> {
            String name = gain.name() + " Shard";
            loot.id(name).filter(id -> FishingLoot.kind(id).isPresent()).ifPresent(id -> {
                window();
                claim(id, name, gain.count());
                item(id, name, gain.count(), true);
            });
        });
    }

    /** A shard counted here is none of the hunt's. */
    private void claim(String key, String name, long count) {
        if (!name.endsWith(" Shard") || leftOut(name, CatchGroup.of(key))) return;
        counted.claim(ProductNames.shard(name.substring(0, name.length() - " Shard".length())), count);
    }

    /** Sea creatures charge the bottle, so what a full one is worth over an empty one is earned by fishing. */
    private void bottle(Object kind) {
        if (trackers.paused() || !fished(FishingTracker.IDLE)) return;
        for (BottleKind bottle : BottleKind.values()) {
            if (!bottle.id().equals(kind) || !CatchGroup.CREATURES.counted(settings)) continue;
            credit("Charged " + bottle.label(), CatchGroup.CREATURES, 1,
                    loot.value(bottle.fullId()) - loot.value(bottle.emptyId()));
        }
    }

    /**
     * What a Starlyn contest pays, for a player who fished until its end: sea creatures give points like logs do. The
     * rewards are claimed later, all at once, so the bracket line counts and the claimed coupons do not.
     */
    private void contest(TextMatch match) {
        if (!fished(FishingTracker.IDLE) || trackers.paused()) return;
        String sister = match.group("sister");
        String bracket = match.group("bracket");
        reward(sister.toUpperCase(Locale.ROOT) + "_COUPON", sister + "'s Coupon", StarlynPatterns.coupons(bracket));
        reward("ESSENCE_FOREST", "Forest Essence", StarlynPatterns.forestEssence(sister, bracket));
        publish();
    }

    /** Part of the profit, but no catch: no bait earned it and it is no valuable catch. */
    private void reward(String key, String name, int count) {
        if (leftOut(name, CatchGroup.OTHER)) return;
        double unit = loot.value(key);
        if (unknown(prices, unit)) tracker.count(UNPRICED, count);
        add(name, CatchGroup.OTHER, count * unit);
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
        forget();
        String key = TrophyInventory.id(gain.id()).orElse(gain.priceKey());
        if (FishingLoot.kind(key).isEmpty() && FishingLoot.kind(gain.id()).isPresent()) key = gain.id();
        if (since(kept.stash.getOrDefault(key, Instant.MIN), UNSTASHED)) return;
        if (BaitReadings.bait(gain.id()) && unmatched.getOrDefault(key, 0L) <= 0) {
            long back = costs.refund(gain.id(), count);
            if (back > 0) {
                // A catch line that still names it must not count it a second time.
                unmatched.merge(key, -back, Long::sum);
                matched = clock.instant();
                count -= (int) back;
                publish();
                if (count <= 0) return;
            }
        }
        if (FishingLoot.kind(key).isEmpty()) {
            // Returned bait and the one shown beside the rod look like a catch: only what a line named is one.
            count = Math.clamp(unmatched.getOrDefault(key, 0L), 0, count);
            if (count == 0) return;
        }
        if (!inWindow() && !(late(key) && fished(FISHED))) return;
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
        forget();
        matched = clock.instant();
        long before = unmatched.getOrDefault(key, 0L);
        int covered = Math.clamp(chat ? -before : before, 0, count);
        unmatched.put(key, before + (chat ? count : -count));
        if (count <= covered) return;
        double unit = book(key, name, count - covered);
        prune();
        kept.credits.addLast(new Credit(key, name, unit, !chat, clock.instant(), count - covered));
    }

    /** What one counted for, or NaN when it is no part of the profit: then there is nothing to take back either. */
    private double book(String key, String name, int count) {
        CatchGroup group = CatchGroup.of(key);
        if (trackers.paused() || leftOut(name, group)) return Double.NaN;
        double unit = loot.value(key);
        if (unknown(prices, unit)) {
            tracker.count(UNPRICED, count);
            publish();
        }
        credit(name, group, count, unit);
        return unit;
    }

    private boolean leftOut(String name, CatchGroup group) {
        String lower = name.toLowerCase(Locale.ROOT);
        return !group.counted(settings) || leftOut.stream().anyMatch(lower::contains);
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
            if (Double.isNaN(credit.unit)) continue;
            changed = true;
            double coins = Math.min(same * credit.unit, tracker.session("item." + credit.name));
            if (coins > 0) {
                tracker.count(COINS, -coins);
                tracker.count("item." + credit.name, -coins);
                tracker.count(CatchGroup.of(credit.key).counter, -coins);
                costs.earned(-coins);
            } else if (tracker.session(UNPRICED) >= same) {
                tracker.count(UNPRICED, -same);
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

    private void leaveOut() {
        leftOut = Arrays.stream(settings.get(FishingTracker.LEAVE_OUT).toLowerCase(Locale.ROOT).split(","))
                .map(String::strip).filter(part -> !part.isEmpty()).toList();
    }

    private void credit(String name, CatchGroup group, int count, double unit) {
        double amount = count * unit;
        if (!Double.isFinite(amount) || amount <= 0 || leftOut(name, group)) return;
        add(name, group, amount);
        costs.earned(amount);
        publish();
        if (amount > settings.get(FishingTracker.CATCH_VALUE)) {
            triggers.fire(VALUABLE, Map.of("item", name, "count", count, "value", Math.round(amount)));
        }
    }

    private void add(String name, CatchGroup group, double amount) {
        if (!Double.isFinite(amount) || amount <= 0) return;
        tracker.count(COINS, amount);
        tracker.count("item." + name, amount);
        tracker.count(group.counter, amount);
        ranked = -1;
    }

    void publish() {
        hasSpawn();
        boolean counted = settings.get(FishingTracker.BAIT_COSTS);
        if (counted) {
            cost.set(Math.round(costs.session()));
            costRate.set(Math.round(costs.perHour()));
            costUnpriced.set(Math.round(tracker.session(FishingCosts.UNPRICED)));
            baitCost.set(Math.round(tracker.session(BAIT_COST)));
            baitUsed.set(Math.round(tracker.session(BAIT_USED)));
        } else {
            cost.clear();
            costRate.clear();
            costUnpriced.clear();
            baitCost.clear();
            baitUsed.clear();
        }
        // With a catch of unknown value there may be no loss at all.
        var losing = !counted || tracker.session(UNPRICED) > 0 ? Optional.<FishingCosts.Loss>empty() : costs.loss();
        losing.ifPresentOrElse(l -> loss.set(l.bait() + " −" + compact(l.coins())), loss::clear);
        profit.set(Math.round(tracker.session(COINS)));
        rate.set(Math.round(tracker.perHour(COINS)));
        lifetime.set(Math.round(tracker.total(COINS)));
        net.set(Math.round(tracker.session(COINS) - (counted ? costs.session() : 0)));
        netRate.set(Math.round(tracker.perHour(COINS) - (counted ? costs.perHour() : 0)));
        netTotal.set(Math.round(tracker.total(COINS) - (counted ? costs.total() : 0)));
        unpriced.set(Math.round(tracker.session(UNPRICED)));
        if (ranked == tracker.session(COINS)) return;
        ranked = tracker.session(COINS);
        if (ranked == 0) {
            top.clear();
            groups.clear();
        } else {
            groups();
            top.set(tracker.sessionCounters().stream().filter(k -> k.startsWith("item."))
                    .sorted(Comparator.comparingDouble(tracker::session).reversed()
                            .thenComparing(Comparator.naturalOrder()))
                    .limit(3).map(k -> k.substring(5) + " " + compact(Math.round(tracker.session(k))))
                    .collect(Collectors.joining(" \u00B7 ")));
        }
    }

    /** The sums per kind, once there is more than one to compare. */
    private void groups() {
        var sums = Arrays.stream(CatchGroup.values()).filter(group -> tracker.session(group.counter) >= 1)
                .sorted(Comparator.comparingDouble((CatchGroup group) -> tracker.session(group.counter)).reversed())
                .map(group -> group.label + " " + compact(Math.round(tracker.session(group.counter)))).toList();
        if (sums.size() > 1) groups.set(String.join(" \u00B7 ", sums));
        else groups.clear();
    }

    /** {@code +} marks a total that misses catches without an NPC price. With nothing else in it, it is unknown. */
    static String amount(long coins, boolean partial) {
        if (!partial) return compact(coins);
        return coins == 0 ? "no price" : compact(coins) + "+";
    }

    static String compact(long coins) {
        return ShortNumber.of(coins);
    }
}
