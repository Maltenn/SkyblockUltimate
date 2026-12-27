package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SackPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkillXpGained;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@RegisterFeature(id = "foraging.wood_rate", islands = {"hub", "the_park", "foraging_1", "galatea", "torrhus_canyon",
        "foraging_2", "foraging_3", "private_island", "dynamic"})
public final class WoodRate implements Feature {
    private static final String PREFIX = "foraging.wood_rate.";
    public static final Setting<Long> GOAL = Setting.wholeNumber(PREFIX + "goal", 0, 0, 10_000_000).main();
    public static final Setting<String> GOAL_TYPE = Setting.choice(PREFIX + "goal_type", "all",
            Stream.concat(Stream.of("all"), Woods.ALL.stream().map(Woods.Wood::type)).toArray(String[]::new));
    public static final Setting<Boolean> COINS = Setting.toggle(PREFIX + "coins", true);
    public static final Setting<Boolean> XP = Setting.toggle(PREFIX + "xp", true);
    public static final Setting<Boolean> AXE_ONLY = Setting.toggle(PREFIX + "axe_only", true);
    public static final Setting<Boolean> COUNT_SACKS = Setting.toggle(PREFIX + "count_sacks", true);
    public static final Setting<String> PRICE_SOURCE = Setting.choice(PREFIX + "price_source",
            SellSource.AUTO, SellSource.AUTO, "insta_sell", "sell_order", "npc");
    public static final Setting<Long> HUD_ROWS = Setting.wholeNumber(PREFIX + "hud_rows", 3, 0, 9);
    public static final Setting<Long> LIVE_SECONDS = Setting.wholeNumber(PREFIX + "live_seconds", 60, 15, 300);
    public static final Setting<Long> PAUSE_SECONDS = Setting.wholeNumber(PREFIX + "pause_seconds", 20, 5, 180);
    public static final Setting<Boolean> AXE_GUARD = Setting.toggle(PREFIX + "axe_guard", true).more();
    public static final Setting<Long> GUARD_SECONDS = Setting.wholeNumber(PREFIX + "guard_seconds", 15, 0, 120);
    public static final Setting<Long> MILESTONE_EVERY = Setting.wholeNumber(PREFIX + "milestone_every", 0, 0, 1_000_000);
    public static final Setting<Boolean> MILESTONE_CHAT = Setting.toggle(PREFIX + "milestone_chat", false).more();

    public static final ValueKey<String> WOOD_TYPE = ValueKey.of("foraging.wood_type", String.class);
    public static final ValueKey<String> WOOD_PRICE_SOURCE = ValueKey.of("foraging.wood_price_source", String.class);
    public static final ValueKey<Long> LOGS_SESSION = ValueKey.of("foraging.logs_session", Long.class);
    public static final ValueKey<Long> LOGS_PER_HOUR = ValueKey.of("foraging.logs_per_hour", Long.class);
    public static final ValueKey<Long> LOGS_PER_HOUR_LIVE = ValueKey.of("foraging.logs_per_hour_live", Long.class);
    public static final ValueKey<Long> WOOD_COINS_PER_HOUR = ValueKey.of("foraging.wood_coins_per_hour", Long.class);
    public static final ValueKey<Long> XP_SESSION = ValueKey.of("foraging.xp_session", Long.class);
    public static final ValueKey<Long> XP_PER_HOUR = ValueKey.of("foraging.xp_per_hour", Long.class);
    public static final ValueKey<Long> WOOD_GOAL_SECONDS = ValueKey.of("foraging.wood_goal_seconds", Long.class);
    public static final ValueKey<Boolean> WOOD_PAUSED = ValueKey.of("foraging.wood_paused", Boolean.class);
    public static final ValueKey<Double> XP_PER_LOG = ValueKey.of("foraging.xp_per_log", Double.class);
    public static final ValueKey<Double> LOGS_PER_TREE = ValueKey.of("foraging.logs_per_tree", Double.class);

