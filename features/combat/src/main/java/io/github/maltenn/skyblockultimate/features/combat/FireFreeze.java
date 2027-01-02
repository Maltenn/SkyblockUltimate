package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.AbilityCooldowns;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.AbilityUsed;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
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
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.SoundHeard;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@RegisterFeature(id = "combat.fire_freeze")
public final class FireFreeze implements Feature {
    private static final String STAFF = "FIRE_FREEZE_STAFF";
    private static final String PREFIX = "combat.fire_freeze.";
    private static final int CHARGE_COLOR = 0xFF64B9FF;
    private static final int FROZEN_COLOR = 0xFF83F5EF;
    private static final int OTHER_COLOR = 0xB37FB2D9;
    public static final Setting<String> SHOW = Setting.choice(PREFIX + "show", "auto", "auto", "always", "off");
    public static final Setting<Boolean> RING = Setting.toggle(PREFIX + "ring", true);
    public static final Setting<Boolean> OTHERS = Setting.toggle(PREFIX + "others", true);
    public static final Setting<Boolean> LABELS = Setting.toggle(PREFIX + "labels", true);
    public static final Setting<Boolean> HUB_LABELS = Setting.toggle(PREFIX + "hub_labels", false).more().onlyIf(LABELS);
    public static final Setting<Double> DELAY_SECONDS = Setting.number(PREFIX + "delay_seconds", 5, 1, 10);
    public static final Setting<Double> FREEZE_SECONDS = Setting.number(PREFIX + "freeze_seconds", 10, 1, 30);
    public static final Setting<Double> RADIUS = Setting.number(PREFIX + "radius", 5, 2, 10);
    public static final Setting<Double> HEIGHT = Setting.number(PREFIX + "height", 5, 1, 10);
    public static final Setting<Long> COOLDOWN_SECONDS = Setting.wholeNumber(PREFIX + "cooldown_seconds", 10, 1, 60);
    public static final Setting<Long> CONFIRM_MS = Setting.wholeNumber(PREFIX + "confirm_ms", 1500, 0, 5000);
    public static final Setting<Long> AGAIN_SECONDS = Setting.wholeNumber(PREFIX + "again_seconds", 5, 0, 15);
    public static final Setting<Boolean> AGAIN_ALERT = Setting.toggle(PREFIX + "again_alert", true).more();
    public static final Setting<String> IMMUNE = Setting.text(PREFIX + "immune", "Manticore");
    public static final Setting<Boolean> PROFESSOR = Setting.toggle(PREFIX + "professor", true);
    public static final Setting<Double> PROFESSOR_SECONDS = Setting.number(PREFIX + "professor_seconds", 3, 0, 15).onlyIf(PROFESSOR);
    public static final Setting<Boolean> PROFESSOR_ALERT = Setting.toggle(PREFIX + "professor_alert", true).onlyIf(PROFESSOR);
    public static final Setting<Boolean> TITLE = Setting.toggle(PREFIX + "title", false);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", true);

    public static final ValueKey<String> PHASE = ValueKey.of("combat.fire_freeze_phase", String.class);
    public static final ValueKey<Long> LANDS_TENTHS = ValueKey.of("combat.fire_freeze_lands_tenths", Long.class);
    public static final ValueKey<Long> IN_CIRCLE = ValueKey.of("combat.fire_freeze_in_circle", Long.class);
    public static final ValueKey<Long> FROZEN = ValueKey.of("combat.fire_freeze_frozen", Long.class);
    public static final ValueKey<Long> FROZEN_TENTHS = ValueKey.of("combat.fire_freeze_frozen_tenths", Long.class);
    public static final ValueKey<Long> READY_SECONDS = ValueKey.of("combat.fire_freeze_ready_seconds", Long.class);
    public static final ValueKey<Boolean> CONFIRMED = ValueKey.of("combat.fire_freeze_confirmed", Boolean.class);
    public static final ValueKey<Long> CASTS = ValueKey.of("combat.fire_freeze_casts", Long.class);
    public static final ValueKey<Long> PROFESSOR_TENTHS = ValueKey.of("combat.fire_freeze_professor_tenths", Long.class);
    private static final ValueKey<Card> CARD = ValueKey.of("combat.fire_freeze_card", Card.class);

