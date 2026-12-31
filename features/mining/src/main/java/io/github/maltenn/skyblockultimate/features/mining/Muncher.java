package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.mining.MuncherBook.Fossil;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@RegisterFeature(id = "mining.fossil_muncher")
public final class Muncher implements Feature {
    private static final String ID = "mining.fossil_muncher";
    private static final String PREFIX = "mining.muncher_";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> CHAT = Setting.toggle(ID + ".chat", true);
    public static final Setting<Boolean> REMIND = Setting.toggle(ID + ".remind", true);
    public static final Setting<Boolean> PREDICT = Setting.toggle(ID + ".predict", true);
    public static final Setting<Boolean> MARKER = Setting.toggle(ID + ".marker", true);

    static final ValueKey<String> FOSSIL = ValueKey.of(PREFIX + "fossil", String.class);
    static final ValueKey<String> KEY = ValueKey.of(PREFIX + "key", String.class);
    static final ValueKey<Long> HAVE = ValueKey.of(PREFIX + "have", Long.class);
    static final ValueKey<Double> COST = ValueKey.of(PREFIX + "cost", Double.class);
    static final ValueKey<String> SOURCE = ValueKey.of(PREFIX + "source", String.class);
    static final ValueKey<Boolean> DONE = ValueKey.of(PREFIX + "done", Boolean.class);
    static final ValueKey<String> NEXT = ValueKey.of(PREFIX + "next", String.class);
    static final ValueKey<Long> RESET_SECONDS = ValueKey.of(PREFIX + "reset_seconds", Long.class);
    static final ValueKey<Boolean> SHOW = ValueKey.of(PREFIX + "show", Boolean.class);
    static final ValueKey<Long> FED_TOTAL = ValueKey.of(PREFIX + "fed_total", Long.class);

    // Beside the Onyx: FOSSIL_MUNCHER_NPC in NotEnoughUpdates-REPO (MIT), commit ac01500e. Needs recording.
    private static final Vec3 NPC = new Vec3(-26.5, 125, 299.5);
    private static final List<Shape> LABEL = List.of(new Shape.Label(NPC, "Fossil Muncher", 0xff55aaff, true, true));
    private ValuePublisher<String> fossil, key, source, next;
    private ValuePublisher<Long> have, resetSeconds, fedTotal;
    private ValuePublisher<Boolean> done, show;
    private ValuePublisher<Double> cost;
    private Values values;
    private Settings settings;
    private Tracker tracker;
    private Triggers triggers;
    private InstantSource clock;
    private Alerts alerts;
    private Prices prices;
    private Waypoints waypoints;
    private PlayerPosition player;
    private WorldShapes.Handle shapes;
    private MuncherDay day;
    private Fossil target;
    private InventorySnapshot inventory;
    private long carried;
    private double estimate;
    private boolean nearby, awaitingInventory, marked;
    private Long ateAt;

