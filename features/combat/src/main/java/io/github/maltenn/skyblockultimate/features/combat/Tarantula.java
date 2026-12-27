package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "combat.tarantula", islands = {"combat_1", "spiders_den", "crimson_isle"})
public final class Tarantula implements Feature {
    private static final String PREFIX = "combat.tarantula.";
    private static final String BROOD = "Tarantula Broodfather";
    private static final int INVULNERABLE_COLOR = 0xFFFFD84A;
    private static final int SAC_COLOR = 0xFFFF9E64;
    public static final Setting<Boolean> TITLE = Setting.toggle(PREFIX + "title", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false);
    public static final Setting<Boolean> OUTLINE = Setting.toggle(PREFIX + "outline", true);
    public static final Setting<Boolean> EGG_SACS = Setting.toggle(PREFIX + "egg_sacs", true);
    public static final Setting<Boolean> SAC_ALERT = Setting.toggle(PREFIX + "sac_alert", true);
    public static final Setting<Long> SAC_RANGE = Setting.wholeNumber(PREFIX + "sac_range", 16, 6, 32);

    public static final ValueKey<Long> TIER = ValueKey.of("slayer.tarantula_tier", Long.class);
    public static final ValueKey<String> PHASE = ValueKey.of("slayer.tarantula_phase", String.class);
    public static final ValueKey<Boolean> INVULNERABLE = ValueKey.of("slayer.tarantula_invulnerable", Boolean.class);
    public static final ValueKey<Double> SECONDS = ValueKey.of("slayer.tarantula_invulnerable_seconds", Double.class);
    public static final ValueKey<Double> LAST = ValueKey.of("slayer.tarantula_last_invulnerable", Double.class);
    public static final ValueKey<Long> SACS = ValueKey.of("slayer.tarantula_egg_sacs", Long.class);
    public static final ValueKey<Long> LOWEST = ValueKey.of("slayer.tarantula_egg_sac_seconds", Long.class);

    private ValuePublisher<Long> tier, count, lowest;
    private ValuePublisher<String> phase;
    private ValuePublisher<Boolean> invulnerable;
    private ValuePublisher<Double> seconds, last;
    private InstantSource clock;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private Mobs mobs;
    private WorldShapes.Handle shapes;
    private Subscription demand;
    private TarantulaFight fight;
    private long questTier;
    private EggSacs eggs = new EggSacs();
    private Map<Integer, EggSacs.Mark> marks = Map.of();
    private Integer outlined;
    private boolean active;
    private long shownCount = -1, shownLowest = -1;
    private double elapsed = -1;