    record Keys(ValueKey<Long> session, ValueKey<Long> rate, ValueKey<Long> live) {}
    static final Map<String, Keys> KEYS = Woods.ALL.stream().map(Woods.Wood::type).collect(
            Collectors.toUnmodifiableMap(type -> type, type -> new Keys(
                    ValueKey.of("foraging.logs_session_" + type, Long.class),
                    ValueKey.of("foraging.logs_per_hour_" + type, Long.class),
                    ValueKey.of("foraging.logs_per_hour_live_" + type, Long.class))));

    private static final Id GAIN = Id.of("foraging.logs_gained");
    private static final Id MILESTONE = Id.of("foraging.wood_milestone");
    private static final Id REACHED = Id.of("foraging.wood_goal");
    private static final Id PAUSED = Id.of("foraging.wood_paused");

    private record Outputs(ValuePublisher<Long> session, ValuePublisher<Long> rate, ValuePublisher<Long> live) {}
    private record Batch(long start, long count, String source, long session) {}
    private final Map<String, Outputs> outputs = new HashMap<>();
    private final Map<String, Batch> pending = new LinkedHashMap<>();
    /** Hotbar and main storage: see {@link InventorySnapshot}. */
    private static final int SLOTS = 36;
    /** A sack message can come this many seconds after what it sums up. */
    private static final long SACK_LAG = 5;
    private final SkyblockItem[] stacks = new SkyblockItem[SLOTS];
    private final Woods.Hit[] hits = new Woods.Hit[SLOTS];
    /** Logs by wood, in the order of {@link Woods#ALL}: now, and when the ledger last looked. */
    private final long[] reading = new long[Woods.ALL.size()], held = new long[Woods.ALL.size()];
    /** Whether this ledger has seen {@link #held}. */
    private boolean counted;
    /** A menu was open since the last reading, which waits until menus are closed: new logs came out of it. */
    private boolean menuSeen;
    /** That menu was one of the sacks. */
    private boolean sacksSeen;
    /** When the Bazaar was last open: what is claimed there can go straight to the sacks, also right before a warp. */
    private static final AcrossWarps<AtomicLong> BAZAAR = new AcrossWarps<>(() -> new AtomicLong(Long.MIN_VALUE));
    private AtomicLong bazaar;
    private WoodLedger ledger = new WoodLedger();
    private boolean running;
    private Values values;
    private Settings settings;
    private Prices prices;
    private SkyblockState state;
    private InstantSource clock;
    private Trackers trackers;
    private Tracker tracker;
    private Triggers triggers;
    private Alerts alerts;
    private ValuePublisher<WoodCard> card;
    private ValuePublisher<String> woodType;
    private ValuePublisher<String> woodPriceSource;
    private ValuePublisher<Long> logsSession;
    private ValuePublisher<Long> logsPerHour;
    private ValuePublisher<Long> logsPerHourLive;
    private ValuePublisher<Long> woodCoinsPerHour;
    private ValuePublisher<Long> xpSession;
    private ValuePublisher<Long> xpPerHour;
    private ValuePublisher<Long> woodGoalSeconds;
    private ValuePublisher<Boolean> woodPaused;
    private ValuePublisher<Double> xpPerLog;
    private ValuePublisher<Double> logsPerTree;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        state = context.service(SkyblockState.class);
        clock = context.service(InstantSource.class);
        bazaar = BAZAAR.of(values);
        trackers = context.service(Trackers.class);
        tracker = trackers.tracker(Id.of("foraging_wood"));
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        card = context.own(values.publish(WoodCard.KEY));
        woodType = context.own(values.publish(WOOD_TYPE));
        woodPriceSource = context.own(values.publish(WOOD_PRICE_SOURCE));
        logsSession = context.own(values.publish(LOGS_SESSION));
        logsPerHour = context.own(values.publish(LOGS_PER_HOUR));
        logsPerHourLive = context.own(values.publish(LOGS_PER_HOUR_LIVE));
        woodCoinsPerHour = context.own(values.publish(WOOD_COINS_PER_HOUR));
        xpSession = context.own(values.publish(XP_SESSION));
        xpPerHour = context.own(values.publish(XP_PER_HOUR));
        woodGoalSeconds = context.own(values.publish(WOOD_GOAL_SECONDS));
        woodPaused = context.own(values.publish(WOOD_PAUSED));
        xpPerLog = context.own(values.publish(XP_PER_LOG));
        logsPerTree = context.own(values.publish(LOGS_PER_TREE));
        KEYS.forEach((type, keys) -> outputs.put(type, new Outputs(context.own(values.publish(keys.session())),
                context.own(values.publish(keys.rate())), context.own(values.publish(keys.live())))));
        context.own(context.service(Hud.class).add(WoodCard.widget()));
        context.own(values.observe(SkyblockValues.ISLAND, island -> travel()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, profile -> {
            pending.clear();
            travel();
        }));
        context.own(values.observe(TreeProgress.SESSION, trees -> publish()));
        context.own(values.observe(TreeProgress.TYPE, type -> guard()));
        context.own(values.observe(SkyblockValues.HELD_ITEM, item -> guard()));
        context.own(settings.onChange(AXE_GUARD, enabled -> guard()));
        context.own(settings.onChange(GUARD_SECONDS, seconds -> configure()));
        context.own(settings.onChange(LIVE_SECONDS, seconds -> configure()));
        context.own(settings.onChange(PAUSE_SECONDS, seconds -> configure()));
        context.own(settings.onChange(PRICE_SOURCE, source -> publish()));
        context.own(settings.onChange(GOAL, goal -> publish()));
        context.own(settings.onChange(GOAL_TYPE, type -> publish()));
        context.own(settings.onChange(HUD_ROWS, rows -> publish()));
        context.own(settings.onChange(AXE_ONLY, enabled -> publish()));
        context.own(settings.onChange(COINS, enabled -> publish()));
        context.own(settings.onChange(XP, enabled -> publish()));
        context.on(PricesUpdated.class, event -> {
            if (event.source() == PricesUpdated.Source.VALUATION) publish();
        });
        context.on(SkillXpGained.class, event -> {
            if (!event.skill().equalsIgnoreCase("Foraging")) return;
            ledger.xp(clock.millis());
            tracker.count("xp", event.gained());
            publish();
        });
        context.on(MenuChanged.class, event -> {
            menuSeen |= event.menu().isPresent();
            var menu = event.menu().or(event::previous);
            sacksSeen |= menu.filter(open -> open.type().equals("sack")).isPresent();
            // Its order list has no type of its own.
            if (menu.filter(open -> open.type().startsWith("bazaar") || open.title().contains("Bazaar")).isPresent()) {
                bazaar.set(clock.millis());
            }
        });
        context.on(InventorySnapshot.class, this::inventory);
        context.on(ChatReceived.class, this::sacks);
        context.scheduler().every(20, () -> {
            if (running || !pending.isEmpty() || values.get(LOGS_SESSION).orElse(0L) > 0
                    || tracker.session("xp") > 0 || values.get(XP_SESSION).orElse(0L) > 0) publish();
        });
        context.own(() -> flush(Long.MAX_VALUE));
        travel();
    }

    private void travel() {
        ledger = new WoodLedger();
        counted = false;
        running = false;
        guard();
        configure();
    }

    private void configure() {
        ledger.configure(settings.get(GUARD_SECONDS), settings.get(LIVE_SECONDS), settings.get(PAUSE_SECONDS));
        publish();
    }

    private void guard() {
        boolean axe = settings.get(AXE_GUARD)
                && values.get(SkyblockValues.HELD_ITEM).filter(item -> "AXE".equals(item.type())).isPresent();
        ledger.chopping(axe || values.get(TreeProgress.TYPE).isPresent(), clock.millis());
    }

    private void inventory(InventorySnapshot snapshot) {
        // A stack stays the same object until it changes, so only a changed one is looked up.
        var slots = snapshot.slots();
        boolean menu = menuSeen, stored = sacksSeen;
        menuSeen = sacksSeen = false;
        Arrays.fill(reading, 0);
        for (int slot = 0; slot < SLOTS; slot++) {
            var item = slots.get(slot);
            if (item != stacks[slot]) {
                stacks[slot] = item;
                hits[slot] = item == null ? null
                        : Woods.byId(item.id()).or(() -> Woods.byId(prices.priceKey(item))).orElse(null);
            }
            var hit = hits[slot];
            if (hit != null) reading[Woods.ALL.indexOf(hit.wood())] += hit.logs(item.count());
        }
        if (counted && Arrays.equals(reading, held)) return;
        counted = true;
        System.arraycopy(reading, 0, held, 0, held.length);
        var totals = new LinkedHashMap<String, Long>();
        for (int i = 0; i < reading.length; i++) {
            if (reading[i] != 0) totals.put(Woods.ALL.get(i).type(), reading[i]);
        }
        count(ledger.inventory(totals, clock.millis(), menu, stored), "inventory");
    }

    private void sacks(ChatReceived chat) {
        if (!settings.get(COUNT_SACKS) || chat.hover().isEmpty() || !ledger.sackGate(clock.millis())) return;
        var summary = state.compiled(SackPatterns.SUMMARY).matcher(chat.text());
        if (!summary.matches()) return;
        long since = clock.millis() - (Long.parseLong(summary.group("seconds")) + SACK_LAG) * 1000;
        if (bazaar.get() >= since) return;
        var net = new LinkedHashMap<String, Long>();
        var pattern = state.compiled(SackPatterns.ROW);
        for (String part : chat.hover()) {
            for (String line : part.split("\n")) {
                var row = pattern.matcher(line);
                if (!row.matches()) continue;
                String name = row.group("item").strip();
                long delta = Long.parseLong(row.group("delta").replace(",", ""));
                Woods.byName(name).or(() -> prices.idForName(name).flatMap(Woods::byId))
                        .ifPresent(hit -> hit.add(net, delta));
            }
        }
        count(ledger.sack(net, since), "sacks");
    }

    private void count(Map<String, Long> gains, String source) {
        if (gains.isEmpty() || trackers.paused()) return;
        long now = clock.millis();
        if (tracker.session("logs") == 0) clearSession();
        flush(now);
        String sold = SellSource.of(settings, PRICE_SOURCE, prices);
        for (var entry : gains.entrySet()) {
            String type = entry.getKey();
            long amount = entry.getValue();
            long before = progress(type);
            String target = settings.get(GOAL_TYPE);
            long oldGoal = progress(target);
            tracker.count("logs", amount);
            tracker.count(Woods.counter(type), amount);
            // At the price of this moment: the Earnings card adds up days and weeks over every wood.
            price(Woods.byType(type).baseId(), sold).ifPresent(each -> tracker.count("coins", amount * each));
            tracker.setLabel("wood_type", type);
            ledger.record(type, amount, now);
            pending.merge(type, new Batch(now, amount, source, progress(type)),
                    (old, next) -> new Batch(old.start(), old.count() + next.count(), source, next.session()));
            publish();

            long every = settings.get(MILESTONE_EVERY);
            if (every > 0) {
                for (long mark = (before / every + 1) * every; mark <= before + amount; mark += every) {
                    triggers.fire(MILESTONE, Map.of("type", type, "session", mark));
                    if (settings.get(MILESTONE_CHAT)) alerts.chat(WoodCard.name(type) + " · " + mark + " logs");
                }
            }
            long goal = settings.get(GOAL);
            if (oldGoal < goal && progress(target) >= goal) {
                triggers.fire(REACHED, Map.of("type", target, "session", progress(target),
                        "seconds", tracker.activeTime().toSeconds()));
            }
        }
    }

    private void clearSession() {
        pending.clear();
        running = false;
        ledger.clearLive();
        woodType.clear();
    }

    private void flush(long now) {
        pending.entrySet().removeIf(entry -> {
            Batch batch = entry.getValue();
            if (now - batch.start() < 1000) return false;
            triggers.fire(GAIN, Map.of("type", entry.getKey(), "count", batch.count(),
                    "source", batch.source(), "session", batch.session()));
            return true;
        });
    }

    private long progress(String type) {
        return (long) tracker.session(Woods.counter(type));
    }

    private OptionalDouble price(String id, String source) {
        var bazaar = switch (source) {
            case "insta_sell" -> prices.bazaarSell(id);
            case "sell_order" -> prices.bazaarBuy(id);
            default -> OptionalDouble.empty();
        };
        return bazaar.isPresent() ? bazaar : SellSource.npc(prices, id);
    }

    private void publish() {
        long now = clock.millis();
        long total = progress("all");
        if (total == 0) clearSession();
        else tracker.label("wood_type").ifPresent(woodType::set);
        logsSession.set(total);
        long hourly = Math.round(tracker.perHour("logs"));
        logsPerHour.set(hourly);
        var live = ledger.liveTotal(now);
        live.ifPresentOrElse(logsPerHourLive::set, logsPerHourLive::clear);
        boolean paused = total > 0 && live.isEmpty();
        woodPaused.set(paused);

        double earned = tracker.session("xp");
        xpSession.set(Math.round(earned));
        xpPerHour.set(Math.round(tracker.perHour("xp")));
        if (earned > 0 && total > 0) xpPerLog.set(earned / total);
        else xpPerLog.clear();
        long galatea = progress("fig") + progress("mangrove") + progress("helix");
        long trees = values.get(TreeProgress.SESSION).orElse(0L);
        if (trees > 0 && galatea > 0) logsPerTree.set((double) galatea / trees);
        else logsPerTree.clear();

        String source = SellSource.of(settings, PRICE_SOURCE, prices);
        woodPriceSource.set(source);
        double coins = 0;
        boolean priced = false;
        boolean partial = false;
        for (var wood : Woods.ALL) {
            var out = outputs.get(wood.type());
            long count = progress(wood.type());
            double rate = count == 0 ? 0 : tracker.perHour(wood.counter());
            out.session().set(count);
            out.rate().set(Math.round(rate));
            ledger.live(wood.type(), now).ifPresentOrElse(out.live()::set, out.live()::clear);
            if (count == 0) continue;
            var unit = price(wood.baseId(), source);
            if (unit.isPresent()) {
                coins += rate * unit.getAsDouble();
                priced = true;
            } else if (source.equals("npc")) {
                partial = true;
            }
        }
        if (priced) woodCoinsPerHour.set(Math.round(coins));
        else woodCoinsPerHour.clear();

        String target = settings.get(GOAL_TYPE);
        long goal = settings.get(GOAL);
        long current = progress(target);
        double pace = tracker.perHour(Woods.counter(target));
        if (goal > current && pace > 0) woodGoalSeconds.set((long) Math.ceil((goal - current) * 3600 / pace));
        else woodGoalSeconds.clear();
        if (total > 0) card.set(new WoodCard(settings.get(HUD_ROWS), settings.get(AXE_ONLY),
                settings.get(COINS), partial, settings.get(XP), target, goal, current));
        else card.clear();

        flush(now);
        if (running && paused && tracker.activeTime().toSeconds() >= 60) {
            triggers.fire(PAUSED, Map.of("logs_per_hour", hourly, "session", total));
        }
        running = live.isPresent();
    }
}
