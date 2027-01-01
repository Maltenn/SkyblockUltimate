package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.Instant;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "combat.kuudra_health", islands = {"kuudras_hollow", "kuudra"})
public final class KuudraHealth implements Feature {
    private static final String PREFIX = "combat.kuudra_health.";
    public static final Setting<Boolean> BOX = Setting.toggle(PREFIX + "box", true);
    public static final Setting<Boolean> LABEL = Setting.toggle(PREFIX + "label", true);
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<String> STYLE = Setting.choice(PREFIX + "style", "percent", "percent", "numbers").onlyIf(LABEL);
    public static final Setting<Long> ALERT_PERCENT = Setting.wholeNumber(PREFIX + "alert_percent", 0, 0, 99);
    public static final Setting<String> COLOR = Setting.color(PREFIX + "color", "FFFF55FF").onlyIf(BOX);

    public static final ValueKey<Long> HEALTH = ValueKey.of("combat.kuudra_boss_health", Long.class);
    public static final ValueKey<Long> MAX_HEALTH = ValueKey.of("combat.kuudra_boss_max_health", Long.class);
    public static final ValueKey<Boolean> MAX_EXACT = ValueKey.of("combat.kuudra_boss_max_exact", Boolean.class);
    public static final ValueKey<Double> PERCENT = ValueKey.of("combat.kuudra_boss_percent", Double.class);
    /** Kuudra's own health in the Infernal lair. Absent in every other fight. */
    public static final ValueKey<Long> LAIR_HEALTH = ValueKey.of("combat.kuudra_lair_health", Long.class);
    public static final ValueKey<Double> LAIR_PERCENT = ValueKey.of("combat.kuudra_lair_percent", Double.class);
    public static final ValueKey<Long> DPS = ValueKey.of("combat.kuudra_boss_dps", Long.class);
    public static final ValueKey<Long> TIME_TO_KILL = ValueKey.of("combat.kuudra_boss_time_to_kill", Long.class);
    public static final ValueKey<Boolean> SEEN = ValueKey.of("combat.kuudra_boss_seen", Boolean.class);
    public static final ValueKey<Double> DISTANCE = ValueKey.of("combat.kuudra_boss_distance", Double.class);
    public static final ValueKey<Long> TIER = ValueKey.of("combat.kuudra_tier", Long.class);
    private static final ValueKey<Boolean> VISIBLE = ValueKey.of("combat.kuudra_health_visible", Boolean.class);

    // Our display colours and milestones, pending a live run.
    private static final int HIGH = 0xFF67E89E, MID = 0xFFFFCD65, LOW = 0xFFFF687A;
    /**
     * The game shows Kuudra with 100,000 health in every tier. In the Infernal lair the last quarter of that stands for
     * 240 million (Odin KuudraInfo.kt, "scaled health").
     */
    private static final double SHOWN = 100_000, LAIR_SHOWN = 25_000, LAIR_REAL = 240_000_000, LAIR_SCALE = LAIR_REAL / LAIR_SHOWN;
    private static final List<Integer> STEPS = List.of(75, 50, 25, 10);
    private static final Id SPOTTED = Id.of("combat.kuudra_boss_spotted");
    private static final Id STEP = Id.of("combat.kuudra_boss_step");

    private final KuudraHealthBook book = new KuudraHealthBook();
    private final DamageRate rate = new DamageRate();
    private Mobs mobs;
    private Settings settings;
    private InstantSource clock;
    private Alerts alerts;
    private Triggers triggers;
    private Values values;
    private WorldShapes.Handle shapes;
    private ValuePublisher<Long> health, maximum, dps, left, tier, lairHealth;
    private ValuePublisher<Double> percent, distance, lairPercent;
    private ValuePublisher<Boolean> exact, seen, visible;
    private OptionalInt lastId = OptionalInt.empty();
    private BodySeen body;
    private Instant expires;
    private boolean warned;
    private Box drawn;
    private String lastLabel = "";
    private int lastColor;
    private List<Shape> previous = List.of();