    @Override
    public void activate(FeatureContext c) {
        values = c.service(Values.class);
        settings = c.service(Settings.class);
        tracker = c.service(Trackers.class).tracker(c.featureId());
        triggers = c.service(Triggers.class);
        clock = c.service(InstantSource.class);
        alerts = c.service(Alerts.class);
        prices = c.service(Prices.class);
        waypoints = c.service(Waypoints.class);
        player = c.service(PlayerPosition.class);
        shapes = c.own(c.service(WorldShapes.class).add(List.of()));
        fossil = c.own(values.publish(FOSSIL));
        key = c.own(values.publish(KEY));
        source = c.own(values.publish(SOURCE));
        next = c.own(values.publish(NEXT));
        have = c.own(values.publish(HAVE));
        cost = c.own(values.publish(COST));
        done = c.own(values.publish(DONE));
        show = c.own(values.publish(SHOW));
        resetSeconds = c.own(values.publish(RESET_SECONDS));
        fedTotal = c.own(values.publish(FED_TOTAL));

        reload();
        c.on(ProfileChanged.class, ignored -> reload());
        c.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> reload()));
        c.own(values.observe(SkyblockValues.ISLAND, ignored -> location()));
        c.own(values.observe(SkyblockValues.AREA, ignored -> location()));
        c.own(values.observe(SackStock.STOCK, ignored -> publish()));
        c.own(waypoints.onChange(this::draw));
        for (var setting : List.of(HUD, CHAT, REMIND, PREDICT, MARKER)) {
            c.own(settings.onChange(setting, ignored -> publish()));
        }
        var chat = c.service(ChatPatterns.class);
        c.own(chat.on(c.featureId(), MuncherPatterns.RIDDLE, m -> ask(m.group("riddle"))));
        c.own(chat.on(c.featureId(), MuncherPatterns.ATE, ignored -> finish(true)));
        c.own(chat.on(c.featureId(), MuncherPatterns.FULL, ignored -> finish(false)));
        c.own(chat.on(c.featureId(), MuncherPatterns.REWARD, this::reward));
        c.own((Subscription) this::flushDone);
        c.on(InventorySnapshot.class, this::inventory);
        c.scheduler().every(20, this::tick);
    }

    private boolean mines() {
        return Islands.id(MiningTab.DWARVEN_MINES).equals(Islands.id(values.get(SkyblockValues.ISLAND).orElse("")));
    }

    private void reload() {
        flushDone();
        inventory = null;
        nearby = false;
        String saved = tracker.label("day").orElse("");
        day = MuncherDay.restore(saved, MuncherDay.today(clock.instant()));
        location();
        // A new calendar day can also start while the player is offline.
        if (day.anchor() != null && !saved.equals(day.save())) {
            tracker.setLabel("day", day.save());
            if (target != null) request();
        }
    }

    private void location() {
        String area = values.get(SkyblockValues.AREA).orElse("");
        boolean here = mines() && (MiningPatterns.GLACITE.compiled().matcher(area).matches()
                || MiningPatterns.CAMP.compiled().matcher(area).matches());
        if (here != nearby) awaitingInventory = here;
        nearby = here;
        publish();
    }

    private void tick() {
        if (ateAt != null && clock.millis() - ateAt > 5000) flushDone();
        if (roll()) return;
        resetSeconds.set(day.secondsLeft(clock.instant()));
        if (target != null && inventory != null) price();
        draw();
    }

    private boolean roll() {
        var today = MuncherDay.today(clock.instant());
        if (day.date().equals(today)) return false;
        flushDone();
        update(day.roll(today));
        if (target != null) {
            fire("reset", Map.of("fossil", target.name()));
            request();
        }
        return true;
    }

    private void update(MuncherDay state) {
        day = state;
        tracker.setLabel("day", day.save());
        publish();
    }

    private void ask(String clue) {
        if (!mines()) return;
        flushDone();
        roll();
        awaitingInventory = false;
        Fossil predicted = day.asked() ? null : target;
        update(day.ask(MuncherBook.lookup(clue).orElse(null)));
        if (target == null) {
            fire("unknown", Map.of("riddle", clue));
            if (settings.get(CHAT)) alerts.chat("The Fossil Muncher asks something this mod does not know yet: " + clue);
            return;
        }
        if (predicted != null && !predicted.equals(target)) {
            fire("mismatch", Map.of("predicted", predicted.name(), "asked", target.name()));
        }
        request();
        if (settings.get(CHAT)) {
            if (carried > 0) once("reminded");
            line();
        }
    }

    private void request() {
        fire("request", Map.of("fossil", target.name(), "source", day.asked() ? "asked" : "predicted"));
    }

    private void finish(boolean ate) {
        if (!mines()) return;
        roll();
        if (day.done()) return;
        awaitingInventory = false;
        if (once("fed_day")) tracker.add("fed", 1);
        update(day.finish());
        // Hide immediately. Allow one done event to include the actual boosted reward.
        if (ate) ateAt = clock.millis();
        else completed(null);
    }

    private void reward(TextMatch match) {
        if (!mines() || ateAt == null) return;
        long elapsed = clock.millis() - ateAt;
        if (elapsed < 0 || elapsed > 5000) return;
        ateAt = null;
        completed(match);
    }

    private void flushDone() {
        if (ateAt == null) return;
        ateAt = null;
        completed(null);
    }

    private void completed(TextMatch reward) {
        Map<String, Object> fields = new HashMap<>();
        if (target != null) fields.put("fossil", target.name());
        if (reward != null) {
            for (String counter : List.of("powder", "essence")) {
                long amount = reward.number(counter);
                tracker.add(counter, amount);
                fields.put(counter, amount);
            }
        }
        fire("done", Map.copyOf(fields));
    }

    private boolean once(String event) {
        long stamp = day.date().toEpochDay();
        if (tracker.total(event) == stamp) return false;
        tracker.replace(event, stamp);
        return true;
    }

    private void fire(String event, Map<String, Object> fields) {
        triggers.fire(Id.of(PREFIX + event), fields);
    }

    private void inventory(InventorySnapshot snapshot) {
        inventory = snapshot;
        if (!roll()) publish();
        if (!awaitingInventory) return;
        awaitingInventory = false;
        if (settings.get(REMIND) && carried > 0 && !day.done() && once("reminded")) line();
    }

    private long count() {
        long total = 0;
        for (int slot = 0; slot < 36; slot++) {
            var stack = inventory.slots().get(slot);
            if (stack == null) continue;
            String name = stack.name();
            if (name.indexOf('§') >= 0) name = MiningPatterns.COLOR.compiled().matcher(name).replaceAll("");
            if (target.key().equals(stack.id()) || target.name().equals(name)) total += stack.count();
        }
        var stock = values.get(SackStock.STOCK).flatMap(s -> s.forItem(target.key()).or(() -> s.forName(target.name())))
                .filter(SackStock.Entry::exact);
        return stock.isPresent() ? total + stock.get().amount() : total;
    }

    private void price() {
        if (carried > 0) {
            cost.set(0.0);
            return;
        }
        estimate = Double.NaN;
        // An Ironman cannot buy one: only how many they have helps.
        if (prices.valuation() != Valuation.NPC) {
            var quote = prices.bazaarBuy(target.key());
            if (quote.isEmpty()) quote = prices.lowestBin(target.key());
            estimate = quote.orElse(Double.NaN);
        }
        if (Double.isFinite(estimate)) cost.set(estimate);
        else cost.clear();
    }

    private void publish() {
        boolean predict = settings.get(PREDICT);
        target = day.asked() ? day.anchor() : predict ? day.forecast(0) : null;
        Fossil tomorrow = predict ? day.forecast(1) : null;
        if (tomorrow == null) next.clear();
        else next.set(tomorrow.name());
        done.set(day.done());
        fedTotal.set((long) tracker.total("fed"));
        resetSeconds.set(day.secondsLeft(clock.instant()));
        if (target == null) {
            fossil.clear();
            key.clear();
            source.clear();
        } else {
            fossil.set(target.name());
            key.set(target.key());
            source.set(day.asked() ? "asked" : "predicted");
        }
        carried = 0;
        if (target == null || inventory == null) {
            have.clear();
            cost.clear();
        } else {
            carried = count();
            have.set(carried);
            price();
            if (!day.done() && carried > 0 && once("ready")) fire("ready", Map.of("fossil", target.name()));
        }
        show.set(nearby && !day.done() && target != null && inventory != null && settings.get(HUD));
        draw();
    }

    private void draw() {
        boolean visible = nearby && !day.done() && carried > 0 && settings.get(MARKER)
                && player.available() && player.feet().filter(p -> p.distanceTo(NPC) > 5).isPresent()
                && waypoints.savedOn(values.get(SkyblockValues.ISLAND).orElse("")).stream()
                        .noneMatch(w -> w.center().distanceTo(NPC) <= 3);
        if (marked == visible) return;
        marked = visible;
        shapes.set(visible ? LABEL : List.of());
    }

    private void line() {
        String text = (day.asked() ? "" : "Probably today: ") + "Fossil Muncher: " + target.name();
        if (inventory != null) {
            if (carried > 0 || !Double.isFinite(estimate)) text += " · you have " + carried;
            else text += String.format(Locale.US, " · costs about %,.0f coins", estimate);
        }
        alerts.chat(text);
    }
}
