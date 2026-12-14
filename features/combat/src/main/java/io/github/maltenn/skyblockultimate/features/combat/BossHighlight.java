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
import java.time.InstantSource;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
     * ({@code 12 hits}) or Inferno Demonlord's attunement ({@code ASHEN}). Unverified wording.
     */
    public static final ValueKey<String> PHASE = ValueKey.of("slayer.boss_phase", String.class);
    /** Your damage per second on the boss over the last {@link DamageRate#WINDOW}. */
    public static final ValueKey<Long> DPS = ValueKey.of("slayer.boss_dps", Long.class);
    /** Seconds until the boss dies at that rate. */
    public static final ValueKey<Long> TIME_TO_KILL = ValueKey.of("slayer.boss_time_to_kill", Long.class);
    public static final Setting<Boolean> BOX = Setting.toggle("combat.boss_highlight.box", true);
    public static final Setting<String> COLOR = Setting.text("combat.boss_highlight.color", "FFFF5555");

    /** The countdown tag under a slayer boss, such as {@code 03:59}. */
    private static final Pattern TIMER_LINE = Pattern.compile("\\d{1,2}:\\d{2}");
    private static final Pattern HITS = Pattern.compile("(\\d+) Hits?\\b");
    private static final Pattern ATTUNEMENT = Pattern.compile("\\b(ASHEN|SPIRIT|CRYSTAL|AURIC)\\b");

    @Override
    public void activate(FeatureContext context) {
        Mobs mobs = context.service(Mobs.class);
        Settings settings = context.service(Settings.class);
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
        context.own(mobs.need());
        context.on(MobsUpdated.class, e -> {
            Optional<Mob> boss = e.mobs().stream().filter(m -> m.boss() && m.ownedByPlayer()).findFirst();
            if (boss.isEmpty()) {
                health.clear();
                maxHealth.clear();
                timer.clear();
                phase.clear();
                dps.clear();
                ttk.clear();
                rate.reset();
                box.set(List.of());
                return;
            }
            Mob mob = boss.get();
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
            mob.lines().stream().filter(l -> TIMER_LINE.matcher(l).matches()).findFirst()
                    .ifPresentOrElse(timer::set, timer::clear);
            phase(mob.lines()).ifPresentOrElse(phase::set, phase::clear);
            if (settings.get(BOX) && mob.box().isPresent()) {
                // Never through walls: the highlight shows only what you can already see.
                box.set(List.of(new Shape.Outline(mob.box().get().grow(0.1), color(settings.get(COLOR)), false, false)));
            } else {
                box.set(List.of());
            }
        });
    }

    /** The boss's current demand from its tags: {@code 12 hits} or an attunement word. */
    static Optional<String> phase(List<String> lines) {
        for (String line : lines) {
            Matcher hits = HITS.matcher(line);
            if (hits.find()) {
                return Optional.of(hits.group(1) + " hits");
            }
            Matcher attunement = ATTUNEMENT.matcher(line);
            if (attunement.find()) {
                return Optional.of(attunement.group(1));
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
