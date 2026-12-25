package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.text.ShortNumber;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.FishingPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.SkillXpGained;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayDeque;
import java.util.Locale;
import java.util.List;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Price at catch time. Never revalue old sessions when the market moves. */
final class FishingProfit {
    private static final Id VALUABLE = Id.of("fishing.valuable_catch");
    private static final String COINS = "coins";
    private static final String UNPRICED = "npc_unpriced";
    // Conservative pickup filter. Named chat rewards can identify additional items directly.
    private static final Set<String> LOOT = Set.of(
            "RAW_FISH", "RAW_FISH:1", "RAW_FISH:2", "RAW_FISH:3", "RAW_SALMON", "PUFFERFISH", "CLOWNFISH",
            "PRISMARINE_SHARD", "PRISMARINE_CRYSTALS", "WATER_LILY", "LILY_PAD", "INK_SACK", "INK_SACK:0",
            "SPONGE", "WET_SPONGE", "MAGMA_FISH", "MAGMA_FISH_SILVER", "MAGMA_FISH_GOLD", "MAGMA_FISH_DIAMOND",
            "ENCHANTED_RAW_FISH", "ENCHANTED_RAW_SALMON", "ENCHANTED_PUFFERFISH", "ENCHANTED_CLOWNFISH",
            "ENCHANTED_PRISMARINE_SHARD", "ENCHANTED_PRISMARINE_CRYSTALS", "ENCHANTED_WATER_LILY",
            "ENCHANTED_INK_SACK", "ENCHANTED_SPONGE", "ENCHANTED_WET_SPONGE", "EMPEROR_SKULL",
            "HYDRA_HEAD", "SHREDDER", "YETI_ROD", "DEEP_SEA_ORB", "SHARK_FIN", "NURSE_SHARK_TOOTH",
            "BLUE_SHARK_TOOTH", "TIGER_SHARK_TOOTH", "GREAT_WHITE_SHARK_TOOTH", "WORM_MEMBRANE",
            "FLAMING_HEART", "LAVA_SHELL", "THUNDER_SHARDS", "MAGMA_LORD_FRAGMENT", "RADIOACTIVE_VIAL",
            "CHUM", "FISH_BAIT", "LIGHT_BAIT", "DARK_BAIT", "SPIKED_BAIT", "SPOOKY_BAIT");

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
    private List<String> leftOut = List.of();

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
        leaveOut();
        context.own(settings.onChange(FishingTracker.LEAVE_OUT, ignored -> leaveOut()));
        Values values = context.service(Values.class);
        profit = context.own(values.publish(FishingTracker.PROFIT));
        rate = context.own(values.publish(FishingTracker.PROFIT_PER_HOUR));
        lifetime = context.own(values.publish(FishingTracker.LIFETIME));
        top = context.own(values.publish(FishingTracker.TOP));
        unpriced = context.own(values.publish(FishingTracker.UNPRICED));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), FishingPatterns.CATCH, this::chat));
        context.on(ItemGained.class, this::pickup);
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            stopWatching();
            until = Instant.MIN;
            cast = false;
            ranked = -1;
            unmatched.clear();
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

    private void leaveOut() {
        leftOut = Arrays.stream(settings.get(FishingTracker.LEAVE_OUT).toLowerCase(Locale.ROOT).split(","))
                .map(String::strip).filter(part -> !part.isEmpty()).toList();
    }

    /** A trophy fish is worth the Magmafish it is filleted into. */
    void trophy(String fish, String tier, int count) {
        TrophyCatalog.byName(fish).ifPresent(known -> credit(known.name() + " "
                + tier.charAt(0) + tier.substring(1).toLowerCase(Locale.ROOT), count,
                known.fillet().get(TrophyTier.valueOf(tier).ordinal()) * price(prices, "MAGMA_FISH")));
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
        if (!present && cast) window();
        cast = present;
    }

    private boolean inWindow() {
        return clock.instant().isBefore(until);
    }

    void window() {
        if (!inWindow()) unmatched.clear();
        until = clock.instant().plusSeconds(2);
        activity.run();
    }

    private void chat(TextMatch match) {
        String name = match.group("item").strip();
        if (!SeaCreatureCatalog.catchName(match.text()).isEmpty()) return;
        long count = match.group("count") != null ? match.number("count")
                : match.group("suffix") != null ? match.number("suffix") : 1;
        if (count <= 0 || count > Integer.MAX_VALUE) return;
        window();
        if (name.equalsIgnoreCase("Coins")) {
            credit("Coins", (int) count, 1);
        } else {
            prices.idForName(name).ifPresent(id -> item(id, name, (int) count, true));
        }
    }

    private void pickup(ItemGained gain) {
        if (!inWindow() || gain.count() <= 0) return;
        String key = gain.priceKey();
        if (LOOT.contains(gain.id()) || gain.id().startsWith("TROPHY_FISH_")
                || key.startsWith("BABY_YETI;") || key.startsWith("FLYING_FISH;")
                || key.startsWith("SQUID;") || key.startsWith("MEGALODON;") || unmatched.containsKey(key)) {
            item(key, gain.name(), gain.count(), false);
        }
    }

    // Positive = reported only by chat, negative = only inventory. Match partial stacks either way.
    private void item(String key, String name, int count, boolean chat) {
        long before = unmatched.getOrDefault(key, 0L);
        int covered = Math.clamp(chat ? -before : before, 0, count);
        unmatched.put(key, before + (chat ? count : -count));
        if (count <= covered) return;
        double unit = price(prices, key);
        if (unknown(prices, unit)) {
            tracker.add(UNPRICED, count - covered);
            publish();
        }
        credit(name, count - covered, unit);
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
        if (!leftOut.isEmpty()) {
            String lower = name.toLowerCase(Locale.ROOT);
            for (String part : leftOut) if (lower.contains(part)) return;
        }
        tracker.add(COINS, amount);
        tracker.add("item." + name, amount);
        ranked = -1;
        publish();
        if (amount > settings.get(FishingTracker.CATCH_VALUE)) {
            triggers.fire(VALUABLE, Map.of("item", name, "count", count, "value", Math.round(amount)));
        }
    }

    void publish() {
        hasSpawn();
        profit.set(Math.round(tracker.session(COINS)));
        rate.set(Math.round(tracker.perHour(COINS)));
        lifetime.set(Math.round(tracker.total(COINS)));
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
