package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.combat.DaggerAdvice.Attunement;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.regex.Matcher;

/**
 * Your own slayer boss (roadmap area 9, features 3 and 5): a box around it, drawn only where you
 * can see it (never through walls), and its health and timer as values for the slayer HUD:
 * {@code slayer.boss_health}, {@code slayer.boss_max_health}, {@code slayer.boss_timer}.
 * Other players' bosses are left alone.
 */
@RegisterFeature(id = "combat.boss_highlight")
public final class BossHighlight implements Feature {
    public static final ValueKey<Long> HEALTH = ValueKey.of("slayer.boss_health", Long.class);
    public static final ValueKey<Long> MAX_HEALTH = ValueKey.of("slayer.boss_max_health", Long.class);
    public static final ValueKey<String> TIMER = ValueKey.of("slayer.boss_timer", String.class);
    /**
     * What the boss needs from you right now, from its name tags: Voidgloom's hit shield
     * ({@code 12 hits}) or Inferno Demonlord's attunement ({@code ASHEN}).
     */
    public static final ValueKey<String> PHASE = ValueKey.of("slayer.boss_phase", String.class);
    /** Your damage per second on the boss over the last {@link DamageRate#WINDOW}. */
    public static final ValueKey<Long> DPS = ValueKey.of("slayer.boss_dps", Long.class);
    /** Seconds until the boss dies at that rate. */
    public static final ValueKey<Long> TIME_TO_KILL = ValueKey.of("slayer.boss_time_to_kill", Long.class);
    public static final Setting<Boolean> BOX = Setting.toggle("combat.boss_highlight.box", true);
    public static final Setting<String> COLOR = Setting.text("combat.boss_highlight.color", "FFFF5555");
    /** A line from the crosshair while you can see the boss, so it never tells where a hidden one is. */
    public static final Setting<Boolean> LINE = Setting.toggle("combat.boss_highlight.line", false);

    private Settings settings;
    private CrosshairLine line;

    private Mob shown;

    @Override
    public void activate(FeatureContext context) {
        Mobs mobs = context.service(Mobs.class);
        settings = context.service(Settings.class);
        line = new CrosshairLine(context);
        Values values = context.service(Values.class);
        ValuePublisher<Long> health = context.own(values.publish(HEALTH));
        ValuePublisher<Long> maxHealth = context.own(values.publish(MAX_HEALTH));
        ValuePublisher<String> timer = context.own(values.publish(TIMER));
        ValuePublisher<String> phase = context.own(values.publish(PHASE));
        ValuePublisher<Long> dps = context.own(values.publish(DPS));
        ValuePublisher<Long> ttk = context.own(values.publish(TIME_TO_KILL));
        InstantSource clock = context.service(InstantSource.class);
        DamageRate rate = new DamageRate();
        WorldShapes.Handle box = context.own(context.service(WorldShapes.class).add(List.of()));
        shown = null;
        Runnable draw = () -> box.set(outline(shown, values));
        context.own(mobs.need());
        context.on(MobsUpdated.class, e -> {
            Mob mob = ownedBoss(e.mobs());
            if (mob == null) {
                health.clear();
                maxHealth.clear();
                timer.clear();
                phase.clear();
                dps.clear();
                ttk.clear();
                rate.reset();
                shown = null;
                draw.run();
                return;
            }
            mob.health().ifPresentOrElse(health::set, health::clear);
            if (mob.health().isPresent()) {
                // A Packmaster Soul moves from wolf to wolf, so the body changes in the middle of the fight.
                rate.sample(mob.name().equals(PackFight.SOUL) ? -1 : mob.id(), clock.instant(), mob.health().getAsLong());
                rate.perSecond(clock.instant()).ifPresentOrElse(d -> {
                    dps.set(Math.round(d));
                    ttk.set(Math.round(Math.ceil(mob.health().getAsLong() / d)));
                }, () -> {
                    dps.clear();
                    ttk.clear();
                });
            }
            mob.maxHealth().ifPresentOrElse(maxHealth::set, maxHealth::clear);
            FightPatterns.timer(mob.lines()).ifPresentOrElse(timer::set, timer::clear);
            phase(mob.lines()).ifPresentOrElse(phase::set, phase::clear);
            shown = mob;
            draw.run();
        });
        // The dagger feature may read the same mobs after us, and a dagger flips between two reads.
        context.own(values.observe(BlazeDaggers.ATTUNEMENT, need -> draw.run()));
        context.own(values.observe(BlazeDaggers.ACTION, action -> draw.run()));
    }

    /**
     * Never through walls: the highlight shows only what you can already see. A Demonlord's box takes the colour of
     * the attunement it needs, and is lightly filled while the dagger in your hand has it.
     */
    private List<Shape> outline(Mob mob, Values values) {
        // While it sits in a wolf, Packmaster marks that one, once it is sure which.
        if (mob == null || mob.box().isEmpty() || values.get(Packmaster.STATE).orElse("").equals("possessing")) {
            return List.of();
        }
        var need = settings.get(BlazeDaggers.BOX) && values.get(BlazeDaggers.ATTUNEMENT).isPresent()
                ? BlazeDaggers.need(mob.lines()) : null;
        boolean ready = need != null && values.get(BlazeDaggers.ATTUNEMENT).filter(need.key()::equals).isPresent()
                && values.get(BlazeDaggers.ACTION).filter("hit"::equals).isPresent();
        int color = need == null ? color(settings.get(COLOR)) : need.argb;
        var shapes = new ArrayList<Shape>(2);
        if (settings.get(BOX)) shapes.add(new Shape.Outline(mob.box().get().grow(0.1), color, ready, false));
        if (settings.get(LINE)) line.add(shapes, mob.box().get(), color);
        return shapes;
    }

    private static Mob ownedBoss(List<Mob> mobs) {
        for (Mob mob : mobs) {
            if (mob.boss() && mob.ownedByPlayer()) return mob;
        }
        return null;
    }

    /** The boss's current demand from its tags: {@code 12 hits} or an attunement word. */
    static Optional<String> phase(List<String> lines) {
        for (String line : lines) {
            Matcher hits = FightPatterns.HITS.compiled().matcher(line);
            if (hits.find()) {
                return Optional.of(hits.group(1) + " hits");
            }
            Matcher attunement = BlazeDaggers.SHIELD.compiled().matcher(line);
            if (attunement.find()) {
                return Optional.of(attunement.group("attunement"));
            }
        }
        return Optional.empty();
    }

    /** {@code AARRGGBB} or {@code RRGGBB} hex; anything else is the default red. */
    static int color(String hex) {
        String h = hex.strip().replace("#", "");
        try {
            long v = Long.parseLong(h, 16);
            return h.length() <= 6 ? (int) (0xFF000000L | v) : (int) v;
        } catch (NumberFormatException e) {
            return 0xFFFF5555;
        }
    }
}