    private final FreezeCircle circle = new FreezeCircle();
    private final ProfessorCue cue = new ProfessorCue();
    private final FreezeSounds others = new FreezeSounds();
    private final Map<Vec3, List<Shape>> otherRings = new HashMap<>();
    private FeatureContext context;
    private Values values;
    private Settings settings;
    private InstantSource clock;
    private Triggers triggers;
    private Alerts alerts;
    private Mobs mobs;
    private Sounds sounds;
    private WorldShapes.Handle shapes;
    private List<Shape> drawn = List.of(), ring = List.of();
    private Subscription need, ticking, wake, listening;
    private ValuePublisher<Card> card;
    private ValuePublisher<String> phase;
    private ValuePublisher<Boolean> confirmed;
    private ValuePublisher<Long> lands, inside, frozen, shortest, ready, casts, professor;
    private Set<String> immune = Set.of();
    /** "This session" runs until the game closes, and every warp starts the feature again. */
    private static final AcrossWarps<long[]> COUNTS = new AcrossWarps<>(() -> new long[1]);
    private long[] castCount;
    private long castAt, trackedUntil, missedUntil;
    private boolean hasCast;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        mobs = context.service(Mobs.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        card = context.own(values.publish(CARD));
        phase = context.own(values.publish(PHASE));
        confirmed = context.own(values.publish(CONFIRMED));
        lands = context.own(values.publish(LANDS_TENTHS));
        inside = context.own(values.publish(IN_CIRCLE));
        frozen = context.own(values.publish(FROZEN));
        shortest = context.own(values.publish(FROZEN_TENTHS));
        ready = context.own(values.publish(READY_SECONDS));
        casts = context.own(values.publish(CASTS));
        castCount = COUNTS.of(values);
        if (castCount[0] > 0) casts.set(castCount[0]);
        professor = context.own(values.publish(PROFESSOR_TENTHS));

        // Check the previous cooldown before normal listeners record this cast.
        context.on(ItemUsed.class, EventPriority.EARLY, this::click);
        context.on(AbilityUsed.class, EventPriority.EARLY, this::spend);
        context.own(context.service(ChatPatterns.class).on(context.featureId(), FireFreezePatterns.PROFESSOR, match -> {
            if (settings.get(PROFESSOR) && island().equals("dungeon")) {
                cue.start(clock.millis(), professorDelay());
                tick();
            }
        }));
        sounds = context.service(Sounds.class);
        context.own((Subscription) () -> listen(false));
        context.on(SoundHeard.class, this::heard);
        context.own(values.observe(SkyblockValues.ISLAND, value -> reset()));
        context.own(values.observe(SkyblockValues.SERVER, value -> reset()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, value -> reset()));
        context.own(values.observe(SkyblockValues.HELD_ITEM, value -> {
            if (settings.get(SHOW).equals("always")) refresh();
        }));
        context.own(values.observe(AbilityCooldowns.COOLDOWNS, value -> readCooldown()));
        for (var setting : List.of(SHOW, RING, OTHERS, LABELS, HUB_LABELS, DELAY_SECONDS, FREEZE_SECONDS, RADIUS,
                HEIGHT, COOLDOWN_SECONDS, AGAIN_SECONDS, IMMUNE, PROFESSOR, PROFESSOR_SECONDS)) {
            context.own(settings.onChange(setting, value -> configure()));
        }
        context.own(context.service(Hud.class).add(HudWidget.builder("combat.fire_freeze").hiddenByDefault()
                .name("hud.combat.fire_freeze").placement(Placement.below(Id.of("combat.ragnarock"), 4))
                .show(Show.WHEN_ACTIVE).activity(CARD).happening(v -> v.get(CARD).isPresent())
                .content(FireFreeze::content)
                .preview(CARD, new Card("7.4s left", Tone.NEUTRAL, .74f, 0, 0, 3, 74, "2s", -1)).build()));
        readCooldown();
        configure();
    }

    private void reset() {
        circle.clear();
        others.clear();
        otherRings.clear();
        cue.clear();
        hasCast = false;
        castAt = trackedUntil = missedUntil = 0;
        stopTasks();
        ring = List.of();
        draw(List.of());
        for (var p : List.of(card, phase, confirmed, lands, inside, frozen, shortest, ready, professor)) p.clear();
    }

    private long professorDelay() { return Math.round(settings.get(PROFESSOR_SECONDS) * 10) * 100; }
    private long delay() { return Math.round(settings.get(DELAY_SECONDS) * 1000); }
    private long duration() { return Math.round(settings.get(FREEZE_SECONDS) * 1000); }

