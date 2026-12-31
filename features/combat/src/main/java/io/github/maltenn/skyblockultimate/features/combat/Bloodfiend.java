package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.InventoryQuery;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

/**
 * Display only, using visible tags, heads and blocks around your own Bloodfiend.
 * No automatic actions. Outlines and labels never draw through walls.
 */
@RegisterFeature(id = "combat.vampire", islands = {"rift"})
public final class Bloodfiend implements Feature {
    private static final String PREFIX = "combat.vampire.";
    public static final Setting<Boolean> TWINCLAWS_TITLE = Setting.toggle(PREFIX + "twinclaws_title", true);
    public static final Setting<Double> TWINCLAWS_CUE = Setting.number(PREFIX + "twinclaws_cue_seconds", 0.0, 0, 3).more();
    public static final Setting<Boolean> MANIA_TITLE = Setting.toggle(PREFIX + "mania_title", true);
    public static final Setting<Boolean> RING_CHECK = Setting.toggle(PREFIX + "ring_check", true);
    public static final Setting<Boolean> RING_ALERT = Setting.toggle(PREFIX + "ring_alert", true).onlyIf(RING_CHECK);
    public static final Setting<Boolean> STEAK_TITLE = Setting.toggle(PREFIX + "steak_title", true);
    public static final Setting<Long> STEAK_SOON_HP = Setting.wholeNumber(PREFIX + "steak_soon_hp", 300, 0, 3000);
    public static final Setting<Long> MANIA_RIDE_SECONDS = Setting.wholeNumber(PREFIX + "mania_ride_seconds", 26, 10, 40);
    public static final Setting<Boolean> EFFECT_ALERT = Setting.toggle(PREFIX + "effect_alert", true);
    public static final Setting<Boolean> EFFECT_GUESS = Setting.toggle(PREFIX + "effect_guess", true).more();
    /** Further Blood Ichor skins, bare hashes with commas. The known one is in HeadSkins. */
    public static final Setting<String> ICHOR_TEXTURES = Setting.text(PREFIX + "ichor_textures", "");
    /** Further Killer Spring skins, the same way. */
    public static final Setting<String> SPRING_TEXTURES = Setting.text(PREFIX + "spring_textures", "");
    public static final Setting<Boolean> OUTLINE = Setting.toggle(PREFIX + "outline", false);
    public static final Setting<String> OUTLINE_COLOR = Setting.color(PREFIX + "outline_color", "FFFF5555").onlyIf(OUTLINE);
    public static final Setting<String> STEAK_COLOR = Setting.color(PREFIX + "steak_color", "FF55FF55").onlyIf(OUTLINE);
    public static final Setting<String> EFFECT_COLOR = Setting.color(PREFIX + "effect_color", "FFFFAA00");

    public static final ValueKey<String> PHASE = ValueKey.of("slayer.vampire_phase", String.class);
    public static final ValueKey<String> LAST_HEAD_TEXTURE = ValueKey.of("slayer.vampire_last_head_texture", String.class);
    public static final ValueKey<Long> TIER = ValueKey.of("slayer.vampire_tier", Long.class);
    public static final ValueKey<Long> HEALTH = ValueKey.of("slayer.vampire_health", Long.class);
    public static final ValueKey<Long> MAX_HEALTH = ValueKey.of("slayer.vampire_max_health", Long.class);
    public static final ValueKey<Long> STEAK_HP = ValueKey.of("slayer.vampire_steak_hp", Long.class);
    public static final ValueKey<Long> SPRINGS = ValueKey.of("slayer.vampire_springs", Long.class);
    public static final ValueKey<Long> ICHORS = ValueKey.of("slayer.vampire_ichors", Long.class);
    public static final ValueKey<Long> EFFECTS_GUESSED = ValueKey.of("slayer.vampire_effects_guessed", Long.class);
    public static final ValueKey<Double> TWINCLAWS_SECONDS = ValueKey.of("slayer.vampire_twinclaws_seconds", Double.class);
    public static final ValueKey<Double> MANIA_SECONDS = ValueKey.of("slayer.vampire_mania_seconds", Double.class);
    public static final ValueKey<Double> EFFECT_DISTANCE = ValueKey.of("slayer.vampire_effect_distance", Double.class);
    private static final ValueKey<Double> MANIA_LENGTH = ValueKey.of("slayer.vampire_mania_length", Double.class);
    public static final ValueKey<Boolean> STEAK = ValueKey.of("slayer.vampire_steak", Boolean.class);
    public static final ValueKey<Boolean> MANIA_SAFE = ValueKey.of("slayer.vampire_mania_safe", Boolean.class);
    private static final ValueKey<Boolean> SPRING_GUESSED = ValueKey.of("slayer.vampire_spring_guessed", Boolean.class);

