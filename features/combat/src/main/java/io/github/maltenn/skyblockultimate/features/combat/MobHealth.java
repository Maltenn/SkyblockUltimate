package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

@RegisterFeature(id = "combat.health")
public final class MobHealth implements Feature {
    private static final double BELOW_TAG = 0.3;
    /** Text hangs below its position, a drawn bar is centred on it. */
    private static final double BAR_DROP = 0.1;
    private static final double ABOVE_BODY = 0.25;
    private static final String PREFIX = "combat.health.";
    public static final Setting<Boolean> LABELS = Setting.toggle(PREFIX + "labels", true);
    public static final Setting<String> STYLE = Setting.choice(PREFIX + "style", "shape", "shape", "percent", "numbers", "bar")
            .onlyIf(LABELS);
    /** What stands beside the drawn bar. The text styles carry their own. */
    public static final Setting<String> NUMBER = Setting.choice(PREFIX + "number", "percent", "percent", "health", "off").onlyIf(LABELS);
    public static final Setting<Boolean> FULL = Setting.toggle(PREFIX + "full", false).onlyIf(LABELS);
    public static final Setting<Long> RANGE = Setting.wholeNumber(PREFIX + "range", 16, 4, 48);
    public static final Setting<Long> MAX = Setting.wholeNumber(PREFIX + "max", 12, 1, 40).onlyIf(LABELS);
    public static final Setting<Long> TARGET_RANGE = Setting.wholeNumber(PREFIX + "target_range", 12, 3, 32);
    public static final Setting<Boolean> OWN_BOSS = Setting.toggle(PREFIX + "own_boss", false);
    public static final Setting<Boolean> OTHERS = Setting.toggle(PREFIX + "others", false);
    public static final Setting<Long> LOW_PERCENT = Setting.wholeNumber(PREFIX + "low_percent", 0, 0, 99);
    public static final Setting<String> COLOR_HIGH = Setting.color(PREFIX + "color_high", "FF55FF55").onlyIf(LABELS);
    public static final Setting<String> COLOR_MID = Setting.color(PREFIX + "color_mid", "FFFFFF55").onlyIf(LABELS);
    public static final Setting<String> COLOR_LOW = Setting.color(PREFIX + "color_low", "FFFF5555").onlyIf(LABELS);

    public static final ValueKey<String> TARGET_NAME = ValueKey.of("combat.target_name", String.class);
    public static final ValueKey<Long> TARGET_LEVEL = ValueKey.of("combat.target_level", Long.class);
    public static final ValueKey<Long> TARGET_HEALTH = ValueKey.of("combat.target_health", Long.class);
    public static final ValueKey<Long> TARGET_MAX_HEALTH = ValueKey.of("combat.target_max_health", Long.class);
    public static final ValueKey<Boolean> TARGET_MAX_EXACT = ValueKey.of("combat.target_max_exact", Boolean.class);
    public static final ValueKey<Double> TARGET_PERCENT = ValueKey.of("combat.target_percent", Double.class);
    public static final ValueKey<Long> TARGET_DPS = ValueKey.of("combat.target_dps", Long.class);
    public static final ValueKey<Long> TARGET_TIME_TO_KILL = ValueKey.of("combat.target_time_to_kill", Long.class);
    public static final ValueKey<Long> TARGET_DISTANCE = ValueKey.of("combat.target_distance", Long.class);
    public static final ValueKey<Long> HEALTH_BARS = ValueKey.of("combat.health_bars", Long.class);

    private final MaxHealthBook book = new MaxHealthBook();
    private final TargetPicker picker = new TargetPicker();
    private final DamageRate rate = new DamageRate();
    private final LinkedHashSet<Integer> killed = new LinkedHashSet<>();
    private record Fight(int id, String name, Instant started, long max) {}
    // A zero tag ends selection immediately. Wait for disappearance or MobDied to confirm it.
    private final Map<Integer, Fight> zeroHealth = new HashMap<>();
    private Mobs mobs;
    private InstantSource clock;
    private Settings settings;
    private Triggers triggers;
    private WorldShapes.Handle shapes;
    private List<Shape> previous = List.of();
    /** Only filled during an update. */
    private final List<Mob> nearby = new ArrayList<>();
    private final TagIndex tags = new TagIndex();
    private Mob target;
    private MaxHealthBook.Estimate estimate;
    private Instant started;
    private boolean warned;