    @Override
    public void activate(FeatureContext context) {
        KuudraPhase.READING.join(context);
        mobs = context.service(Mobs.class);
        context.own(mobs.need());
        context.own(mobs.watchBodies(Set.of(KuudraBody.TYPE)));
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        values = context.service(Values.class);
        health = context.own(values.publish(HEALTH));
        maximum = context.own(values.publish(MAX_HEALTH));
        exact = context.own(values.publish(MAX_EXACT));
        percent = context.own(values.publish(PERCENT));
        lairHealth = context.own(values.publish(LAIR_HEALTH));
        lairPercent = context.own(values.publish(LAIR_PERCENT));
        dps = context.own(values.publish(DPS));
        left = context.own(values.publish(TIME_TO_KILL));
        seen = context.own(values.publish(SEEN));
        distance = context.own(values.publish(DISTANCE));
        tier = context.own(values.publish(TIER));
        visible = context.own(values.publish(VISIBLE));

        context.own(values.observe(SkyblockValues.ISLAND, ignored -> reset()));
        context.own(values.observe(SkyblockValues.AREA, ignored -> readTier()));
        context.own(values.observe(KuudraSupplies.PHASE, phase -> {
            if (phase.filter("arrival"::equals).isPresent()) reset();
        }));
        for (Setting<?> setting : List.of(BOX, LABEL, HUD, STYLE, ALERT_PERCENT, COLOR)) {
            context.own(settings.onChange(setting, ignored -> {
                if (setting == BOX || setting == COLOR) drawn = null;
                refresh();
            }));
        }
        reset();
        context.on(MobsUpdated.class, ignored -> update());
        context.own(context.service(Hud.class).add(HudWidget.builder("combat.kuudra_health").hiddenByDefault().takesTurns("combat.kuudra_supplies", 10)
                .name("Kuudra health").placement(Placement.below(Id.of("combat.kuudra_supplies"), 4))
                .show(Show.ALWAYS).content(KuudraHealth::content)
                .preview(VISIBLE, true).preview(SEEN, true).preview(DISTANCE, 65.4)
                .preview(HEALTH, 63_000L).preview(MAX_HEALTH, 100_000L).preview(MAX_EXACT, false)
                .preview(PERCENT, 63.0).preview(DPS, 3000L).preview(TIME_TO_KILL, 21L)
                .preview(KuudraSupplies.PHASE, "fuel").preview(TIER, 5L).build()));
    }

    private void readTier() {
        var match = KuudraPatterns.TIER.compiled().matcher(values.get(SkyblockValues.AREA).orElse(""));
        if (match.matches()) tier.set(Long.parseLong(match.group("tier")));
        else tier.clear();
    }

    private void reset() {
        book.reset();
        lastId = OptionalInt.empty();
        warned = false;
        body = null;
        clearHealth();
        distance.clear();
        readTier();
        refresh();
    }

    private void clearHealth() {
        expires = null;
        health.clear();
        maximum.clear();
        exact.clear();
        percent.clear();
        lairHealth.clear();
        lairPercent.clear();
        rate.reset();
        dps.clear();
        left.clear();
    }

    private void update() {
        Instant now = clock.instant();
        body = mobs.bodiesAvailable() ? KuudraBody.pick(mobs.bodies(), lastId).orElse(null) : null;
        if (body == null) {
            distance.clear();
            if (!mobs.bodiesAvailable() || (expires != null && !now.isBefore(expires))) clearHealth();
            refresh();
            return;
        }

        boolean first = lastId.isEmpty();
        if (first || lastId.getAsInt() != body.id()) {
            rate.reset();
            lastId = OptionalInt.of(body.id());
        }
        double metres = mobs.player().map(p -> tenth(p.distanceTo(body.box().center()))).orElse(-1.0);
        if (metres >= 0) distance.set(metres);
        else distance.clear();
        if (body.health().isPresent()) sample(now);
        else clearHealth();
        refresh();

        long level = values.get(TIER).orElse(-1L);
        if (first) triggers.fire(SPOTTED, Map.of("distance", metres, "tier", level));
        if (body.health().isEmpty()) return;
        for (int step : book.crossed(STEPS)) {
            triggers.fire(STEP, Map.of("percent", (long) step, "tier", level,
                    "health", Math.round(body.health().getAsDouble())));
        }
        // The same percentage as on the card.
        double shown = values.get(LAIR_PERCENT).orElseGet(book::percent);
        long threshold = settings.get(ALERT_PERCENT);
        if (!warned && threshold > 0 && shown <= threshold) {
            warned = true;
            alerts.title("Kuudra " + Math.round(shown) + "%", 2);
        }
    }

    private void sample(Instant now) {
        double raw = body.health().orElseThrow();
        long hp = Math.round(raw);
        book.update(body.id(), raw, body.maxHealth());
        expires = now.plusSeconds(10);
        health.set(hp);
        maximum.set(Math.round(book.max()));
        exact.set(book.exact());
        percent.set(tenth(book.percent()));
        // Without the usual maximum the scale is unknown, so the shown numbers stay.
        boolean lair = raw <= LAIR_SHOWN && Math.round(book.max()) == SHOWN && values.get(TIER).orElse(0L) == 5;
        // The damage until now is of the other measure.
        if (lair != values.get(LAIR_HEALTH).isPresent()) rate.reset();
        if (lair) {
            lairHealth.set(Math.round(raw * LAIR_SCALE));
            lairPercent.set(tenth(100 * raw / LAIR_SHOWN));
        } else {
            lairHealth.clear();
            lairPercent.clear();
        }
        rate.sample(body.id(), now, hp);
        rate.perSecond(now).ifPresentOrElse(speed -> {
            dps.set(Math.round(lair ? speed * LAIR_SCALE : speed));
            left.set((long) Math.ceil(hp / speed));
        }, () -> {
            dps.clear();
            left.clear();
        });
    }

