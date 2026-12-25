package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@RegisterFeature(id = "everyday.pickup_log")
public final class PickupLog implements Feature {
    private static final String ID = "everyday.pickup_log";
    public static final Setting<Long> LIFETIME = Setting.wholeNumber(ID + ".lifetime", 8, 2, 60);
    public static final Setting<Long> ROWS = Setting.wholeNumber(ID + ".rows", 8, 1, 20);
    public static final Setting<Boolean> SACKS = Setting.toggle(ID + ".sacks", true);
    /** Shards that go straight into the Hunting Box, as the shard tracker hears them. */
    public static final Setting<Boolean> SHARDS = Setting.toggle(ID + ".shards", true);
    public static final Setting<Boolean> COINS = Setting.toggle(ID + ".coins", true);
    public static final Setting<Boolean> REMOVED = Setting.toggle(ID + ".removed", true);
    public static final Setting<Boolean> SESSION = Setting.toggle(ID + ".session", true);
    public static final Setting<String> PRICE = Setting.choice(ID + ".price", "market", "market", "npc");
    public static final Setting<Long> MIN_VALUE = Setting.wholeNumber(ID + ".min_value", 0, 0, 1_000_000_000);
    public static final Setting<Long> ALERT_VALUE = Setting.wholeNumber(ID + ".alert_value", 0, 0, 1_000_000_000);
    public static final Setting<String> IGNORE = Setting.text(ID + ".ignore", "SKYBLOCK_MENU");

    static final ValueKey<String> LAST_ITEM = ValueKey.of("pickup.last_item", String.class);
    static final ValueKey<String> LAST_ID = ValueKey.of("pickup.last_item_id", String.class);
    static final ValueKey<Long> LAST_COUNT = ValueKey.of("pickup.last_count", Long.class);
    static final ValueKey<Double> LAST_VALUE = ValueKey.of("pickup.last_value", Double.class);
    static final ValueKey<Double> WINDOW = ValueKey.of("pickup.window_value", Double.class);
    static final ValueKey<Double> TOTAL = ValueKey.of("pickup.session_value", Double.class);
    static final ValueKey<Double> RATE = ValueKey.of("pickup.value_per_hour", Double.class);
    static final ValueKey<Long> ITEMS = ValueKey.of("pickup.session_items", Long.class);
    static final ValueKey<PickupDisplay.Panel> PANEL = ValueKey.of("pickup.panel", PickupDisplay.Panel.class);

