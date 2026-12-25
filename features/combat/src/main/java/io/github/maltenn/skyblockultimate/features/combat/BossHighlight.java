package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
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
import io.github.maltenn.skyblockultimate.api.world.Vec3;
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
    /** A line from the crosshair. Blocks in front hide it, so it never tells where a hidden boss is. */
    public static final Setting<Boolean> LINE = Setting.toggle("combat.boss_highlight.line", false);
    public static final Setting<Long> FRENZY = Setting.wholeNumber("combat.boss_highlight.frenzy", 5, 0, 50);
    /** Bloodfrenzy stacks of your Packmaster Soul, the Tier V Wolf boss. */
    public static final ValueKey<Long> FRENZY_STACKS = ValueKey.of("slayer.bloodfrenzy", Long.class);
    static final int POSSESSED = 0xFFFF7DE9;

    private Settings settings;
    private boolean warned;

    @Override
    public void activate(FeatureContext context) {
        Mobs mobs = context.service(Mobs.class);
        settings = context.service(Settings.class);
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
        ValuePublisher<Long> frenzy = context.own(values.publish(FRENZY_STACKS));
        Alerts alerts = context.service(Alerts.class);
        warned = false;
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
                frenzy.clear();
                warned = false;
                rate.reset();
                box.set(List.of());
                return;
            }
            mob.health().ifPresentOrElse(health::set, health::clear);
            if (mob.health().isPresent()) {
                rate.sample(mob.id(), clock.instant(), mob.health().getAsLong());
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
            boolean soul = mob.name().equals(WolfFight.NAME);
            var wolf = soul ? WolfFight.read(mob.lines()) : WolfFight.State.NONE;
            phase(mob.lines()).or(() -> Optional.of(wolf.state()).filter(s -> !s.isEmpty()))
                    .ifPresentOrElse(phase::set, phase::clear);
            if (soul) frenzy.set(wolf.stacks());
            else frenzy.clear();
            long limit = settings.get(FRENZY);
            boolean high = limit > 0 && wolf.stacks() >= limit;
            if (high && !warned) alerts.line("Right-click! " + wolf.stacks() + " Bloodfrenzy", 3);
            warned = high;
            box.set(shapes(mob, soul && WolfFight.possessing(mob)));
        });
    }

    /** Never through walls: the marks show only what you can already see. */
    private List<Shape> shapes(Mob mob, boolean possessing) {
        var body = mob.box().orElse(null);
        if (body == null) return List.of();
        int color = possessing ? POSSESSED : shieldColor(mob.lines()).orElseGet(() -> color(settings.get(COLOR)));
        var shapes = new ArrayList<Shape>(3);
        if (settings.get(BOX)) {
            shapes.add(new Shape.Outline(body.grow(0.1), color, false, false));
            if (possessing) {
                shapes.add(new Shape.Label(new Vec3(body.center().x(), body.max().y() + 1.6, body.center().z()),
                        "Boss is in here", color, false, false));
            }
        }
        if (settings.get(LINE)) shapes.add(new Shape.Lead(body.center(), color));
        return shapes;
    }

    /** The colour of the Hellion Shield a Blaze boss or demon shows, so the box names the dagger mode. */
    static OptionalInt shieldColor(List<String> lines) {
        for (String line : lines) {
            Matcher shield = BlazeDaggers.SHIELD.compiled().matcher(line);
            if (shield.find()) return OptionalInt.of(Attunement.valueOf(shield.group("attunement")).color());
        }
        return OptionalInt.empty();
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