    private void setup(FreezeCircle each) {
        each.configure(delay(), duration(), settings.get(RADIUS), settings.get(HEIGHT), settings.get(AGAIN_SECONDS) * 1000);
        each.immune(immune);
    }

    private void listen(boolean on) {
        if (on == (listening != null)) return;
        if (on) listening = sounds.watch(FreezeSounds.IDS);
        else {
            listening.close();
            listening = null;
        }
    }

    private void heard(SoundHeard sound) {
        boolean charge = FreezeSounds.charge(sound);
        if (sound.relative() || !charge && !FreezeSounds.landing(sound)) return;
        if (circle.pending() && CrateSpot.distance(circle.centre(), sound.position()) <= FreezeSounds.OWN) {
            // The first sound right after the click, then the falling ones, then the anvil.
            if (circle.heard()) {
                castCount[0]++;
                triggers.fire(Id.of("combat.fire_freeze_cast"), Map.of("confirmed", true, "island", island()));
            }
            circle.impactAt(sound.atMillis() + (charge ? FreezeSounds.left(sound.pitch()) : 0));
            tick();
            return;
        }
        if (!settings.get(OTHERS)) return;
        if (charge) others.charge(sound, delay(), this::setup);
        else if (!others.land(sound)) return;
        if (need == null) need = context.own(mobs.need());
        tick();
    }

    private boolean busy() { return circle.busy() || others.busy(); }

    private void configure() {
        immune = Arrays.stream(settings.get(IMMUNE).toLowerCase(Locale.ROOT).split(","))
                .map(String::strip).filter(s -> !s.isEmpty()).collect(Collectors.toSet());
        setup(circle);
        others.setup(this::setup);
        otherRings.clear();
        if (!settings.get(OTHERS)) others.clear();
        // Our own circle also takes its impact from the sounds, so they are wanted for either reason.
        listen(true);
        if (!settings.get(PROFESSOR)) cue.clear();
        else cue.adjust(clock.millis(), professorDelay());
        ring = List.of();
        tick();
    }

    private String island() { return values.get(SkyblockValues.ISLAND).orElse(""); }
    private boolean holding() { return values.get(SkyblockValues.HELD_ITEM).filter(i -> STAFF.equals(i.id())).isPresent(); }

    private void readCooldown() {
        var entry = values.get(AbilityCooldowns.COOLDOWNS).flatMap(state -> state.forItem(STAFF));
        // Keep an expired deadline until the next cast so the fallback cannot restart.
        long deadline = entry.map(AbilityCooldowns.Entry::readyMillis)
                .orElse(trackedUntil <= clock.millis() ? trackedUntil : 0);
        if (trackedUntil == deadline) return;
        trackedUntil = deadline;
        refresh();
    }

    private long readyAt() {
        if (trackedUntil != 0) return trackedUntil;
        return hasCast ? castAt + settings.get(COOLDOWN_SECONDS) * 1000 : 0;
    }

    private boolean start(Vec3 feet, long now) {
        if (!circle.click(feet, now, readyAt())) return false;
        hasCast = true;
        castAt = now;
        trackedUntil = missedUntil = 0;
        if (need == null) need = context.own(mobs.need());
        return true;
    }

    private void click(ItemUsed use) {
        if (!STAFF.equals(use.item().id())) return;
        var feet = context.service(PlayerPosition.class).feet().orElseGet(() -> use.eye().add(0, -1.62, 0));
        if (start(feet, use.atMillis())) tick();
    }

    private void spend(AbilityUsed use) {
        if (!FireFreezePatterns.FREEZE.compiled().matcher(use.ability()).find()) return;
        long now = clock.millis();
        boolean pending = circle.pending();
        if (!pending) {
            if (!holding()) return;
            var feet = context.service(PlayerPosition.class).feet();
            if (feet.isEmpty() || !start(feet.get(), now)) return;
        }
        if (!circle.confirm(now, settings.get(CONFIRM_MS))) return;
        castCount[0]++;
        if (pending) refresh();
        else tick();
        triggers.fire(Id.of("combat.fire_freeze_cast"), Map.of("confirmed", true, "island", island()));
    }

    private void stopTasks() {
        if (need != null) need.close();
        if (ticking != null) ticking.close();
        if (wake != null) wake.close();
        need = ticking = wake = null;
    }