    private ValuePublisher<String> name;
    private ValuePublisher<Long> level;
    private ValuePublisher<Long> health;
    private ValuePublisher<Long> maximum;
    private ValuePublisher<Boolean> exact;
    private ValuePublisher<Double> percent;
    private ValuePublisher<Long> dps;
    private ValuePublisher<Long> ttk;
    private ValuePublisher<Long> distance;
    private ValuePublisher<Long> bars;

    @Override
    public void activate(FeatureContext context) {
        mobs = context.service(Mobs.class);
        context.own(mobs.need());
        clock = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.meaning(0x55FF55, Tone.SUCCESS);
        shapes.meaning(0xFFFF55, Tone.WARNING);
        shapes.meaning(0xFF5555, Tone.DANGER);
        Values values = context.service(Values.class);
        name = context.own(values.publish(TARGET_NAME));
        level = context.own(values.publish(TARGET_LEVEL));
        health = context.own(values.publish(TARGET_HEALTH));
        maximum = context.own(values.publish(TARGET_MAX_HEALTH));
        exact = context.own(values.publish(TARGET_MAX_EXACT));
        percent = context.own(values.publish(TARGET_PERCENT));
        dps = context.own(values.publish(TARGET_DPS));
        ttk = context.own(values.publish(TARGET_TIME_TO_KILL));
        distance = context.own(values.publish(TARGET_DISTANCE));
        bars = context.own(values.publish(HEALTH_BARS));
        reset();
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> reset()));
        context.on(MobsUpdated.class, this::update);
        context.on(MobDied.class, event -> {
            if (target != null && target.id() == event.id()) {
                kill(fight(), clock.instant());
                clearTarget();
            }
            Fight pending = zeroHealth.remove(event.id());
            if (pending != null) {
                kill(pending, clock.instant());
            }
            picker.died(event.id());
        });
        context.own(context.service(Hud.class).add(HudWidget.builder("combat.health").hiddenByDefault()
                .name("Target health").placement(new Placement(new Placement.Target.Vanilla(VanillaElement.BOSS_BAR),
                        Anchor.BOTTOM_CENTER, Anchor.TOP_CENTER, 0, 6, 1f))
                .show(Show.WHEN_ACTIVE).happening(v -> v.get(TARGET_NAME).isPresent())
                .content(MobHealth::content).activity(TARGET_HEALTH, TARGET_NAME)
                .preview(TARGET_NAME, "Zombie").preview(TARGET_LEVEL, 90L)
                .preview(TARGET_HEALTH, 1200L).preview(TARGET_MAX_HEALTH, 2000L)
                .preview(TARGET_MAX_EXACT, true).preview(TARGET_PERCENT, 60.0)
                .preview(TARGET_DPS, 340L).preview(TARGET_TIME_TO_KILL, 4L).build()));
    }

    private void reset() {
        book.clear();
        picker.clear();
        killed.clear();
        zeroHealth.clear();
        clearTarget();
        draw(List.of());
    }

    private void clearTarget() {
        target = null;
        rate.reset();
        name.clear();
        level.clear();
        health.clear();
        maximum.clear();
        exact.clear();
        percent.clear();
        dps.clear();
        ttk.clear();
        distance.clear();
    }

    private void update(MobsUpdated event) {
        Vec3 player = mobs.player().orElse(null);
        if (player == null) {
            reset();
            return;
        }
        Instant now = clock.instant();
        book.prune(now);
        picker.begin();
        boolean own = settings.get(OWN_BOSS);
        boolean others = settings.get(OTHERS);
        long range = settings.get(RANGE);
        long reach = settings.get(TARGET_RANGE);
        boolean labels = settings.get(LABELS);
        nearby.clear();
        Map<Integer, Fight> stillZero = null;
        for (Mob mob : event.mobs()) {
            Fight pending = zeroHealth.isEmpty() ? null : zeroHealth.remove(mob.id());
            if (pending != null && mob.health().orElse(-1) == 0 && mob.box().isPresent()) {
                if (stillZero == null) stillZero = new HashMap<>();
                stillZero.put(mob.id(), pending);
            }
            double blocks = player.distanceTo(mob.position());
            boolean eligible = blocks <= range && TargetPicker.eligible(mob, own, others);
            picker.offer(mob, eligible, blocks, reach, now);
            if (eligible) {
                book.observe(mob, now);
                if (labels) {
                    nearby.add(mob);
                }
            }
        }
        if (!zeroHealth.isEmpty()) {
            zeroHealth.values().forEach(fight -> kill(fight, now));
            zeroHealth.clear();
        }
        if (stillZero != null) zeroHealth.putAll(stillZero);
        boolean missing = picker.missing();
        boolean dead = picker.dead();
        Mob next = picker.finish(now);
        boolean lost = missing && (next == null || next.id() != target.id());
        if (dead) {
            zeroHealth.put(target.id(), fight());
        } else if (lost && estimate.value() > 0 && target.health().orElseThrow() <= estimate.value() / 50) {
            kill(fight(), now);
        }
        if (next == null) {
            if (target != null) {
                clearTarget();
            }
        } else if (!missing || lost) {
            publish(next, player, now);
        }
        draw(labels());
        nearby.clear();
        tags.read(List.of());
    }

    private void publish(Mob mob, Vec3 player, Instant now) {
        boolean changed = target == null || target.id() != mob.id();
        target = mob;
        estimate = book.max(mob);
        long hp = mob.health().orElseThrow();
        double pct = HealthLabel.percent(hp, estimate);
        name.set(mob.name());
        mob.level().ifPresentOrElse(n -> level.set((long) n), level::clear);
        health.set(hp);
        maximum.set(estimate.value());
        exact.set(estimate.exact());
        percent.set(pct);
        distance.set(Math.round(player.distanceTo(mob.position())));
        rate.sample(mob.id(), now, hp);
        rate.perSecond(now).ifPresentOrElse(speed -> {
            dps.set(Math.round(speed));
            ttk.set((long) Math.ceil(hp / speed));
        }, () -> {
            dps.clear();
            ttk.clear();
        });
        if (changed) {
            started = picker.firstDrop();
            warned = false;
            Map<String, Object> fields = new HashMap<>();
            fields.put("name", mob.name());
            mob.level().ifPresent(n -> fields.put("level", (long) n));
            fields.put("max_health", estimate.value());
            fields.put("exact", estimate.exact());
            triggers.fire(Id.of("combat.target_changed"), fields);
        }
        if (!warned && pct < settings.get(LOW_PERCENT)) {
            warned = true;
            triggers.fire(Id.of("combat.target_low"), Map.of("name", mob.name(), "percent", pct));
        }
    }

    private Fight fight() {
        return new Fight(target.id(), target.name(), started, estimate.value());
    }

    private void kill(Fight fight, Instant now) {
        if (killed.add(fight.id())) {
            triggers.fire(Id.of("combat.target_killed"), Map.of("name", fight.name(),
                    "seconds", Duration.between(fight.started(), now).toSeconds(), "max_health", fight.max()));
            if (killed.size() > 4096) {
                killed.removeFirst();
            }
        }
    }

    private List<Shape> labels() {
        if (nearby.isEmpty()) {
            return List.of();
        }
        // Resolve after the scan so even a farther sibling can supply this read's maximum.
        int limit = settings.get(MAX).intValue();
        boolean full = settings.get(FULL);
        var style = new LabelStyle(settings.get(STYLE), settings.get(NUMBER), settings.get(COLOR_HIGH),
                settings.get(COLOR_MID), settings.get(COLOR_LOW));
        List<Shape> result = new ArrayList<>(Math.min(limit, nearby.size()));
        tags.read(mobs.nameTags());
        if (target != null && nearby.contains(target)) {
            addLabel(result, target, full, true, style);
        }
        for (Mob mob : nearby) {
            if (result.size() == limit) {
                break;
            }
            if (mob != target) {
                addLabel(result, mob, full, false, style);
            }
        }
        return result;
    }

    private record LabelStyle(String kind, String number, String high, String mid, String low) {}

    private void addLabel(List<Shape> result, Mob mob, boolean full, boolean selected, LabelStyle style) {
        long hp = mob.health().orElseThrow();
        var max = book.max(mob);
        if (!full && hp >= max.value()) {
            return;
        }
        double left = HealthLabel.percent(hp, max);
        int color = HealthLabel.color(left, style.high, style.mid, style.low);
        if (style.kind.equals("shape")) {
            result.add(new Shape.Bar(tags.position(mob, -BAR_DROP), left / 100, color,
                    HealthLabel.beside(hp, max, style.number), selected));
            return;
        }
        String text = (selected ? "▶ " : "") + HealthLabel.text(hp, max, style.kind);
        result.add(new Shape.Label(tags.position(mob, 0), text, color, false, false));
    }

    // Keep indices into this update only. Equal tag text can belong to several nearby mobs.
    private static final class TagIndex {
        private List<NameTag> tags = List.of();
        private int[] first = new int[16];
        private int[] next = new int[16];
        private boolean indexed;

        void read(List<NameTag> tags) {
            this.tags = tags;
            indexed = false;
        }

        private int bucket(String line) {
            return (line.hashCode() & Integer.MAX_VALUE) % first.length;
        }

        private void index() {
            indexed = true;
            if (first.length < tags.size()) {
                first = new int[tags.size() * 2];
                next = new int[tags.size() * 2];
            } else {
                Arrays.fill(first, 0);
            }
            // One-based links leave zero as the end of a chain.
            for (int i = tags.size() - 1; i >= 0; i--) {
                int bucket = bucket(tags.get(i).text().strip());
                next[i] = first[bucket];
                first[bucket] = i + 1;
            }
        }

        /** Where the label goes, {@code shift} higher. */
        Vec3 position(Mob mob, double shift) {
            if (!indexed) index();
            Vec3 feet = mob.position();
            double top = mob.box().orElseThrow().max().y();
            int best = -1;
            double nearest = Double.POSITIVE_INFINITY;
            for (String line : mob.lines()) {
                if (!line.contains(mob.name())) continue;
                for (int i = first[bucket(line)] - 1; i >= 0; i = next[i] - 1) {
                    NameTag tag = tags.get(i);
                    if (!line.equals(tag.text().strip())) continue;
                    double dx = feet.x() - tag.position().x();
                    double dy = top - tag.position().y();
                    double dz = feet.z() - tag.position().z();
                    double distance = dx * dx + dy * dy + dz * dz;
                    if (distance < nearest || distance == nearest && i < best) {
                        best = i;
                        nearest = distance;
                    }
                }
            }
            double above = top + ABOVE_BODY;
            if (best < 0) return new Vec3(feet.x(), above + shift, feet.z());
            // A tag's own position is its stand's feet, which can sit right on the body, where the label would be hidden.
            Vec3 at = tags.get(best).position();
            return new Vec3(at.x(), Math.max(at.y() - BELOW_TAG, above) + shift, at.z());
        }
    }

    private void draw(List<Shape> labels) {
        if (!labels.equals(previous)) {
            previous = List.copyOf(labels);
            shapes.set(previous);
        }
        bars.set((long) labels.size());
    }

    static Element content(ValueReader values) {
        var name = values.get(TARGET_NAME);
        if (name.isEmpty()) {
            return Ui.hint("Hit a mob to see its health");
        }
        String title = values.get(TARGET_LEVEL).map(n -> "Lv" + n + " ").orElse("") + name.get();
        double pct = values.get(TARGET_PERCENT).orElse(0.0);
        Tone tone = HealthLabel.tone(pct);
        var max = new MaxHealthBook.Estimate(values.get(TARGET_MAX_HEALTH).orElse(0L),
                values.get(TARGET_MAX_EXACT).orElse(false));
        List<Element> rows = new ArrayList<>();
        rows.add(Ui.meter((float) (pct / 100), tone));
        rows.add(Ui.row("Health", values.get(TARGET_HEALTH).map(HealthLabel::number).orElse("?")
                + "/" + HealthLabel.maximum(max), tone));
        values.get(TARGET_DPS).ifPresent(speed -> rows.add(Ui.row("Damage/s", HealthLabel.number(speed))));
        values.get(TARGET_TIME_TO_KILL).ifPresent(s -> rows.add(Ui.row("Dies in", "~" + SkyblockCalendar.countdown(s))));
        return Ui.card(Ui.header(title, Ui.value(Math.round(pct) + "% HP", tone)), rows);
    }
}
