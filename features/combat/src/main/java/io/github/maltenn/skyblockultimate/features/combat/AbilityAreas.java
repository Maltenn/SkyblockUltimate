package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.AbilityCooldowns;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.AbilityUsed;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@RegisterFeature(id = "combat.ability_areas")
public final class AbilityAreas implements Feature {
    private static final String PREFIX = "combat.ability_areas.";
    private static final String FIRE = "FIRE_VEIL_WAND";
    private static final String WAND = "GYROKINETIC_WAND";
    private static final Set<String> FLAME = Set.of("minecraft:flame");
    /** Flames this far outside your circle are still yours. */
    private static final double SPREAD = 1;

    public static final Setting<Boolean> VEIL = Setting.toggle(PREFIX + "veil", true);
    public static final Setting<String> VEIL_STYLE = style("veil_style").more();
    public static final Setting<Double> VEIL_RADIUS = Setting.number(PREFIX + "veil_radius", 3.5, 1, 10).onlyIf(VEIL);
    public static final Setting<Double> VEIL_SECONDS = Setting.number(PREFIX + "veil_seconds", 5.0, 1, 15).onlyIf(VEIL);
    public static final Setting<Long> CONFIRM_MS = Setting.wholeNumber(PREFIX + "confirm_ms", 1500, 0, 5000);
    public static final Setting<Boolean> GYRO = Setting.toggle(PREFIX + "gyro", true);
    public static final Setting<String> GYRO_STYLE = style("gyro_style").more();
    public static final Setting<Double> GYRO_RADIUS = Setting.number(PREFIX + "gyro_radius", 10, 2, 20).onlyIf(GYRO);
    public static final Setting<Double> GYRO_REACH = Setting.number(PREFIX + "gyro_reach", 24, 4, 48).onlyIf(GYRO);
    public static final Setting<Double> HEIGHT = Setting.number(PREFIX + "height", 5, 1, 15);
    public static final Setting<Boolean> COUNT = Setting.toggle(PREFIX + "count", true);
    public static final Setting<Boolean> CARD = Setting.toggle(PREFIX + "card", true);
    public static final Setting<Boolean> HIDE_FLAMES = Setting.toggle(PREFIX + "hide_flames", false);
    public static final Setting<String> VEIL_COLOR = Setting.color(PREFIX + "veil_color", "FFFFA340").onlyIf(VEIL);
    public static final Setting<String> VEIL_ENDING_COLOR = Setting.color(PREFIX + "veil_ending_color", "FFFF4646").onlyIf(VEIL);
    public static final Setting<String> GYRO_COLOR = Setting.color(PREFIX + "gyro_color", "FF62D6FF").onlyIf(GYRO);
    public static final Setting<Boolean> POOL = Setting.toggle(PREFIX + "pool", true);
    public static final Setting<Long> POOL_RANGE = Setting.wholeNumber(PREFIX + "pool_range", 24, 8, 48).onlyIf(POOL);
    public static final Setting<Long> POOL_LOW = Setting.wholeNumber(PREFIX + "pool_low", 60, 0, 100).onlyIf(POOL);
    public static final Setting<Boolean> POOL_LINE = Setting.toggle(PREFIX + "pool_line", false).more().onlyIf(POOL);
    public static final Setting<Boolean> POOL_ANY_PET = Setting.toggle(PREFIX + "pool_any_pet", false).more().onlyIf(POOL);
    public static final Setting<String> POOL_COLOR = Setting.color(PREFIX + "pool_color", "FF55FFFF").onlyIf(POOL);
    public static final Setting<String> POOL_LOW_COLOR = Setting.color(PREFIX + "pool_low_color", "FF55FF7F").onlyIf(POOL);

    /** The Hollow Wand's pool: see {@link IchorPools}. */
    public static final Setting<Boolean> ICHOR = Setting.toggle(PREFIX + "ichor", true);
    public static final Setting<String> ICHOR_COLOR = Setting.color(PREFIX + "ichor_color", "FFFFC83D").onlyIf(ICHOR);

