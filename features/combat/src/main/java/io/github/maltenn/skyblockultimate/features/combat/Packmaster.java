package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.ParticleSent;
import io.github.maltenn.skyblockultimate.api.world.Particles;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.SoundHeard;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;

/** Your own wolf boss: its Bloodfrenzy, and on tier V the wolf it possesses and when it can be hurt. */
@RegisterFeature(id = "combat.packmaster")
public final class Packmaster implements Feature {
    private static final String PREFIX = "combat.packmaster.";
    public static final Setting<Boolean> MARK = Setting.toggle(PREFIX + "mark", true);
    public static final Setting<String> COLOR = Setting.color(PREFIX + "color", "FF55FFFF");
    public static final Setting<Boolean> VULNERABLE_ALERT = Setting.toggle(PREFIX + "vulnerable_alert", false);
    public static final Setting<Long> FRENZY_ALERT = Setting.wholeNumber(PREFIX + "frenzy_alert", 0, 0, 20);
    public static final Setting<Boolean> MUTE_REPELLENT = Setting.toggle(PREFIX + "mute_repellent", false);

    public static final ValueKey<Long> PHASE = ValueKey.of("slayer.packmaster_phase", Long.class);
    /** {@code seen}, {@code possessing} or {@code vulnerable}. */
    public static final ValueKey<String> STATE = ValueKey.of("slayer.packmaster_state", String.class);
    public static final ValueKey<String> WOLF = ValueKey.of("slayer.packmaster_wolf", String.class);
    public static final ValueKey<Long> SECONDS = ValueKey.of("slayer.packmaster_vulnerable_seconds", Long.class);
    public static final ValueKey<Long> SHIELD = ValueKey.of("slayer.packmaster_protected", Long.class);
    public static final ValueKey<Long> FRENZY = ValueKey.of("slayer.packmaster_bloodfrenzy", Long.class);

    /** Their right click takes half of the Bloodfrenzy away (item lore). */
    private static final Set<String> SMASHERS = Set.of("EDIBLE_MACE", "SHAMAN_SWORD", "POOCH_SWORD");
    private static final Set<String> SOUNDS = Set.of("minecraft:entity.evoker_fangs.attack",
            "minecraft:entity.llama.spit", "minecraft:entity.enderman.teleport", "minecraft:entity.generic.explode");

    /** The Wolf Repellent's two sounds, each known by its pitch. Source: SkyHanni WolfSlayerFeatures.kt; OBSERVED */
    static final List<Sounds.Exact> REPELLENT = List.of(pitched("minecraft:item.trident.riptide_1", 113),
            pitched("minecraft:entity.generic.extinguish_fire", 100));

    private PackFight fight;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource clock;
    private Mobs mobs;
    private Sounds sounds;
    private Particles particles;
    private WorldShapes.Handle shapes;
    private ValuePublisher<Long> phase, seconds, shield, frenzy;
    private ValuePublisher<String> state, wolf;
    private Subscription demand, heard, seen;
    private final List<Subscription> muted = new ArrayList<>();
    private boolean active, enraged;
    private String shownState = "", shownWolf = "";

    private CrosshairLine crosshair;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        mobs = context.service(Mobs.class);
        crosshair = new CrosshairLine(context);
        fight = new PackFight(crosshair::inSight);
        sounds = context.service(Sounds.class);
        particles = context.service(Particles.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        var values = context.service(Values.class);
        phase = context.own(values.publish(PHASE));
        state = context.own(values.publish(STATE));
        wolf = context.own(values.publish(WOLF));
        seconds = context.own(values.publish(SECONDS));
        shield = context.own(values.publish(SHIELD));
        frenzy = context.own(values.publish(FRENZY));
        context.own(() -> {
            listen(false);
            if (demand != null) demand.close();
            demand = null;
            mute();
        });
        context.own(settings.onChange(MUTE_REPELLENT, ignored -> mute()));
        quest(values.get(SlayerTracker.BOSS));
        context.own(values.observe(SlayerTracker.BOSS, this::quest));
        for (var key : List.of(SkyblockValues.PROFILE_ID, SkyblockValues.SERVER, SkyblockValues.ISLAND)) {
            context.own(values.observe(key, ignored -> reset()));
        }
        context.on(MobsUpdated.class, e -> {
            if (demand != null) read(e.mobs());
        });
        context.on(ParticleSent.class, sent -> {
            if (seen != null && sent.type().equals("minecraft:soul")) fight.souls(sent.position(), sent.count());
        });
        context.on(SoundHeard.class, sound -> {
            if (heard != null && !sound.relative()) fight.sound(sound.id(), sound.position(), clock.millis());
        });
    }

    private void quest(Optional<String> boss) {
        if (boss.orElse("").startsWith(SlayerLevels.WOLF.boss)) {
            if (demand == null) demand = mobs.need();
        } else if (demand != null) {
            demand.close();
            demand = null;
            reset();
        }
        mute();
    }

    private static Sounds.Exact pitched(String id, int step) {
        float pitch = step / 63f, half = (float) Sounds.Level.SAME_PITCH;
        return new Sounds.Exact(Set.of(id), 0, Float.MAX_VALUE, pitch - half, pitch + half, 0);
    }

    /** Only during your own wolf quest: elsewhere these sounds may belong to something else. */
    private void mute() {
        boolean on = demand != null && settings.get(MUTE_REPELLENT);
        if (on == !muted.isEmpty()) return;
        if (on) REPELLENT.forEach(rule -> muted.add(sounds.quiet(rule)));
        else {
            muted.forEach(Subscription::close);
            muted.clear();
        }
    }