    private static double tenth(double n) {
        return Math.round(n * 10) / 10.0;
    }

    private void refresh() {
        // Unknown seen distinguishes a failed reader from a working scan with no match.
        if (mobs.bodiesAvailable()) seen.set(body != null);
        else seen.clear();
        visible.set(settings.get(HUD) && (lastId.isPresent() || !mobs.bodiesAvailable())
                && values.get(SkyblockValues.ISLAND).map(Islands::id).filter("kuudras_hollow"::equals).isPresent());
        draw();
    }

    private void draw() {
        if (body == null) {
            drawn = null;
            replace(List.of());
            return;
        }
        Box box = body.box();
        double pct = values.get(LAIR_PERCENT).orElseGet(() -> tenth(book.percent()));
        int color = switch (HealthLabel.tone(pct)) {
            case SUCCESS -> HIGH;
            case WARNING -> MID;
            default -> LOW;
        };
        String label = "";
        if (settings.get(LABEL) && body.health().isPresent()) {
            label = "Kuudra " + (settings.get(STYLE).equals("numbers")
                    ? numbers(values) : Math.round(pct) + "%");
        }
        if (drawn != null && drawn.min().distanceTo(box.min()) <= 0.05
                && drawn.max().distanceTo(box.max()) <= 0.05 && label.equals(lastLabel)
                && (label.isEmpty() || lastColor == color)) return;
        drawn = box;
        lastLabel = label;
        lastColor = color;
        var next = new ArrayList<Shape>(2);
        if (settings.get(BOX)) {
            next.add(new Shape.Outline(box.grow(0.2), ColorCode.of(settings.get(COLOR), COLOR), false, false));
        }
        if (!label.isEmpty()) {
            Vec3 center = box.center();
            Vec3 top = new Vec3(center.x(), box.max().y() + 0.25, center.z());
            next.add(new Shape.Label(top, label, color, false, false));
        }
        replace(next);
    }

    private void replace(List<Shape> next) {
        if (!previous.equals(next)) {
            previous = List.copyOf(next);
            shapes.set(previous);
        }
    }

    private static String numbers(ValueReader reader) {
        var lair = reader.get(LAIR_HEALTH);
        if (lair.isPresent()) return HealthLabel.number(lair.get()) + "/" + HealthLabel.number((long) LAIR_REAL);
        return HealthLabel.number(reader.get(HEALTH).orElseThrow()) + "/"
                + (reader.get(MAX_EXACT).orElse(false) ? "" : "~")
                + HealthLabel.number(reader.get(MAX_HEALTH).orElseThrow());
    }

    static Element content(ValueReader reader) {
        if (!reader.get(VISIBLE).orElse(false)) return Element.EMPTY;
        if (reader.get(SEEN).isEmpty()) {
            return Ui.card(Ui.header("Kuudra"), List.of(Ui.hint("Cannot find Kuudra right now")));
        }
        var rows = new ArrayList<Element>();
        var pct = reader.get(LAIR_PERCENT).or(() -> reader.get(PERCENT));
        String name = reader.get(TIER).map(n -> "Kuudra T" + n).orElse("Kuudra");
        var header = Ui.header(name);
        if (pct.isPresent()) {
            double value = pct.get();
            Tone tone = HealthLabel.tone(value);
            header = Ui.header(name, Ui.value(Math.round(value) + "% HP", tone));
            rows.add(Ui.meter((float) (value / 100), tone));
            rows.add(Ui.row("Health", numbers(reader), tone));
            reader.get(DPS).ifPresent(speed -> rows.add(Ui.row("Team damage/s", HealthLabel.number(speed))));
            reader.get(TIME_TO_KILL).ifPresent(seconds -> rows.add(Ui.row("Dies in", "~" + SkyblockCalendar.countdown(seconds))));
        }
        boolean fuelTier = KuudraPatterns.fuelTier(reader);
        String phase = switch (reader.get(KuudraSupplies.PHASE).orElse("")) {
            case "supplies" -> "Supplies";
            case "build" -> "Build";
            case "fuel" -> fuelTier ? "Fuel" : "DPS";
            case "boss" -> "Lair";
            case "done" -> "Done";
            default -> "";
        };
        if (!phase.isEmpty() && !(fuelTier && KuudraOverviewCard.names(reader))) rows.add(Ui.row("Phase", phase));
        if (!reader.get(SEEN).orElse(false)) rows.add(Ui.hint("Out of sight"));
        return Ui.card(header, rows);
    }
}