    private ValuePublisher<String> lastItem, lastId;
    private ValuePublisher<Long> lastCount, items;
    private ValuePublisher<Double> lastValue, window, total, rate;
    private ValuePublisher<PickupDisplay.Panel> panel;
    private Settings settings;
    private InstantSource clock;
    private PickupBook book;
    private final ShardPickups shards = new ShardPickups();
    private Prices prices;
    private Tracker tracker;
    private Triggers triggers;
    private Set<String> ignored;
    private boolean active;
    private static final long COINS_MS = 2_000;
    private long coinsWaiting;
    private long coinsAt;
    private long coinsShown;
    /** When an item last changed the list. */
    private long itemAt = Long.MIN_VALUE / 2;
    private String profile;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        for (var setting : List.of(LIFETIME, ROWS, SACKS, SHARDS, COINS, REMOVED, SESSION, PRICE, MIN_VALUE, ALERT_VALUE)) {
            settings.get(setting);
        }
        ignore(settings.get(IGNORE));
        context.own(settings.onChange(IGNORE, this::ignore));
        clock = context.service(InstantSource.class);
        prices = context.service(Prices.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        context.own(tracker.onReset(this::clear));
        triggers = context.service(Triggers.class);
        Values values = context.service(Values.class);
        lastItem = context.own(values.publish(LAST_ITEM));
        lastId = context.own(values.publish(LAST_ID));
        lastCount = context.own(values.publish(LAST_COUNT));
        lastValue = context.own(values.publish(LAST_VALUE));
        window = context.own(values.publish(WINDOW));
        total = context.own(values.publish(TOTAL));
        rate = context.own(values.publish(RATE));
        items = context.own(values.publish(ITEMS));
        panel = context.own(values.publish(PANEL));
        book = new PickupBook(clock.millis());
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> travel()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> travel()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            // Empty means the connection changed (every warp). The tracker clears its session on a switch.
            if (id.isPresent()) identify(id.get());
        }));
        context.on(ProfileChanged.class, change -> {
            if (change.previous().isPresent()) reset();
        });
        profile = values.get(SkyblockValues.PROFILE_ID).orElse(null);
        resume();
        context.scheduler().every(10, this::showCoins);
        var menu = new MenuCoins();
        context.on(MenuChanged.class, e -> menu.menu(e.menu().isPresent(), clock.millis()));
        context.on(PurseChanged.class, e -> {
            if (settings.get(COINS) && menu.found(e.difference(), clock.millis())) coins(e.difference());
        });
        context.on(ItemGained.class, e -> inventory(e.priceKey(), e.id(), e.name(), e.count()));
        context.on(ItemLost.class, e -> inventory(e.priceKey(), e.id(), e.name(), -e.count()));
        context.on(InventoryShifted.class, e -> e.net().forEach((key, n) ->
                change(key, key, "", n, PickupBook.Source.SHIFT)));
        context.own(triggers.listen(Id.of("foraging.shard_gained"), this::boxed));
        context.own(triggers.listen(Id.of("foraging.shard_sent"), data -> {
            if (data.get("name") instanceof String name && data.get("count") instanceof Number count) {
                shards.sent(shard(name), count.longValue(), clock.millis());
            }
        }));
        SkyblockState state = context.service(SkyblockState.class);
        context.on(ChatReceived.class, chat -> {
            if (!settings.get(SACKS)) return;
            // One change per item and message (#506): compaction removes and adds in one update.
            List<SackRows.Row> rows = SackRows.parse(chat, state::compiled).netted();
            for (var row : rows) {
                var id = SackRows.id(row.name(), prices);
                change(id.orElse(row.name()), id.orElse(""), row.name(), row.delta(),
                        SackRows.compacted(row, rows) ? PickupBook.Source.COMPACTED : PickupBook.Source.SACK);
            }
        });
        context.scheduler().every(20, this::refresh);
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("Pickups")
                .placement(Placement.below(Id.of("everyday.coin_tracker"), 4))
                .show(Show.WHEN_ACTIVE).happening(v -> v.get(PANEL).map(p -> !p.rows().isEmpty()).orElse(false))
                .activity(PANEL).content(new PickupDisplay()::draw).preview(PANEL, PickupDisplay.preview()).build()));
    }

    private void ignore(String csv) {
        ignored = Arrays.stream(csv.toUpperCase(Locale.ROOT).split(",")).map(String::strip)
                .filter(s -> !s.isEmpty()).collect(Collectors.toUnmodifiableSet());
    }

    private void travel() {
        book.travel(clock.millis());
        refresh();
    }

    private void identify(String id) {
        if (id.equals(profile)) return;
        if (profile != null) reset();
        else {
            clear();
            resume();
        }
        profile = id;
    }

    /** The session outlives the restart on a warp. */
    private void resume() {
        if (tracker.sessionCounters().isEmpty()) return;
        active = true;
        refresh();
    }

    private void reset() {
        book = new PickupBook(clock.millis());
        shards.clear();
        tracker.resetSession();
        clear();
    }

    private void clear() {
        active = false;
        coinsWaiting = 0;
        itemAt = Long.MIN_VALUE / 2;
        for (var publisher : List.of(lastItem, lastId, lastCount, lastValue, window, total, rate, items, panel)) {
            publisher.clear();
        }
    }

    private static String shard(String name) {
        String plain = name.strip().toLowerCase(Locale.ROOT);
        return plain.endsWith(" shard") ? plain.substring(0, plain.length() - 6) : plain;
    }

    private void inventory(String key, String id, String name, long delta) {
        // The game's own id says only that it is a shard, not which one.
        if (settings.get(SHARDS) && (id.equals("ATTRIBUTE_SHARD") || id.startsWith("SHARD"))) {
            long now = clock.millis();
            delta = delta > 0 ? shards.gained(ShardPickups.Way.BAG, shard(name), delta, now)
                    : -shards.lost(shard(name), -delta, now);
            if (delta == 0) return;
            // Else two kinds of shards are one row without a price.
            var product = prices.idForName(name);
            if (product.isPresent()) key = id = product.get();
        }
        change(key, id, name, delta, PickupBook.Source.INVENTORY);
    }

    private void boxed(Map<String, Object> data) {
        // A fusion only turns shards of the box into another one.
        if (!settings.get(SHARDS) || "fusion".equals(data.get("source"))) return;
        if (data.get("name") instanceof String name && data.get("id") instanceof String id
                && data.get("count") instanceof Number count) {
            long fresh = shards.gained(ShardPickups.Way.BOX, shard(name), count.longValue(), clock.millis());
            if (fresh > 0) change(id, id, name + " Shard", fresh, PickupBook.Source.BOX);
        }
    }

    private long lifetime() {
        return settings.get(LIFETIME) * 1000;
    }

    private void change(String key, String id, String name, long delta, PickupBook.Source source) {
        double price = 0;
        if (!id.isEmpty() && source != PickupBook.Source.SHIFT) {
            price = settings.get(PRICE).equals("npc") ? prices.npcSell(id).orElse(0)
                    : prices.worthOf(key).orElseGet(() -> key.equals(id) ? 0 : prices.npcSell(id).orElse(0));
        }
        boolean left = ignored.contains(name.toUpperCase(Locale.ROOT)); // Players write names, not ids.
        var result = book.accept(clock.millis(), new PickupBook.Change(key, id, name, delta, source, price),
                lifetime(), left ? Set.of(id) : ignored);
        long count = result.remaining();
        tracker.add("items", result.gainedDelta());
        tracker.add("net", result.valueDelta());
        if (count == 0) {
            if (source != PickupBook.Source.SHIFT) refresh();
            return;
        }
        active = true;
        itemAt = clock.millis();
        double value = price * count;
        lastItem.set(name);
        lastId.set(id);
        lastCount.set(count);
        if (price > 0) lastValue.set(value);
        else lastValue.clear();
        refresh();
        if (count < 0 && !settings.get(REMOVED)) return;
        Map<String, Object> fields = Map.of("item_id", id, "item", name, "count", count, "value", value,
                "source", switch (source) {
                    case SACK -> "sacks";
                    case BOX -> "hunting_box";
                    default -> "inventory";
                });
        triggers.fire(Id.of(count > 0 ? "pickup.item" : "pickup.lost"), fields);
        long threshold = settings.get(ALERT_VALUE);
        if (count > 0 && threshold > 0 && value >= threshold) triggers.fire(Id.of("pickup.valuable"), fields);
    }

    /** Coins from mobs, bounties and the like. They count at once and join the card with {@link #showCoins}. */
    private void coins(long found) {
        tracker.add("net", found);
        coinsWaiting += found;
        coinsAt = clock.millis();
    }

    /** The purse moves every second while farming: coins never open the card and change it every two seconds at most. */
    private void showCoins() {
        if (coinsWaiting == 0) return;
        long now = clock.millis();
        if (now - itemAt > lifetime()) {
            if (now - coinsAt > lifetime()) coinsWaiting = 0;
            return;
        }
        if (now - coinsShown < COINS_MS) return;
        coinsShown = now;
        long found = coinsWaiting;
        coinsWaiting = 0;
        book.accept(now, new PickupBook.Change(PickupDisplay.COINS, PickupDisplay.COINS, "Coins",
                found, PickupBook.Source.COINS, 1), lifetime(), ignored);
        refresh();
    }

    private void refresh() {
        if (!active) return;
        var rows = book.rows(clock.millis(), lifetime(), settings.get(ROWS).intValue(),
                settings.get(REMOVED), settings.get(MIN_VALUE));
        var view = new PickupDisplay.Panel(rows, settings.get(SESSION), tracker.session("net"), tracker.perHour("net"),
                settings.get(PRICE).equals("npc") || prices.valuation() == Valuation.NPC);
        items.set(Math.round(tracker.session("items")));
        total.set(view.total());
        rate.set(view.hourly());
        window.set(view.window());
        panel.set(view);
    }
}