    private void reset() {
        fight.reset();
        listen(false);
        if (!active) return;
        active = enraged = false;
        shownState = shownWolf = "";
        shapes.set(List.of());
        phase.clear();
        state.clear();
        wolf.clear();
        seconds.clear();
        shield.clear();
        frenzy.clear();
    }

    /** The two watches run only while a soul is out of its body. */
    private void listen(boolean on) {
        if (on && heard == null) {
            heard = sounds.watch(SOUNDS);
            seen = particles.watchSent(Set.of("minecraft:soul"));
        } else if (!on && heard != null) {
            heard.close();
            seen.close();
            heard = seen = null;
        }
    }

    private void read(List<Mob> near) {
        var view = fight.read(near, clock.millis());
        if (view.isEmpty()) {
            // Tiers I to IV: one body, and only the Bloodfrenzy to read.
            var boss = near.stream().filter(m -> m.boss() && m.ownedByPlayer()
                    && m.name().equalsIgnoreCase(SlayerLevels.WOLF.boss)).findFirst();
            if (boss.isEmpty()) {
                reset();
                return;
            }
            active = true;
            frenzy(PackmasterPatterns.state(boss.get().lines()).frenzy());
            return;
        }
        active = true;
        var now = view.get();
        listen(fight.hidden());
        phase.set((long) now.phase());
        frenzy(now.tag().frenzy());
        now.tag().vulnerable().ifPresentOrElse(seconds::set, seconds::clear);
        if (now.tag().shield() > 0) shield.set(now.tag().shield());
        else shield.clear();
        String name = now.state().name().toLowerCase(java.util.Locale.ROOT);
        state.set(name);
        if (now.state() == PackFight.State.VULNERABLE && !shownState.equals(name)) opened(now.tag());
        shownState = name;
        String target = now.target().map(PackFight.Chief::type).orElse("");
        if (target.isEmpty()) wolf.clear();
        else wolf.set(target + " Wolf");
        if (!target.isEmpty() && !target.equals(shownWolf)) {
            triggers.fire(Id.of("slayer.packmaster_possessed"), Map.of("wolf", target + " Wolf"));
        }
        if (now.state() != PackFight.State.POSSESSING || !target.isEmpty()) shownWolf = target;
        draw(now.target());
    }

    private void opened(PackmasterPatterns.State tag) {
        OptionalLong left = tag.vulnerable();
        triggers.fire(Id.of("slayer.packmaster_vulnerable"), Map.of("seconds", left.orElse(0), "protected", tag.shield()));
        if (settings.get(VULNERABLE_ALERT)) {
            alerts.title("Hit the boss!", 1.5);
            alerts.sound(Alerts.Sound.PING);
        }
    }

    private void frenzy(long stacks) {
        frenzy.set(stacks);
        long limit = settings.get(FRENZY_ALERT);
        boolean over = limit > 0 && stacks >= limit;
        if (over && !enraged) {
            alerts.asked("Bloodfrenzy " + stacks, 2);
            alerts.sound(Alerts.Sound.PING);
        }
        if (over && !enraged || stacks == 0 && enraged) {
            triggers.fire(Id.of("slayer.packmaster_bloodfrenzy"), Map.of("stacks", stacks));
        }
        enraged = over;
    }

    private void draw(Optional<PackFight.Chief> target) {
        boolean mark = settings.get(MARK);
        boolean line = settings.get(BossHighlight.LINE);
        if (target.isEmpty() || !mark && !line) {
            shapes.set(List.of());
            return;
        }
        int color = ColorCode.of(settings.get(COLOR), COLOR);
        var box = target.get().box().grow(.2);
        // Only where the wolf itself can be seen.
        var marks = new ArrayList<Shape>(3);
        if (mark) {
            if (settings.get(BossHighlight.BOX)) marks.add(new Shape.Outline(box, color, false, false));
            marks.add(new Shape.Label(target.get().position().add(0, box.max().y() - box.min().y() + .4, 0),
                    "Possessed", color, false, false));
        }
        if (line) crosshair.add(marks, box, color);
        shapes.set(marks);
    }

    static void rows(List<Element> rows, ValueReader values) {
        switch (values.get(STATE).orElse("")) {
            case "vulnerable" -> {
                long cut = values.get(SHIELD).orElse(0L);
                rows.add(Ui.row("Hit the boss", values.get(SECONDS).orElse(0L) + "s"
                        + (cut > 0 ? " · " + cut + "% protected" : ""), cut > 0 ? Tone.WARNING : Tone.SUCCESS));
            }
            case "possessing" -> rows.add(Ui.row("Kill", values.get(WOLF).orElse("Possessed wolf"), Tone.DANGER));
            default -> { }
        }
        values.get(PHASE).ifPresent(n -> rows.add(Ui.row("Phase", n + "/3 · "
                + (n == 1 ? "possesses wolves" : n == 2 ? "turns invisible" : "attacks itself"))));
        values.get(FRENZY).filter(n -> n > 0).ifPresent(n -> {
            boolean smash = values.get(SkyblockValues.HELD_ITEM).filter(item -> SMASHERS.contains(item.id())).isPresent();
            rows.add(Ui.row("Bloodfrenzy", n + (smash ? " · right-click" : ""), n >= 5 ? Tone.WARNING : Tone.NEUTRAL));
        });
    }
}