    private ValuePublisher<String> phase;
    private ValuePublisher<String> lastHeadTexture;
    private ValuePublisher<Long> tier;
    private ValuePublisher<Long> health;
    private ValuePublisher<Long> maxHealth;
    private ValuePublisher<Long> steakHp;
    private ValuePublisher<Long> springs;
    private ValuePublisher<Long> ichors;
    private ValuePublisher<Long> effectsGuessed;
    private ValuePublisher<Double> twinclawsSeconds;
    /** Whether this Twinclaws had its second message, or started too late for one. */
    private boolean cued = true;
    private ValuePublisher<Double> maniaSeconds;
    private ValuePublisher<Double> effectDistance;
    private ValuePublisher<Double> maniaLength;
    private ValuePublisher<Boolean> steak;
    private ValuePublisher<Boolean> maniaSafe;
    private ValuePublisher<Boolean> springGuessed;
    private final BloodfiendFight fight = new BloodfiendFight();
    private SkullWatch skulls = new SkullWatch();
    private Values values;
    private Settings settings;
    private Mobs mobs;
    private Triggers triggers;
    private Alerts alerts;
    private InventoryQuery inventory;
    private InstantSource clock;
    private Scheduler scheduler;
    private WorldShapes.Handle shapes;
    private Subscription watch, ticker;
    private Integer bossId;
    private long missingSince = -1;
    private long nextTwin, nextRing, nextSound;
    private Set<Integer> previousHeads = Set.of();