    @Override
    public void activate(FeatureContext context) {
        SlayerSidebar.READING.join(context);
        clock = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        mobs = context.service(Mobs.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.category(MarkerLook.HELPERS);
        shapes.living();
        var values = context.service(Values.class);
        tier = context.own(values.publish(TIER));
        phase = context.own(values.publish(PHASE));
        invulnerable = context.own(values.publish(INVULNERABLE));
        seconds = context.own(values.publish(SECONDS));
        last = context.own(values.publish(LAST));
        count = context.own(values.publish(SACS));
        lowest = context.own(values.publish(LOWEST));
        context.own(() -> {
            reset();
            if (demand != null) demand.close();
        });
        quest(values.get(SlayerTracker.BOSS));
        context.own(values.observe(SlayerTracker.BOSS, this::quest));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> reset()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> reset()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> reset()));
        context.own(settings.onChange(OUTLINE, ignored -> draw(true)));
        context.own(settings.onChange(EGG_SACS, ignored -> draw(true)));
        context.own(settings.onChange(SAC_RANGE, ignored -> scan(false)));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), TarantulaPatterns.HATCHLINGS, match -> {
            if (fight != null) {
                long now = clock.millis();
                update(fight.hatchlings(now), now);
            }
        }));
        context.on(MobDied.class, death -> {
            if (fight != null) {
                long now = clock.millis();
                update(fight.died(death.id(), now), now);
            }
        });
        context.on(MobsUpdated.class, ignored -> read());
    }

    private void quest(Optional<String> line) {
        reset();
        String name = line.orElse("");
        questTier = name.startsWith(BROOD + " ") ? switch (name.substring(BROOD.length() + 1)) {
            case "I" -> 1;
            case "II" -> 2;
            case "III" -> 3;
            case "IV" -> 4;
            case "V" -> 5;
            default -> 0;
        } : 0;
        if (questTier > 0) {
            if (demand == null) demand = mobs.need();
        } else if (demand != null) {
            demand.close();
            demand = null;
        }
    }

    private void reset() {
        if (fight == null) return;
        long now = clock.millis();
        update(fight.gone(now), now);
        fight = null;
    }

    private void read() {
        if (demand == null) return;
        if (mobs.player().isEmpty()) {
            reset();
            return;
        }
        Mob boss = null;
        for (Mob mob : mobs.nearby()) {
            if (!mob.ownedByPlayer()) continue;
            if (mob.name().equalsIgnoreCase("Conjoined Brood")) {
                boss = mob;
                break;
            }
            if (boss == null && mob.name().equalsIgnoreCase(BROOD)) boss = mob;
        }
        if (fight == null && boss == null) return;
        if (fight == null) fight = new TarantulaFight(questTier);
        long now = clock.millis();
        update(fight.read(boss, now), now);
        if (fight.visible() != null) scan(true);
    }

    private void update(List<TarantulaFight.Event> events, long now) {
        for (var event : events) {
            switch (event) {
                case TarantulaFight.Gone ignored -> {
                    active = false;
                    shownCount = shownLowest = -1;
                    eggs = new EggSacs();
                    tier.clear();
                    phase.clear();
                    last.clear();
                    invulnerable.clear();
                    seconds.clear();
                    count.clear();
                    lowest.clear();
                }
                case TarantulaFight.Invulnerable ignored -> {
                    invulnerable.set(true);
                    elapsed = 0;
                    seconds.set(0.0);
                    if (settings.get(TITLE)) alerts.title("Kill hatchlings", 1.5);
                    if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
                    triggers.fire(Id.of("slayer.tarantula_invulnerable"), Map.of("tier", questTier));
                }
                case TarantulaFight.Vulnerable end -> {
                    invulnerable.set(false);
                    seconds.clear();
                    last.set(end.lasted());
                    triggers.fire(Id.of("slayer.tarantula_vulnerable"),
                            Map.of("lasted", end.lasted(), "reason", end.reason()));
                }
                case TarantulaFight.Conjoined ignored -> {
                    if (!active) begin();
                    phase.set("conjoined");
                    triggers.fire(Id.of("slayer.tarantula_conjoined"), Map.of("tier", questTier));
                }
            }
        }
        if (!active && fight.visible() != null) {
            begin();
            if (fight.phase() != null) phase.set(fight.phase());
        }
        if (fight.invulnerable() && elapsed != fight.seconds(now)) {
            elapsed = fight.seconds(now);
            seconds.set(elapsed);
        }
        boolean hide = fight.visible() == null && !marks.isEmpty();
        if (hide) {
            marks = Map.of();
            if (active) totals(0, -1);
        }
        draw(hide);
    }

    private void begin() {
        active = true;
        tier.set(questTier);
        invulnerable.set(false);
    }

    private void totals(long total, long minimum) {
        if (shownCount != total) count.set(total);
        if (shownLowest != minimum) {
            if (minimum < 0) lowest.clear();
            else lowest.set(minimum);
        }
        shownCount = total;
        shownLowest = minimum;
    }

    private void scan(boolean announce) {
        if (fight == null || fight.visible() == null) return;
        var read = eggs.read(mobs.nameTags(), fight.visible().position(), settings.get(SAC_RANGE), clock.millis());
        long total = read.sacs().size();
        totals(total, read.lowest());
        var next = EggSacs.marks(read.sacs(), mobs.heads());
        boolean changed = !marks.keySet().equals(next.keySet());
        marks = next;
        if (changed) draw(true);
        if (announce && read.added() > 0) {
            if (settings.get(SAC_ALERT)) alerts.urgent("Egg sac", 1.5);
            triggers.fire(Id.of("slayer.tarantula_egg_sac"),
                    Map.of("count", read.added(), "total", total, "seconds", read.lowest()));
        }
    }

    private void draw(boolean force) {
        Mob boss = fight == null ? null : fight.visible();
        Integer id = boss != null && fight.invulnerable() && settings.get(OUTLINE)
                && boss.box().isPresent() ? boss.id() : null;
        if (!force && Objects.equals(outlined, id)) return;
        outlined = id;
        var draw = new ArrayList<Shape>();
        if (id != null) draw.add(new Shape.Outline(boss.box().orElseThrow().grow(.2), INVULNERABLE_COLOR, false, false));
        if (boss != null && settings.get(EGG_SACS)) {
            for (var mark : marks.values()) draw.add(new Shape.Outline(mark.box(), SAC_COLOR, false, false));
        }
        shapes.set(draw);
    }

    static void rows(List<Element> rows, ValueReader values) {
        if (values.get(TIER).isEmpty()) return;
        values.get(PHASE).ifPresent(p -> rows.add(Ui.row("Phase",
                p.equals("conjoined") ? "2/2 · Conjoined Brood" : "1/2 · Broodfather", Tone.INFO)));
        values.get(SECONDS).ifPresent(s -> rows.add(Ui.row("Invulnerable", "Kill hatchlings · " + s + "s", Tone.DANGER)));
        long sacs = values.get(SACS).orElse(0L);
        if (sacs > 0) rows.add(Ui.row("Egg sacs", "×" + sacs
                + values.get(LOWEST).map(s -> " · " + s + "s").orElse(""), Tone.WARNING));
    }
}
