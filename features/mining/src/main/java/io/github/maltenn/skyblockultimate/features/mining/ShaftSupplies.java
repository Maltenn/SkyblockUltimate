package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.feature.Told;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.StorageStock;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Says which corpse keys are not on you when you enter a mineshaft, and where your way out is once it gets cold. */
@RegisterFeature(id = "mining.shaft_supplies", islands = {MiningTab.MINESHAFT, "glacite_mineshafts"})
public final class ShaftSupplies implements Feature {
    private static final String PREFIX = "mining.shaft_supplies.";
    static final String ROPE_ID = "ASCENSION_ROPE";
    public static final Setting<Boolean> KEYS = Setting.toggle(PREFIX + "keys", true);
    public static final Setting<Boolean> NO_KEY = Setting.toggle(PREFIX + "no_key", true);
    public static final Setting<Boolean> ROPE = Setting.toggle(PREFIX + "rope", true);
    public static final Setting<Long> ROPE_COLD = Setting.wholeNumber(PREFIX + "rope_cold", 80, 1, 99).onlyIf(ROPE);

    /** The item and amount for {@code /gfs}. Absent while nothing you need lies in your sacks. */
    static final ValueKey<String> FETCH = ValueKey.of("mining.shaft_fetch", String.class);
    static final ValueKey<Long> MISSING = ValueKey.of("mining.shaft_keys_missing", Long.class);
    static final Id KEYS_EVENT = Id.of("mining.shaft_keys_needed");
    static final Id ROPE_EVENT = Id.of("mining.shaft_rope");

    /** Rows and inventory arrive one after the other on entry. */
    private static final int SETTLE_TICKS = 40;
    private static final long OLD_MILLIS = Duration.ofDays(1).toMillis();
    private static final Told TOLD = new Told(Duration.ofHours(1));

    private Told.News news;
    private Scheduler scheduler;
    private Values values;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource clock;
    private ValuePublisher<String> fetch;
    private ValuePublisher<Long> missing;
    private Map<CorpseType, Integer> needed = Map.of();
    private Map<String, Integer> held;
    private String server = "";
    private int arrival;
    private long cold;
    private boolean settled, keysSaid, ropeDue, ropeSaid;

    @Override
    public void activate(FeatureContext context) {
        news = TOLD.open(context);
        values = context.service(Values.class);
        scheduler = context.scheduler();
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        fetch = context.own(values.publish(FETCH));
        missing = context.own(values.publish(MISSING));
        server = values.get(SkyblockValues.SERVER).orElse("");
        cold = values.get(Cold.LEVEL).orElse(0L);
        context.own(values.observe(SkyblockValues.SERVER, id -> id.ifPresent(this::server)));
        context.on(InventorySnapshot.class, snapshot -> {
            Map<String, Integer> next = new HashMap<>();
            snapshot.slots().values().forEach(item -> next.merge(item.id(), item.count(), Integer::sum));
            held = next;
            update();
        });
        context.own(values.observe(SackStock.STOCK, ignored -> update()));
        context.own(values.observe(StorageStock.STOCK, ignored -> update()));
        context.own(values.observe(Cold.LEVEL, level -> level.ifPresentOrElse(this::cold, this::noCold)));
        for (Setting<?> setting : List.of(KEYS, NO_KEY, ROPE, ROPE_COLD)) {
            context.own(settings.onChange(setting, ignored -> update()));
        }
        MiningTab.watch(context, "Frozen Corpses", widget -> {
            needed = corpses(widget.map(TabWidget::lines).orElse(List.of()), true);
            needed.keySet().removeIf(type -> type.key().isEmpty());
            update();
        });
        settle();
    }

    private void settle() {
        settled = false;
        int turn = ++arrival;
        scheduler.after(SETTLE_TICKS, () -> {
            if (turn != arrival) return;
            settled = true;
            update();
        });
    }

    private void server(String next) {
        if (next.equals(server)) return;
        boolean moved = !server.isEmpty();
        server = next;
        if (moved) {
            cold = 0;
            needed = Map.of();
            keysSaid = ropeDue = ropeSaid = false;
            settle();
        }
        // Otherwise the sidebar only names the shaft whose tab list was already read.
        update();
    }

    /** Corpses by type from the tab list, in our order. */
    static Map<CorpseType, Integer> corpses(List<String> lines, boolean unlooted) {
        Map<CorpseType, Integer> found = new EnumMap<>(CorpseType.class);
        var pattern = ShaftMarkPatterns.STATUS.compiled();
        for (String line : lines) {
            var match = pattern.matcher(line);
            if (!match.matches() || unlooted && match.group("state").equals("LOOTED")) continue;
            CorpseType.of(match.group("type")).ifPresent(type -> found.merge(type, 1, Integer::sum));
        }
        return found;
    }