    private void tick() {
        long now = clock.millis();
        List<Mob> nearby = List.of();
        if (busy()) {
            nearby = mobs.nearby();
            var candidates = nearby.stream().map(m -> new FreezeCircle.Candidate(m.id(), m.name(), m.position())).toList();
            if (circle.busy()) circle.observe(candidates, now);
            others.observe(candidates, now);
        }
        var landing = circle.landed();
        landing.ifPresent(hit -> missedUntil = hit.caught() == 0 ? hit.atMillis() + 2000 : 0);
        var ending = circle.ending(now);
        boolean due = cue.due(now);
        redraw(nearby, now);
        publish(now);

        landing.ifPresent(hit -> triggers.fire(Id.of("combat.fire_freeze_landed"),
                Map.of("caught", (long) hit.caught(), "island", island())));
        if (!ending.isEmpty()) {
            long left = ending.stream().mapToLong(id -> circle.frozenLeft(id, now)).min().orElseThrow();
            triggers.fire(Id.of("combat.fire_freeze_ending"),
                    Map.of("count", (long) ending.size(), "seconds_left", (left + 999) / 1000));
            if (settings.get(AGAIN_ALERT)) alert("Freeze again");
        }
        if (due) {
            triggers.fire(Id.of("combat.fire_freeze_professor_now"), Map.of("seconds", professorDelay() / 1000.0));
            if (settings.get(PROFESSOR_ALERT)) alert("Cast Fire Freeze");
        }
    }

    private void alert(String message) {
        if (settings.get(TITLE)) alerts.title(message, 1.5);
        else alerts.urgent(message, 2);
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
    }

    private void schedule(long now, long remaining) {
        if (!busy() && need != null) {
            need.close();
            need = null;
        }
        if (busy() || cue.active(now)) {
            if (wake != null) wake.close();
            wake = null;
            if (ticking == null) ticking = context.scheduler().every(2, this::tick);
            return;
        }
        stopTasks();
        // A miss can outlast a short cooldown. Wake at the next visible change only.
        long wait = remaining > 0 ? (remaining - 1) % 1000 + 1 : Long.MAX_VALUE;
        if (missedUntil > now) wait = Math.min(wait, missedUntil - now);
        if (wait != Long.MAX_VALUE) wake = context.scheduler().after((int) ((wait + 49) / 50), this::refresh);
    }

    private void refresh() { publish(clock.millis()); }

    private void publish(long now) {
        long remaining = Math.max(0, readyAt() - now);
        long seconds = (remaining + 999) / 1000;
        long impact = circle.impactIn(now);
        long left = circle.soonest(now);
        int count = circle.frozenCount();
        int targets = circle.insideCount();
        long cueTime = cue.active(now) ? cue.secondsLeft(now) : -1;
        schedule(now, remaining);
        if (hasCast || seconds > 0) {
            phase.set(circle.pending() ? "charging" : count > 0 ? "frozen" : seconds > 0 ? "cooldown" : "ready");
        } else phase.clear();
        if (hasCast) {
            confirmed.set(circle.confirmed());
            casts.set(castCount[0]);
        }
        if (circle.pending()) {
            lands.set(tenths(impact));
            inside.set((long) targets);
        } else {
            lands.clear();
            inside.clear();
        }
        if (circle.busy()) frozen.set((long) count);
        else frozen.clear();
        if (left > 0) shortest.set(tenths(left));
        else shortest.clear();
        if (seconds > 0) ready.set(seconds);
        else ready.clear();
        if (cueTime >= 0) professor.set(cueTime);
        else professor.clear();

        String show = settings.get(SHOW);
        boolean missed = now < missedUntil;
        boolean idle = !circle.busy() && !missed && seconds == 0 && cueTime < 0;
        if (show.equals("off") || (idle && !(show.equals("always") && holding()))) {
            card.clear();
            return;
        }
        String cooldown = seconds == 0 ? "" : (trackedUntil == 0 ? "~" : "") + seconds + "s";
        String status;
        Tone tone;
        float meter = 0;
        if (circle.pending()) {
            status = circle.confirmed() ? "Charging" : "Maybe charging";
            tone = Tone.NEUTRAL;
            meter = 1 - (float) impact / delay();
        } else if (missed) {
            status = "Missed";
            tone = Tone.DANGER;
        } else if (count > 0) {
            status = time(tenths(left)) + " left";
            tone = left <= settings.get(AGAIN_SECONDS) * 1000 ? Tone.WARNING : Tone.NEUTRAL;
            meter = (float) left / duration();
        } else if (cueTime >= 0) {
            status = cueTime == 0 ? "Cast now" : "Cast in";
            tone = cueTime == 0 ? Tone.SUCCESS : Tone.NEUTRAL;
        } else {
            status = seconds > 0 ? "Cooldown" : "Ready";
            tone = Tone.NEUTRAL;
        }
        var next = new Card(status, tone, meter, tenths(impact), targets, count, tenths(left), cooldown, cueTime);
        if (!next.equals(values.get(CARD).orElse(null))) card.set(next);
    }

