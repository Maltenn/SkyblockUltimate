package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@RegisterFeature(id = "everyday.distance_enchants")
public final class DistanceEnchants implements Feature {
    private static final String PREFIX = "everyday.distance_enchants.";
    public static final Setting<Boolean> ALWAYS = Setting.toggle(PREFIX + "always", false);
    public static final Setting<Boolean> LEGION = Setting.toggle(PREFIX + "legion", true);
    public static final Setting<Boolean> BOBBIN = Setting.toggle(PREFIX + "bobbin", true);
    public static final Setting<Boolean> OWN = Setting.toggle(PREFIX + "own_bobber", true);
    public static final Setting<Boolean> METER = Setting.toggle(PREFIX + "meter", true);
    public static final Setting<Boolean> ALERT = Setting.toggle(PREFIX + "cap_alert", false);

    private static final List<ValueKey<SkyblockItem>> ARMOR = List.of(SkyblockValues.ARMOR_HELMET,
            SkyblockValues.ARMOR_CHESTPLATE, SkyblockValues.ARMOR_LEGGINGS, SkyblockValues.ARMOR_BOOTS);
    private static final ValueKey<Boolean> UNAVAILABLE = ValueKey.of(PREFIX + "unavailable", Boolean.class);
    private static final ValueKey<Boolean> METERS = ValueKey.of(PREFIX + "meters", Boolean.class);
    private static final ValueKey<Long> NEEDED = ValueKey.of("legion.needed", Long.class);

    private record Keys(ValueKey<Long> count, ValueKey<Long> seen, ValueKey<Long> levels,
                        ValueKey<Double> bonus, ValueKey<Double> max) {
        Keys(String prefix, String noun) {
            this(ValueKey.of(prefix + noun, Long.class), ValueKey.of(prefix + noun + "_seen", Long.class),
                    ValueKey.of(prefix + "levels", Long.class), ValueKey.of(prefix + "bonus", Double.class),
                    ValueKey.of(prefix + "bonus_max", Double.class));
        }
    }

