package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.text.ShortNumber;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.item.ItemLost;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.FishingPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SackPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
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
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Price at catch time. Never revalue old sessions when the market moves. */
final class FishingProfit {
    private static final Id VALUABLE = Id.of("fishing.valuable_catch");
    private static final String COINS = "coins";
    private static final String UNPRICED = "npc_unpriced";
    static final Id TRACKER = Id.of("fishing_profit");
    static final String BAIT_USED = "bait_used";
    static final String BAIT_COST = "bait_cost";
    /** Menus that can put items into a sack, besides every menu we do not know (docs/game-state.md). */
    private static final Set<String> SACK_MENUS = Set.of("sack", "stash", "craft_item", "quick_crafting",
            "bazaar_category", "bazaar_item");
    /** The sack summary often comes after the warp away from the spot. */
    private static final AcrossWarps<LootSacks> SACKS = new AcrossWarps<>(LootSacks::new);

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
    private final ValuePublisher<Long> baitCost;
    private final ValuePublisher<Long> baitUsed;
    private final ValuePublisher<Long> net;
    private final ValuePublisher<Long> netRate;
    private final SkyblockState state;
    private final LootSacks sacks;
    private final Runnable activity;
    private double ranked = -1;
    private final Map<String, Long> unmatched = new HashMap<>();
    private Instant until = Instant.MIN;
    private record Compacted(Instant at, int count) {}
    /** By the product's name, what last left the inventory that a compactor can make it from. */
    private final Map<String, Compacted> compacted = new HashMap<>();
    private final FeatureContext context;
    private record Spawn(String name, Instant expires) {}
    private final ArrayDeque<Spawn> pending = new ArrayDeque<>();
    private final Set<Integer> deaths = new HashSet<>();
    private final Mobs mobs;
    private Subscription watch;
    private boolean cast;
    private List<String> leftOut = List.of();
    private boolean open;