    /** The first reading is what you brought along. It counts once it gets colder in here. */
    private void cold(long next) {
        long before = cold;
        cold = next;
        if (next < settings.get(ROPE_COLD)) {
            if (ropeSaid) news.over(server + " rope");
            ropeDue = ropeSaid = false;
        } else if (before > 0 && next > before) {
            ropeDue = true;
        }
        update();
    }

    /** The cold feature was turned off: a rope is not due on an old number. */
    private void noCold() {
        cold = 0;
        ropeDue = false;
        update();
    }

    private void update() {
        if (held == null) return;
        SackStock.Entry rope = sack(ROPE_ID);
        boolean needsRope = settings.get(ROPE) && cold >= settings.get(ROPE_COLD);
        String next = needsRope && rope != null && !held.containsKey(ROPE_ID) ? ROPE_ID + " 1" : null;
        long lacking = 0;
        List<String> parts = new ArrayList<>();
        for (var entry : needed.entrySet()) {
            String key = entry.getKey().key().orElseThrow();
            int have = held.getOrDefault(key, 0);
            int lack = entry.getValue() - have;
            if (lack <= 0) continue;
            lacking += lack;
            SackStock.Entry sack = sack(key);
            if (sack != null && next == null && settings.get(KEYS)) next = key + " " + Math.min(lack, sack.amount());
            String where = where(key, have, sack);
            if (!where.isEmpty() || settings.get(NO_KEY)) {
                parts.add(entry.getValue() + " " + entry.getKey().label() + (entry.getValue() == 1 ? " corpse" : " corpses")
                        + " · " + (!where.isEmpty() ? where : sacksEmpty(key) ? "no key" : "no key on you"));
            }
        }
        if (needed.isEmpty()) missing.clear();
        else missing.set(lacking);
        if (next == null) fetch.clear();
        else fetch.set(next);
        sayKeys(parts, lacking);
        sayRope(rope);
    }

    private void sayKeys(List<String> parts, long lack) {
        // Decided once per shaft, when everything has arrived. A key used on a corpse later is no news.
        if (!settled || keysSaid || needed.isEmpty() || server.isEmpty()) return;
        keysSaid = true;
        if (news.again(server + " keys") || lack == 0) return;
        triggers.fire(KEYS_EVENT, Map.of("missing", lack, "text", String.join("; ", parts)));
        if (settings.get(KEYS) && !parts.isEmpty()) alerts.line(String.join("; ", parts), 6);
    }

    private void sayRope(SackStock.Entry rope) {
        if (!ropeDue || ropeSaid || !settings.get(ROPE)) return;
        boolean onYou = held.containsKey(ROPE_ID);
        if (!onYou && rope == null) return;
        ropeSaid = true;
        if (news.again(server + " rope")) return;
        triggers.fire(ROPE_EVENT, Map.of("cold", cold, "where", onYou ? "inventory" : "sacks"));
        alerts.urgent("Cold " + cold + " · " + (onYou ? "use your Ascension Rope"
                : "Ascension Rope in your sacks" + age(rope.readMillis())), 5);
        alerts.sound(Alerts.Sound.PING);
    }

    /** A sack that was read and holds none. An item without an entry is unknown. */
    private boolean sacksEmpty(String id) {
        return values.get(SackStock.STOCK).flatMap(stock -> stock.forItem(id)).filter(e -> e.amount() == 0).isPresent();
    }

    private SackStock.Entry sack(String id) {
        return values.get(SackStock.STOCK).flatMap(stock -> stock.forItem(id)).filter(e -> e.amount() > 0).orElse(null);
    }

    private String where(String key, int have, SackStock.Entry sack) {
        List<String> places = new ArrayList<>();
        if (have > 0) places.add(have + " on you");
        if (sack != null) places.add(sack.amount() + " in your sacks" + age(sack.readMillis()));
        for (var page : values.get(StorageStock.STOCK).map(StorageStock::pages).orElse(List.of())) {
            int count = 0;
            for (var item : page.entries()) if (item.priceKey().equals(key)) count += item.count();
            if (count > 0) {
                places.add(count + switch (page.storage()) {
                    case "ender_chest" -> " in Ender Chest " + page.number();
                    case "personal_vault" -> " in your Personal Vault";
                    default -> " in Backpack " + page.number();
                } + age(page.readMillis()));
            }
        }
        return places.isEmpty() ? "" : "keys: " + String.join(", ", places);
    }

    /** What was read long ago may be gone by now. */
    private String age(long readMillis) {
        long age = clock.millis() - readMillis;
        return readMillis <= 0 || age < OLD_MILLIS ? "" : " (seen " + age / OLD_MILLIS + "d ago)";
    }
}