    @Override
    public void activate(FeatureContext context) {
        SlayerSidebar.READING.join(context);
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        mobs = context.service(Mobs.class);
        context.own(mobs.need());
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        inventory = context.service(InventoryQuery.class);
        clock = context.service(InstantSource.class);
        scheduler = context.scheduler();
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.meaning(0xFF5555, Tone.DANGER);
        shapes.meaning(0x55FF55, Tone.SUCCESS);
        shapes.meaning(0xFFAA00, Tone.WARNING);
        phase = context.own(values.publish(PHASE));
        lastHeadTexture = context.own(values.publish(LAST_HEAD_TEXTURE));
        tier = context.own(values.publish(TIER));
        health = context.own(values.publish(HEALTH));
        maxHealth = context.own(values.publish(MAX_HEALTH));
        steakHp = context.own(values.publish(STEAK_HP));
        springs = context.own(values.publish(SPRINGS));
        ichors = context.own(values.publish(ICHORS));
        effectsGuessed = context.own(values.publish(EFFECTS_GUESSED));
        twinclawsSeconds = context.own(values.publish(TWINCLAWS_SECONDS));
        maniaSeconds = context.own(values.publish(MANIA_SECONDS));
        effectDistance = context.own(values.publish(EFFECT_DISTANCE));
        maniaLength = context.own(values.publish(MANIA_LENGTH));
        steak = context.own(values.publish(STEAK));
        maniaSafe = context.own(values.publish(MANIA_SAFE));
        springGuessed = context.own(values.publish(SPRING_GUESSED));
        context.own(() -> {
            watchRing(false);
            ticking(false);
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> {
            reset();
            lastHeadTexture.clear();
        }));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> reset()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> reset()));
        context.own(values.observe(SlayerTracker.BOSS, quest -> {
            if (!quest.orElse("").startsWith("Riftstalker Bloodfiend")) reset();
        }));
        context.own(settings.onChange(RING_CHECK, enabled -> {
            watchRing(enabled && values.get(PHASE).orElse("").equals("mania"));
            if (!enabled) maniaSafe.clear();
        }));
        context.on(MobDied.class, death -> {
            if (bossId != null && bossId == death.id()) reset();
        });
        context.on(MobsUpdated.class, ignored -> read());
    }

    private void reset() {
        if (bossId == null) return;
        fight.gone();
        bossId = null;
        missingSince = -1;
        nextTwin = nextRing = nextSound = 0;
        skulls = new SkullWatch();
        previousHeads = Set.of();
        shapes.set(List.of());
        watchRing(false);
        ticking(false);
        phase.clear();
        tier.clear();
        health.clear();
        maxHealth.clear();
        steakHp.clear();
        springs.clear();
        ichors.clear();
        effectsGuessed.clear();
        twinclawsSeconds.clear();
        maniaSeconds.clear();
        effectDistance.clear();
        maniaLength.clear();
        steak.clear();
        maniaSafe.clear();
        springGuessed.clear();
    }

    private void read() {
        String quest = values.get(SlayerTracker.BOSS).orElse("");
        if (!quest.startsWith("Riftstalker Bloodfiend") || mobs.player().isEmpty()) {
            reset();
            return;
        }
        long now = clock.millis();
        if (missingSince >= 0 && now - missingSince >= 2000) reset();
        var own = BloodfiendRead.own(mobs.nearby());
        if (own.isEmpty()) {
            if (bossId != null && missingSince < 0) {
                missingSince = now;
                shapes.set(List.of());
            }
            return;
        }
        Mob boss = own.get();
        if (bossId != null && bossId != boss.id()) reset();
        bossId = boss.id();
        missingSince = -1;
        int level = BloodfiendRead.tier(quest);
        var tags = BloodfiendRead.tags(boss, mobs.nameTags());
        var twin = BloodfiendRead.twinclaws(tags);
        long duration = settings.get(MANIA_RIDE_SECONDS);
        var remaining = mobs.ridingAvailable() ? BloodfiendRead.maniaLeft(mobs.riding(boss.id()), duration)
                : OptionalDouble.empty();
        var floor = watch != null && mobs.blocksAvailable()
                ? mobs.player().map(p -> BloodfiendRead.onGreen(mobs.blocks(), p)) : Optional.<Boolean>empty();
        var sample = new BloodfiendFight.Sample(now, boss.id(), boss.health(), boss.maxHealth(), level,
                twin.shown(), twin.seconds(), BloodfiendRead.mania(tags), remaining, floor,
                BloodfiendRead.steak(tags));
        var state = fight.update(sample);
        phase.set(state.phase().name().toLowerCase(Locale.ROOT));
        tier.set((long) level);
        boss.health().ifPresentOrElse(health::set, health::clear);
        sample.maximum().ifPresentOrElse(maxHealth::set, maxHealth::clear);
        steak.set(state.steak());
        long window = settings.get(STEAK_SOON_HP);
        if (state.steakHp().isPresent() && (window == 0 || state.steakHp().getAsLong() <= window)) {
            steakHp.set(state.steakHp().getAsLong());
        } else steakHp.clear();
        boolean mania = state.phase() == BloodfiendFight.Phase.MANIA;
        watchRing(mania && settings.get(RING_CHECK));
        if (mania && floor.isPresent()) maniaSafe.set(state.safe());
        else maniaSafe.clear();
        if (mania) maniaLength.set(duration - 2.0);
        else maniaLength.clear();
        countdown(state);
        for (var event : state.events()) handle(event, now);
        effects(boss, level, state.steak());
    }

    private void watchRing(boolean enabled) {
        if (enabled && watch == null) watch = mobs.watchBlocks(Set.of(BloodfiendRead.GREEN));
        if (!enabled && watch != null) {
            watch.close();
            watch = null;
        }
    }

    private void ticking(boolean enabled) {
        if (enabled && ticker == null) ticker = scheduler.every(2, this::refresh);
        if (!enabled && ticker != null) {
            ticker.close();
            ticker = null;
        }
    }

    private void refresh() {
        long now = clock.millis();
        if (missingSince >= 0 && now - missingSince >= 2000) reset();
        else countdown(fight.at(now));
    }

    /** A second message for the moment to act. The first one comes with the tag, which can be too early for Holy Ice. */
    private void cue(OptionalDouble left) {
        double at = settings.get(TWINCLAWS_CUE);
        if (left.isEmpty() || left.getAsDouble() > at) {
            cued = left.isEmpty();
            return;
        }
        if (cued || at <= 0 || left.getAsDouble() <= 0) return;
        cued = true;
        alerts.title(BloodfiendRead.holdsIce(inventory) ? "Holy Ice now" : "Twinclaws now", 1);
        sound(Alerts.Sound.PING);
    }

    private void countdown(BloodfiendFight.Snapshot state) {
        cue(state.twinSeconds());
        state.twinSeconds().ifPresentOrElse(twinclawsSeconds::set, twinclawsSeconds::clear);
        state.maniaSeconds().ifPresentOrElse(maniaSeconds::set, maniaSeconds::clear);
        ticking(state.twinSeconds().orElse(0) > 0 || state.maniaSeconds().orElse(0) > 0);
    }

    private void sound(Alerts.Sound sound) {
        long now = clock.millis();
        if (now < nextSound) return;
        alerts.sound(sound);
        nextSound = now + 500;
    }

    private void handle(BloodfiendFight.Event event, long now) {
        switch (event) {
            case BloodfiendFight.TwinclawsStarted e -> {
                boolean ice = BloodfiendRead.holdsIce(inventory);
                triggers.fire(Id.of("slayer.vampire_twinclaws"), Map.of("seconds", e.seconds().orElse(-1), "ice", ice));
                if (settings.get(TWINCLAWS_TITLE) && now >= nextTwin) {
                    alerts.title(ice ? "Twinclaws · use Holy Ice" : "Twinclaws", 1.5);
                    sound(Alerts.Sound.WARNING);
                    nextTwin = now + 3000;
                }
            }
            case BloodfiendFight.ManiaStarted e -> {
                triggers.fire(Id.of("slayer.vampire_mania"), Map.of("seconds", e.seconds().orElse(-1)));
                if (settings.get(MANIA_TITLE)) {
                    alerts.title("Mania", 1.5);
                    sound(Alerts.Sound.WARNING);
                }
            }
            case BloodfiendFight.ManiaEnded e ->
                    triggers.fire(Id.of("slayer.vampire_mania_end"), Map.of("lasted", e.lasted()));
            case BloodfiendFight.LeftRing ignored -> {
                triggers.fire(Id.of("slayer.vampire_left_ring"), Map.of());
                if (settings.get(RING_ALERT) && now >= nextRing) {
                    alerts.urgent("Back on the green", 1.5);
                    sound(Alerts.Sound.PING);
                    nextRing = now + 1000;
                }
            }
            case BloodfiendFight.SteakReady e -> {
                triggers.fire(Id.of("slayer.vampire_steak"), Map.of("health", e.health(), "max", e.max()));
                if (settings.get(STEAK_TITLE)) {
                    alerts.title("Use the steak!", 1);
                    sound(Alerts.Sound.PING);
                }
            }
            case BloodfiendFight.Gone ignored -> {}
        }
    }

    private void effects(Mob boss, int level, boolean ready) {
        var draw = new ArrayList<Shape>();
        var words = new ArrayList<Shape.Label>();
        if (settings.get(OUTLINE)) {
            var key = ready ? STEAK_COLOR : OUTLINE_COLOR;
            int color = ColorCode.of(settings.get(key), key);
            boss.box().ifPresent(box -> {
                draw.add(new Shape.Outline(box.grow(.1), color, false, false));
                if (ready) words.add(Shape.Label.over(box, "Steak", color));
            });
        }
        var heads = mobs.heads();
        String ichor = settings.get(ICHOR_TEXTURES);
        String spring = settings.get(SPRING_TEXTURES);
        var live = skulls.update(heads, Optional.of(boss), mobs.player(), HeadSkins.VAMPIRE, ichor + "," + spring,
                level >= 3 && settings.get(EFFECT_GUESS));
        if (live.skulls().isEmpty()) {
            previousHeads = Set.of();
            springs.set(0L);
            ichors.set(0L);
            effectsGuessed.set(0L);
            springGuessed.clear();
            effectDistance.clear();
            shapes.set(draw, words);
            return;
        }
        var byId = new HashMap<Integer, HeadStand>();
        for (var head : heads) byId.put(head.id(), head);
        var current = new HashSet<Integer>();
        long blood = 0, water = 0, unknown = 0;
        int color = ColorCode.of(settings.get(EFFECT_COLOR), EFFECT_COLOR);
        boolean listed = !(ichor + spring).replace(",", "").isBlank();
        boolean guess = false;
        HeadStand newest = null;
        String nearest = null;
        for (var skull : live.skulls()) {
            var head = byId.get(skull.id());
            current.add(head.id());
            boolean unknownSkin = !listed && !HeadSkins.VAMPIRE.contains(head.texture());
            guess |= unknownSkin;
            if (unknownSkin && !previousHeads.contains(head.id())
                    && (newest == null || head.ageTicks().orElseThrow() < newest.ageTicks().orElseThrow())) {
                newest = head;
            }
            String label;
            String kind;
            if (head.texture().equals(HeadSkins.ICHOR) || Arrays.stream(ichor.split(",")).map(String::strip).anyMatch(head.texture()::equals)) {
                blood++;
                label = "Ichor";
                kind = "ichor";
            } else if (unknownSkin && level == 5) {
                unknown++;
                label = "Spring?";
                kind = "effect";
            } else {
                water++;
                label = unknownSkin ? "Spring?" : "Spring";
                kind = "spring";
            }
            if (nearest == null) nearest = kind;
            draw.add(new Shape.Outline(Box.around(skull.position(), .6, .6), color, false, false));
            draw.add(new Shape.Label(skull.position().add(0, .8, 0), label, color, false, false));
        }
        previousHeads = current;
        if (newest != null) lastHeadTexture.set(newest.texture());
        springs.set(water);
        ichors.set(blood);
        effectsGuessed.set(unknown);
        springGuessed.set(guess);
        effectDistance.set(Math.round(live.skulls().getFirst().distance() * 10) / 10.0);
        shapes.set(draw, words);
        if (live.spawned()) {
            triggers.fire(Id.of("slayer.vampire_effect"), Map.of("kind", nearest, "count", blood + water + unknown,
                    "guessed", guess));
            if (settings.get(EFFECT_ALERT)) sound(Alerts.Sound.PING);
        }
    }

    static void rows(List<Element> rows, ValueReader values) {
        var current = values.get(PHASE);
        if (current.isEmpty()) return;
        if (current.get().equals("mania")) {
            var seconds = values.get(MANIA_SECONDS);
            var safe = values.get(MANIA_SAFE);
            Tone tone = safe.map(on -> on ? Tone.SUCCESS : Tone.DANGER).orElse(Tone.WARNING);
            String time = seconds.map(s -> s + "s left").orElse("");
            String ring = safe.map(on -> on ? "on green" : "off green").orElse("");
            String text = time + (seconds.isPresent() && safe.isPresent() ? " · " : "") + ring;
            rows.add(Ui.row("Mania", text.isEmpty() ? "Active" : text, tone));
            seconds.ifPresent(left -> rows.add(Ui.meter((float) (left / values.get(MANIA_LENGTH).orElse(24.0)), tone)));
        }
        if (current.get().equals("twinclaws")) {
            rows.add(Ui.row("Twinclaws", values.get(TWINCLAWS_SECONDS).map(n -> "in " + n + "s").orElse("Now"), Tone.DANGER));
        }
        if (values.get(STEAK).orElse(false)) rows.add(Ui.row("Steak", "Ready", Tone.SUCCESS));
        else values.get(STEAK_HP).ifPresent(hp -> rows.add(Ui.row("Steak", "Ready in " + hp + " HP")));
        String distance = values.get(EFFECT_DISTANCE).map(d -> " · " + d + " m").orElse("");
        long water = values.get(SPRINGS).orElse(0L) + values.get(EFFECTS_GUESSED).orElse(0L);
        long blood = values.get(ICHORS).orElse(0L);
        if (water > 0) rows.add(Ui.row(values.get(SPRING_GUESSED).orElse(false) ? "Healing Spring?" : "Healing Spring",
                "×" + water + distance, Tone.WARNING));
        if (blood > 0) rows.add(Ui.row("Ichor", "×" + blood + distance, Tone.WARNING));
        if (values.get(BossHighlight.HEALTH).isEmpty()) {
            values.get(HEALTH).ifPresent(hp -> rows.add(Ui.row("Health", String.format(Locale.US, "%,d", hp)
                    + values.get(MAX_HEALTH).map(max -> String.format(Locale.US, "/%,d", max)).orElse(""), Tone.DANGER)));
        }
    }
}