    FishingProfit(FeatureContext context, Runnable activity) {
        this.activity = activity;
        this.context = context;
        mobs = context.service(Mobs.class);
        context.own(this::stopWatching);
        context.on(MobsUpdated.class, this::deaths);
        prices = context.service(Prices.class);
        tracker = context.service(Trackers.class).tracker(TRACKER);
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
        baitCost = context.own(values.publish(FishingTracker.BAIT_COST));
        baitUsed = context.own(values.publish(FishingTracker.BAIT_USED));
        net = context.own(values.publish(FishingTracker.NET));
        netRate = context.own(values.publish(FishingTracker.NET_PER_HOUR));
        context.own(settings.onChange(FishingTracker.BAIT_COSTS, ignored -> publish()));
        state = context.service(SkyblockState.class);
        sacks = SACKS.of(values);
        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), FishingPatterns.CATCH, this::chat));
        context.own(chat.on(context.featureId(), AreaPatterns.DROP, this::drop));
        context.own(chat.on(context.featureId(), SackPatterns.SUPERCRAFTED,
                craft -> sacks.crafted(craft.group("item"), clock.instant())));
        context.on(ItemGained.class, this::pickup);
        context.on(ItemLost.class, this::lost);
        context.on(ChatReceived.class, this::sacks);
        // The event also comes when it closes, so the time stands at the last moment it was open.
        context.on(MenuChanged.class, event -> sackMenu(event.menu().orElse(null)));
        context.own(tracker.onReset(this::publish));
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
        sacks.fished(clock.instant());
        activity.run();
    }

    private void chat(TextMatch match) {
        String name = match.group("item").strip();
        if (!SeaCreatureCatalog.catchName(match.text()).isEmpty()) return;
        long count = match.group("count") != null ? match.number("count")
                : match.group("suffix") != null ? match.number("suffix") : 1;
        if (count <= 0 || count > Integer.MAX_VALUE) return;
        // A lasso or a net says "You caught a Birries Shard!" too. Only what the rod brought up is fishing.
        if ((name.endsWith(" Shard") || name.endsWith(" Shards")) && !match.text().contains(" CATCH! ")
                && !inWindow() && !hasSpawn()) return;
        window();
        if (name.equalsIgnoreCase("Coins")) {
            credit("Coins", (int) count, 1);
        } else {
            // "You caught x2 Loch Emperor Shards!"
            String one = name.endsWith(" Shards") ? name.substring(0, name.length() - 1) : name;
            FishingLoot.byName(one).map(FishingLoot.Item::key).or(() -> prices.idForName(one))
                    .ifPresent(id -> item(id, one, (int) count, true));
        }
    }

    /** "RARE DROP! Thunder Shard" goes to the Hunting Box, and some drops go to a sack without a word in its summary. */
    private void drop(TextMatch match) {
        if (!inWindow() && !hasSpawn()) return;
        long count = match.group("count") == null ? 1 : match.number("count");
        var item = FishingLoot.byName(match.group("item").strip()).orElse(null);
        if (item == null || count <= 0 || count > 1_000) return;
        window();
        item(item.key(), item.name(), (int) count, true);
    }

    private void sackMenu(Menu menu) {
        if (menu != null) open = !menu.known() || SACK_MENUS.contains(menu.type());
        if (open) sacks.menu(clock.instant());
        if (menu == null) open = false;
    }

    private void sacks(ChatReceived line) {
        if (!line.text().startsWith("[Sacks]") || line.hover().isEmpty()) return;
        if (open) sacks.menu(clock.instant());
        for (var gain : sacks.read(line, state::compiled, clock.instant())) {
            book(gain.item().key(), gain.item().name(), gain.count());
        }
    }

    private void lost(ItemLost loss) {
        var item = FishingLoot.find(loss.priceKey(), loss.id(), loss.name()).orElse(null);
        if (item == null) return;
        Instant now = clock.instant();
        if (!item.compactsTo().isEmpty()) {
            compacted.put(item.compactsTo().toLowerCase(Locale.ROOT), new Compacted(now, loss.count()));
        }
        sacks.left(item.key(), loss.count(), now);
    }

    /** Whether a Personal Compactor made these: what they are made of left the inventory in the same tick. */
    private boolean compacted(FishingLoot.Item item, int count, Instant at) {
        var from = compacted.get(item.name().toLowerCase(Locale.ROOT));
        return from != null && from.count() > count && Duration.between(from.at(), at).abs().toMillis() < 50;
    }

    private void pickup(ItemGained gain) {
        if (!inWindow() || gain.count() <= 0) return;
        var known = FishingLoot.find(gain.priceKey(), gain.id(), gain.name()).orElse(null);
        String key = known == null ? gain.priceKey() : known.key();
        if (known != null && FishingLoot.product(known.name())) {
            // Gains and losses of a tick come in any order, so look when all of them are here.
            Instant at = clock.instant();
            context.scheduler().after(1, () -> {
                if (!compacted(known, gain.count(), at)) item(key, gain.name(), gain.count(), false);
            });
            return;
        }
        if (known != null || unmatched.containsKey(key)) item(key, gain.name(), gain.count(), false);
    }

    // Positive = reported only by chat, negative = only inventory. Match partial stacks either way.
    private void item(String key, String name, int count, boolean chat) {
        long before = unmatched.getOrDefault(key, 0L);
        int covered = Math.clamp(chat ? -before : before, 0, count);
        unmatched.put(key, before + (chat ? count : -count));
        if (chat) sacks.named(key, count - covered, clock.instant());
        else {
            sacks.arrived(key, covered);
            sacks.held(key, count, clock.instant());
        }
        if (count > covered) book(key, name, count - covered);
    }

    private void book(String key, String name, int count) {
        double unit = worth(key);
        if (unknown(prices, unit)) {
            tracker.add(UNPRICED, count);
            publish();
        }
        credit(name, count, unit);
    }

    /** Trophies are worth what they are traded in for, when that is more than they sell for. */
    private double worth(String key) {
        var item = FishingLoot.find(key, key, key).orElse(null);
        if (item != null && item.npcOnly()) return prices.npcSell(key).orElse(0);
        double own = price(prices, key);
        return item == null || item.worthCount() == 0 ? own
                : Math.max(own, item.worthCount() * price(prices, item.worthId()));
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
        double cost = settings.get(FishingTracker.BAIT_COSTS) ? Math.max(0, tracker.session(BAIT_COST)) : 0;
        if (settings.get(FishingTracker.BAIT_COSTS)) {
            baitCost.set(Math.round(cost));
            baitUsed.set(Math.round(tracker.session(BAIT_USED)));
        } else {
            baitCost.clear();
            baitUsed.clear();
        }
        net.set(Math.round(tracker.session(COINS) - cost));
        netRate.set(Math.round(tracker.perHour(COINS) - (cost > 0 ? tracker.perHour(BAIT_COST) : 0)));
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