    public static final ValueKey<Long> FIRE_VEIL_TENTHS = ValueKey.of("combat.fire_veil_tenths", Long.class);
    public static final ValueKey<Boolean> FIRE_VEIL_CONFIRMED = ValueKey.of("combat.fire_veil_confirmed", Boolean.class);
    public static final ValueKey<Long> FIRE_VEIL_MOBS = ValueKey.of("combat.fire_veil_mobs", Long.class);
    public static final ValueKey<Long> GYRO_MOBS = ValueKey.of("combat.gyro_mobs", Long.class);
    public static final ValueKey<Double> GYRO_DISTANCE = ValueKey.of("combat.gyro_distance", Double.class);
    private static final ValueKey<Card> ABILITY_AREAS_CARD = ValueKey.of("combat.ability_areas_card", Card.class);

    private static Setting<String> style(String key) {
        return Setting.choice(PREFIX + key, "ring", "ring", "disc", "sphere");
    }

    private FeatureContext context;
    private Settings settings;
    private Values values;
    private InstantSource clock;
    private PlayerPosition player;
    private Mobs mobs;
    private Triggers triggers;
    private Subscription task, need;
    private RenderLimits.Handle flames;
    private Vec3 around;
    private AbilityAreaVeil veil = new AbilityAreaVeil();
    private Overlay fire, gyro;
    private PoolRings pools;
    private Vec3 hit;
    private long duration, tenths;
    private int ticksSinceSample;
    private int normal, ending, ready;
    private ValuePublisher<Long> time;
    private ValuePublisher<Boolean> confirmed;
    private ValuePublisher<Long> burning;
    private ValuePublisher<Long> targets;
    private ValuePublisher<Double> distance;
    private ValuePublisher<Card> card;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        player = context.service(PlayerPosition.class);
        mobs = context.service(Mobs.class);
        triggers = context.service(Triggers.class);
        fire = new Overlay(context.own(context.service(WorldShapes.class).add(List.of())));
        gyro = new Overlay(context.own(context.service(WorldShapes.class).add(List.of())));
        time = context.own(values.publish(FIRE_VEIL_TENTHS));
        confirmed = context.own(values.publish(FIRE_VEIL_CONFIRMED));
        burning = context.own(values.publish(FIRE_VEIL_MOBS));
        targets = context.own(values.publish(GYRO_MOBS));
        distance = context.own(values.publish(GYRO_DISTANCE));
        card = context.own(values.publish(ABILITY_AREAS_CARD));
        pools = new PoolRings(context, () -> update(clock.millis(), false));
        new IchorPools(context);
        context.own((Subscription) () -> {
            if (need != null) need.close();
            if (flames != null) flames.close();
        });
        context.on(ItemUsed.class, use -> {
            if (!FIRE.equals(use.item().id()) || !settings.get(VEIL)) return;
            long now = clock.millis();
            expire(now);
            veil.cast(use.atMillis());
            update(now, true);
        });
        context.on(AbilityUsed.class, use -> {
            if (!"Fire Veil".equals(use.ability()) || !settings.get(VEIL)) return;
            long now = clock.millis();
            expire(now);
            if (veil.confirm(now, settings.get(CONFIRM_MS), holding(FIRE))) {
                update(now, true);
                triggers.fire(Id.of("combat.fire_veil_cast"), Map.of("confirmed", true, "island", island()));
            }
        });
        // On same-island transfers the mob snapshot can clear before the new sidebar arrives.
        context.on(MobsUpdated.class, event -> {
            if (task != null && mobs.player().isEmpty()) reset();
        });
        context.own(values.observe(SkyblockValues.ISLAND, v -> reset()));
        context.own(values.observe(SkyblockValues.SERVER, v -> reset()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, v -> reset()));
        context.own(values.observe(SkyblockValues.HELD_ITEM, v -> {
            if (task != null || aiming()) update(clock.millis(), false);
        }));
        for (var setting : List.of(VEIL, VEIL_STYLE, GYRO_STYLE, VEIL_RADIUS, VEIL_SECONDS, CONFIRM_MS, GYRO, GYRO_RADIUS,
                POOL, POOL_RANGE, POOL_LOW, POOL_LINE, POOL_ANY_PET, POOL_COLOR, POOL_LOW_COLOR,
                GYRO_REACH, HEIGHT, COUNT, CARD, HIDE_FLAMES, VEIL_COLOR, VEIL_ENDING_COLOR, GYRO_COLOR)) {
            context.own(settings.onChange(setting, v -> configure()));
        }
        context.own(context.service(Hud.class).add(HudWidget.builder("combat.ability_areas").hiddenByDefault()
                .name("hud.combat.ability_areas").placement(Placement.below(Id.of("combat.fire_freeze"), 4))
                .show(Show.WHEN_ACTIVE).activity(ABILITY_AREAS_CARD)
                .happening(v -> v.get(ABILITY_AREAS_CARD).isPresent()).content(AbilityAreas::content)
                .preview(ABILITY_AREAS_CARD, new Card(32, 5000, true, 3L, 6L)).build()));
        configure();
    }

    private boolean holding(String id) {
        return values.get(SkyblockValues.HELD_ITEM).filter(i -> id.equals(i.id())).isPresent();
    }

    private String island() {
        return values.get(SkyblockValues.ISLAND).orElse("");
    }

    private void reset() {
        pools.reset();
        veil = new AbilityAreaVeil();
        hit = null;
        update(clock.millis(), true);
    }

    private int color(Setting<String> key) {
        return ColorCode.of(settings.get(key), key);
    }

    private void configure() {
        if (!settings.get(VEIL)) veil = new AbilityAreaVeil();
        duration = Math.round(settings.get(VEIL_SECONDS) * 1000);
        normal = color(VEIL_COLOR);
        ending = color(VEIL_ENDING_COLOR);
        ready = color(GYRO_COLOR);
        pools.configure(color(POOL_COLOR), color(POOL_LOW_COLOR));
        fire.configure(settings.get(VEIL_RADIUS), settings.get(VEIL_STYLE));
        gyro.configure(settings.get(GYRO_RADIUS), settings.get(GYRO_STYLE));
        update(clock.millis(), true);
    }

    private boolean aiming() {
        return settings.get(GYRO) && holding(WAND);
    }

    private void tick() {
        if (aiming()) hit = player.aimAvailable() ? player.aim(settings.get(GYRO_REACH)).orElse(null) : null;
        update(clock.millis(), tenths > 0 && ++ticksSinceSample >= 2);
    }

    private void expire(long now) {
        if (veil.expire(now, duration)) {
            triggers.fire(Id.of("combat.fire_veil_ended"), Map.of("seconds", duration / 1000.0));
        }
    }

    private void update(long now, boolean sample) {
        expire(now);
        long left = veil.left(now, duration);
        boolean active = left > 0;
        boolean aiming = aiming();
        if (!aiming) hit = null;
        if (pools.update(now)) {
            if (task == null) task = context.scheduler().every(1, this::tick);
        } else
        if (active || aiming) {
            if (task == null) task = context.scheduler().every(1, this::tick);
        } else if (task != null) {
            task.close();
            task = null;
        }
        boolean real = veil.confirmed(now);
        if (!active) tenths = 0;
        else if (sample || tenths == 0) {
            ticksSinceSample = 0;
            tenths = (left + 99) / 100;
        }
        var feet = active || hit != null ? player.feet().orElse(null) : null;
        int color = left <= 1000 ? ending : normal;
        fire.draw(active ? feet : null, real ? color : half(color), 0);
        boolean cooling = hit != null && values.get(AbilityCooldowns.COOLDOWNS)
                .filter(c -> c.entries().stream().anyMatch(e -> e.itemId().equals(WAND)
                        && !e.ability().equals("Cells Alignment") && e.readyMillis() > now)).isPresent();
        gyro.draw(hit, cooling ? 0x7F999999 : ready, .1);
        filter(active && settings.get(HIDE_FLAMES) ? feet : null);

        boolean count = settings.get(COUNT) && (fire.centre != null || gyro.centre != null);
        if (count && need == null) need = mobs.need();
        if (!count && need != null) {
            need.close();
            need = null;
        }
        List<Mob> nearby = count ? mobs.nearby() : List.of();
        double height = settings.get(HEIGHT);
        Long burned = count && fire.centre != null ? fire.ring.count(fire.centre, height, nearby) : null;
        Long caught = count && hit != null ? gyro.ring.count(hit, height, nearby) : null;
        publish(FIRE_VEIL_TENTHS, time, active ? tenths : null);
        publish(FIRE_VEIL_CONFIRMED, confirmed, active ? real : null);
        publish(FIRE_VEIL_MOBS, burning, burned);
        publish(GYRO_MOBS, targets, caught);
        publish(GYRO_DISTANCE, distance, hit == null || feet == null ? null : Math.round(feet.distanceTo(hit) * 10) / 10.0);
        boolean show = settings.get(CARD) && (active || caught != null && caught > 0);
        publish(ABILITY_AREAS_CARD, card, show ? new Card(tenths, duration, real, burned, caught) : null);
    }

    private <T> void publish(ValueKey<T> key, ValuePublisher<T> publisher, T next) {
        if (Objects.equals(values.get(key).orElse(null), next)) return;
        if (next == null) publisher.clear();
        else publisher.set(next);
    }

    /** Only around you: the flames of other players' wands stay. */
    private void filter(Vec3 feet) {
        if (feet != null && switch (Islands.id(island())) {
            case "", "dungeon", "kuudras_hollow" -> false;
            default -> true;
        }) {
            // A quarter block steps: nobody sees the difference, and the limits stay as they are while you stand.
            var next = new Vec3(Math.round(feet.x() * 4) / 4.0, Math.round(feet.y() * 4) / 4.0, Math.round(feet.z() * 4) / 4.0);
            if (flames != null && next.equals(around)) return;
            around = next;
            var limits = RenderLimits.Limits.of(RenderLimits.Local.particles(Set.of(
                    new RenderLimits.Spot(next, settings.get(VEIL_RADIUS) + SPREAD, FLAME))));
            if (flames == null) flames = context.service(RenderLimits.class).apply(limits);
            else flames.set(limits);
        } else if (flames != null) {
            flames.close();
            flames = null;
            around = null;
        }
    }

    private static int half(int color) {
        return ((color >>> 25) << 24) | (color & 0xFFFFFF);
    }

    private static final class Overlay {
        private final WorldShapes.Handle shapes;
        private AbilityAreaRing ring;
        private Vec3 centre;
        private int color;
        private boolean dirty;
        private String style;

        Overlay(WorldShapes.Handle shapes) { this.shapes = shapes; }

        void configure(double radius, String style) {
            this.style = style;
            if (ring == null || ring.radius != radius) ring = new AbilityAreaRing(radius);
            dirty = true;
        }

        void draw(Vec3 next, int argb, double threshold) {
            if (next == null && centre == null) return;
            if (!dirty && color == argb && next != null && centre != null
                    && (centre.equals(next) || centre.distanceTo(next) + 1e-9 < threshold)) return;
            centre = next;
            color = argb;
            dirty = false;
            shapes.set(next == null ? List.of() : ring.shapes(next, argb, style));
        }
    }

    static Element content(ValueReader values) {
        return values.get(ABILITY_AREAS_CARD).map(Card::render).orElse(Element.EMPTY);
    }

    private record Card(long time, long duration, boolean confirmed, Long burned, Long targets) {
        private static String label(long n) { return n + (n == 1 ? " mob" : " mobs"); }

        Element render() {
            var rows = new ArrayList<Element>();
            if (time > 0) {
                Tone tone = time <= 10 ? Tone.WARNING : Tone.NEUTRAL;
                rows.add(Ui.header("Fire Veil", Ui.value((confirmed ? "" : "~") + time / 10 + "." + time % 10 + "s left", tone)));
                rows.add(HealthLabel.meter(Math.min(1f, time * 100f / duration), tone));
                if (burned != null) rows.add(Ui.row("In range", label(burned), Tone.NEUTRAL));
            }
            if (targets != null && targets > 0) {
                rows.add(rows.isEmpty() ? Ui.header("Gyrokinetic Wand", Ui.value(label(targets)))
                        : Ui.row("Gyrokinetic Wand", label(targets), Tone.NEUTRAL));
            }
            return Ui.card(rows.removeFirst(), rows);
        }
    }
}