    private void redraw(List<Mob> nearby, long now) {
        if (!circle.pending()) ring = List.of();
        else if (settings.get(RING) && ring.isEmpty()) ring = makeRing(circle.centre(), settings.get(RADIUS), CHARGE_COLOR);
        var next = new ArrayList<>(ring);
        for (var other : others.charging()) {
            if (settings.get(RING)) next.addAll(otherRings.computeIfAbsent(other.centre,
                    at -> makeRing(at, settings.get(RADIUS), OTHER_COLOR)));
            next.add(new Shape.Label(other.centre.add(0, 1.2, 0), "Freeze " + time(tenths(other.circle.impactIn(now))),
                    OTHER_COLOR | 0xFF000000, false, false));
        }
        if (!others.busy()) otherRings.clear();
        if (!busy() || !settings.get(LABELS) || (island().equals("hub") && !settings.get(HUB_LABELS))) {
            draw(next);
            return;
        }
        var targets = circle.insideNow();
        for (var mob : nearby) {
            long left = Math.max(circle.frozenLeft(mob.id(), now), others.frozenLeft(mob.id(), now));
            long impact = targets.contains(mob.id()) ? circle.impactIn(now) : others.inside(mob.id(), now).orElse(-1);
            if (left == 0 && impact < 0) continue;
            Vec3 pos = mob.position();
            double y = mob.box().map(box -> box.max().y() + .5).orElse(pos.y() + 2.3);
            String text = left > 0 ? "Frozen " + time(tenths(left)) : "Freeze in " + time(tenths(impact));
            next.add(new Shape.Label(new Vec3(pos.x(), y, pos.z()), text,
                    left > 0 ? FROZEN_COLOR : CHARGE_COLOR, false, false));
        }
        draw(next);
    }

    private void draw(List<Shape> next) {
        if (drawn.equals(next)) return;
        drawn = List.copyOf(next);
        shapes.set(drawn);
    }

    private static List<Shape> makeRing(Vec3 centre, double radius, int color) {
        var lines = new ArrayList<Shape>(32);
        Vec3 previous = centre.add(radius, .1, 0);
        for (int i = 1; i <= 32; i++) {
            double angle = Math.TAU * (i % 32) / 32;
            Vec3 point = centre.add(radius * Math.cos(angle), .1, radius * Math.sin(angle));
            lines.add(new Shape.Line(previous, point, color, false));
            previous = point;
        }
        return List.copyOf(lines);
    }

    private static long tenths(long millis) { return (millis + 99) / 100; }
    private static String time(long tenths) { return tenths / 10 + "." + tenths % 10 + "s"; }

    static Element content(ValueReader values) {
        return values.get(CARD).map(Card::render).orElse(Element.EMPTY);
    }

    private record Card(String status, Tone tone, float meter, long impact, int inside,
                        int count, long left, String cooldown, long cue) {
        Element render() {
            var rows = new ArrayList<Element>();
            if (impact > 0) {
                rows.add(Ui.meter(meter));
                rows.add(Ui.row("Lands in", time(impact)));
                rows.add(Ui.row("In circle", inside + (inside == 1 ? " mob" : " mobs"), Tone.NEUTRAL));
            }
            if (count > 0) {
                if (impact == 0) rows.add(HealthLabel.meter(meter, tone));
                rows.add(Ui.row("Frozen", count + (count == 1 ? " mob" : " mobs")));
            }
            if (!cooldown.isEmpty()) rows.add(Ui.row("Ready in", cooldown, Tone.NEUTRAL));
            if (cue >= 0) rows.add(Ui.row("Professor", cue == 0 ? "Cast now" : "Cast in " + time(cue),
                    cue == 0 ? Tone.SUCCESS : Tone.NEUTRAL));
            return Ui.card(Ui.header("Fire Freeze", Ui.value(status, tone)), rows);
        }
    }
}