    private static final Keys PLAYERS = new Keys("legion.", "players");
    private static final Keys HOOKS = new Keys("bobbin.", "bobbers");
    private Values values;
    private Settings settings;
    private Mobs mobs;
    private PlayerPosition player;
    private Triggers triggers;
    private Alerts alerts;
    private InstantSource clock;
    private ValuePublisher<Boolean> unavailable, meters;
    private ValuePublisher<Long> needed;
    private Tracker legion, bobbin;
    private Subscription need;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        mobs = context.service(Mobs.class);
        player = context.service(PlayerPosition.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        clock = context.service(InstantSource.class);
        unavailable = context.own(values.publish(UNAVAILABLE));
        meters = context.own(values.publish(METERS));
        needed = context.own(values.publish(NEEDED));
        legion = new Tracker(context, DistanceEnchant.LEGION, PLAYERS);
        bobbin = new Tracker(context, DistanceEnchant.BOBBIN, HOOKS);
        context.own(context.service(Hud.class).add(widget()));
        context.own(() -> {
            legion.stop();
            bobbin.stop();
            if (need != null) need.close();
        });
        for (var key : ARMOR) context.own(values.observe(key, ignored -> configure()));
        for (var setting : List.of(ALWAYS, LEGION, BOBBIN, OWN, METER, ALERT)) {
            context.own(settings.onChange(setting, ignored -> configure()));
        }
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> reset()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> reset()));
        context.on(MobsUpdated.class, ignored -> refresh(true));
        configure();
    }

    private void configure() {
        var wearing = Wearing.of(ARMOR.stream().map(key -> values.get(key).orElse(null)).toArray(SkyblockItem[]::new));
        legion.configure(wearing, settings.get(LEGION));
        bobbin.configure(wearing, settings.get(BOBBIN));
        if (legion.watch != null || bobbin.watch != null) {
            if (need == null) need = mobs.need();
            set(METERS, meters, settings.get(METER));
        } else {
            if (need != null) need.close();
            need = null;
            meters.clear();
            unavailable.clear();
        }
        if (!mobs.bodiesAvailable() || mobs.player().isPresent()) refresh(false);
    }

    private void reset() {
        legion.reset();
        bobbin.reset();
        unavailable.clear();
    }

    private void refresh(boolean fresh) {
        if (need == null) return;
        var self = mobs.player().or(player::feet);
        if (!mobs.bodiesAvailable() || self.isEmpty()) {
            if (values.get(UNAVAILABLE).isPresent()) return;
            legion.reset();
            bobbin.reset();
            unavailable.set(true);
            return;
        }
        if (values.get(UNAVAILABLE).isPresent()) unavailable.clear();
        legion.update(self.get(), fresh);
        bobbin.update(self.get(), fresh);
    }

    private <T> void set(ValueKey<T> key, ValuePublisher<T> publisher, T next) {
        if (!next.equals(values.get(key).orElse(null))) publisher.set(next);
    }

    private final class Tracker {
        private final DistanceEnchant kind;
        private final Keys keys;
        private final Bonus bonus;
        private final Crowd crowd = new Crowd();
        private final ValuePublisher<Long> count, seen, levels;
        private final ValuePublisher<Double> percent, max;
        private Subscription watch;
        private int worn;
        private int previous = -1;
        private int reported = -1;
        private long nextChange;
        private boolean armed = true;

        Tracker(FeatureContext context, DistanceEnchant kind, Keys keys) {
            this.kind = kind;
            this.keys = keys;
            bonus = new Bonus(kind);
            count = context.own(values.publish(keys.count));
            seen = context.own(values.publish(keys.seen));
            levels = context.own(values.publish(keys.levels));
            percent = context.own(values.publish(keys.bonus));
            max = context.own(values.publish(keys.max));
        }

        void configure(Wearing wearing, boolean enabled) {
            worn = wearing.levels(kind);
            if (enabled && (wearing.wears(kind) || settings.get(ALWAYS))) {
                if (watch == null) watch = mobs.watchBodies(Set.of(kind.bodyType()));
            } else if (watch != null) {
                stop();
                reset();
            }
        }

        void stop() {
            if (watch != null) watch.close();
            watch = null;
        }

        void reset() {
            crowd.reset();
            previous = reported = -1;
            armed = true;
            if (values.get(keys.count).isEmpty()) return;
            count.clear();
            seen.clear();
            levels.clear();
            percent.clear();
            max.clear();
            if (keys == PLAYERS) needed.clear();
        }

        void update(Vec3 self, boolean fresh) {
            // Wait for the first snapshot of this watch, especially after a warp.
            if (watch == null || (!fresh && previous < 0)) return;
            var result = crowd.count(mobs.bodies(), self, kind, settings.get(OWN));
            int n = result.counted();
            double amount = bonus.percent(worn, n);
            set(keys.seen, seen, (long) result.seen());
            set(keys.levels, levels, (long) worn);
            set(keys.bonus, percent, amount);
            set(keys.max, max, bonus.max(worn));
            if (keys == PLAYERS) set(NEEDED, needed, (long) bonus.needed(n));
            set(keys.count, count, (long) n);
            if (n == kind.cap() && previous != n) {
                fire(keys == PLAYERS ? "legion.cap_reached" : "bobbin.cap_reached", n, amount);
                if (keys == PLAYERS && armed && settings.get(ALERT)) alerts.line("Legion at cap", 2);
                armed = false;
            }
            if (keys == PLAYERS) {
                if (n <= kind.cap() - 3) armed = true;
                if (previous == kind.cap() && n < previous) fire("legion.cap_lost", n, amount);
                if (previous < 0) reported = n;
                long now = clock.millis();
                if (reported != n && now >= nextChange) {
                    reported = n;
                    nextChange = now + 1000;
                    fire("legion.changed", n, amount);
                }
            }
            previous = n;
        }

        private void fire(String id, int n, double amount) {
            triggers.fire(Id.of(id), Map.of(keys == PLAYERS ? "players" : "bobbers", (long) n, "bonus", amount));
        }
    }

    static HudWidget widget() {
        return HudWidget.builder("everyday.distance_enchants").hiddenByDefault().name("Nearby").rows(2)
                .show(Show.WHEN_ACTIVE).activity(PLAYERS.count, HOOKS.count)
                .happening(v -> v.get(PLAYERS.count).isPresent() || v.get(HOOKS.count).isPresent()
                        || v.get(UNAVAILABLE).isPresent())
                .content(DistanceEnchants::content)
                .preview(PLAYERS.count, 12L).preview(PLAYERS.levels, 20L).preview(PLAYERS.bonus, 16.8)
                .preview(HOOKS.count, 4L).preview(HOOKS.levels, 5L).preview(HOOKS.bonus, 2.4).build();
    }

    static Element content(ValueReader reader) {
        if (reader.get(UNAVAILABLE).orElse(false)) return Ui.card("Nearby", Ui.value("Unavailable", Tone.NEUTRAL));
        var rows = new ArrayList<Element>();
        row(reader, rows, PLAYERS, DistanceEnchant.LEGION);
        row(reader, rows, HOOKS, DistanceEnchant.BOBBIN);
        return rows.isEmpty() ? Element.EMPTY : Ui.card(Ui.header("Nearby"), rows);
    }

    private static void row(ValueReader reader, List<Element> rows, Keys keys, DistanceEnchant kind) {
        var count = reader.get(keys.count);
        if (count.isEmpty()) return;
        long n = count.get();
        Tone tone = n >= kind.cap() ? Tone.SUCCESS : n > 0 ? Tone.ACCENT : Tone.NEUTRAL;
        String noun = keys == PLAYERS ? "player" : "bobber";
        String text = n + " " + noun + (n == 1 ? "" : "s");
        if (reader.get(keys.levels).orElse(0L) > 0) {
            text = String.format(Locale.ROOT, "%d/%d \u00b7 +%.2f%%", n, kind.cap(), reader.get(keys.bonus).orElse(0.0));
            if (keys == PLAYERS && n < kind.cap()) text += " (" + (kind.cap() - n) + " to cap)";
        }
        rows.add(Ui.row(kind.label(), text, tone));
        if (reader.get(METERS).orElse(true)) rows.add(Ui.meter((float) n / kind.cap(), tone));
    }
}
