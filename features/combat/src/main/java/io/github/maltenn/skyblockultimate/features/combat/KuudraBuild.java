package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "combat.kuudra_build", islands = {"kuudras_hollow", "kuudra"})
public final class KuudraBuild implements Feature {
    private static final String PREFIX = "combat.kuudra_build.";
    private static final Id EVENT = Id.of("combat.kuudra_build");
    public static final Setting<Boolean> MARKERS = Setting.toggle(PREFIX + "markers", true);
    public static final Setting<Long> MARKER_RANGE = Setting.wholeNumber(PREFIX + "marker_range", 32, 4, 48).onlyIf(MARKERS);
    public static final Setting<Boolean> BEAM = Setting.toggle(PREFIX + "beam", false).onlyIf(MARKERS);
    public static final Setting<String> TAGS = Setting.choice(PREFIX + "tags", "keep", "keep", "compact", "hide");
    public static final Setting<Long> STUN_PERCENT = Setting.wholeNumber(PREFIX + "stun_percent", 0, 0, 100);
    public static final Setting<Long> DROP_ALERT = Setting.wholeNumber(PREFIX + "drop_alert", 5, 0, 50);
    public static final Setting<Boolean> DONE_ALERT = Setting.toggle(PREFIX + "done_alert", false);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", true);
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<String> COLOR_LOW = Setting.color(PREFIX + "color_low", "FFFF8A65");
    public static final Setting<String> COLOR_HIGH = Setting.color(PREFIX + "color_high", "FF6EE7B7");

    public static final ValueKey<Long> PERCENT = ValueKey.of("combat.kuudra_build_percent", Long.class);
    public static final ValueKey<Boolean> ESTIMATE = ValueKey.of("combat.kuudra_build_estimate", Boolean.class);
    public static final ValueKey<Long> HELPERS = ValueKey.of("combat.kuudra_build_helpers", Long.class);
    public static final ValueKey<Long> PILES_LEFT = ValueKey.of("combat.kuudra_build_piles_left", Long.class);
    public static final ValueKey<Long> PILES_TOTAL = ValueKey.of("combat.kuudra_build_piles_total", Long.class);
    public static final ValueKey<Double> RATE = ValueKey.of("combat.kuudra_build_rate", Double.class);
    public static final ValueKey<Long> ETA = ValueKey.of("combat.kuudra_build_eta", Long.class);
    public static final ValueKey<Double> PILE_DISTANCE = ValueKey.of("combat.kuudra_build_pile_distance", Double.class);
    private static final ValueKey<Boolean> VISIBLE = ValueKey.of("combat.kuudra_build_visible", Boolean.class);
    public static final ValueKey<Long> STUN_TARGET = ValueKey.of("combat.kuudra_build_stun_target", Long.class);

    private final BuildMeter meter = new BuildMeter();
    private Mobs mobs;
    private Settings settings;
    private Values values;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource clock;
    private WorldShapes.Handle shapes;
    private NameTagText.Handle handle;
    private ValuePublisher<Long> percent;
    private ValuePublisher<Boolean> estimate;
    private ValuePublisher<Long> helpers;
    private ValuePublisher<Long> pilesLeft;
    private ValuePublisher<Long> pilesTotal;
    private ValuePublisher<Double> rate;
    private ValuePublisher<Long> eta;
    private ValuePublisher<Double> pileDistance;
    private ValuePublisher<Boolean> visible;
    private ValuePublisher<Long> stunTarget;
    private List<Shape> previous = List.of();
    private final List<Drawn> drawn = new ArrayList<>();
    private final BuildSite buildSite = new BuildSite();
    private List<BuildSite.Pile> piles = List.of();
    private String phase = "";
    private boolean building, finished;
    private long lastSeen, expires, nextWarning;
    private int low, high;

    @Override
    public void activate(FeatureContext context) {
        KuudraPhase.READING.join(context);
        mobs = context.service(Mobs.class);
        context.own(mobs.need());
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        handle = context.own(context.service(NameTagText.class).add(context.featureId(), this::rewrite));
        percent = context.own(values.publish(PERCENT));
        estimate = context.own(values.publish(ESTIMATE));
        helpers = context.own(values.publish(HELPERS));
        pilesLeft = context.own(values.publish(PILES_LEFT));
        pilesTotal = context.own(values.publish(PILES_TOTAL));
        rate = context.own(values.publish(RATE));
        eta = context.own(values.publish(ETA));
        pileDistance = context.own(values.publish(PILE_DISTANCE));
        visible = context.own(values.publish(VISIBLE));
        stunTarget = context.own(values.publish(STUN_TARGET));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> reset()));
        context.own(values.observe(KuudraSupplies.PHASE, this::phaseChanged));
        for (var setting : List.of(MARKERS, MARKER_RANGE, BEAM, TAGS, STUN_PERCENT, DROP_ALERT,
                DONE_ALERT, SOUND, HUD, COLOR_LOW, COLOR_HIGH)) {
            context.own(settings.onChange(setting, ignored -> configure()));
        }
        configure();
        phaseChanged(values.get(KuudraSupplies.PHASE));
        context.on(MobsUpdated.class, ignored -> update());
        context.own(context.service(Hud.class).add(HudWidget.builder("combat.kuudra_build").hiddenByDefault().takesTurns("combat.kuudra_supplies", 20)
                .name("Ballista build").placement(Placement.below(Id.of("combat.kuudra_danger"), 4))
                .show(Show.ALWAYS).content(KuudraBuild::content)
                .preview(VISIBLE, true).preview(PERCENT, 45L).preview(ESTIMATE, false)
                .preview(PILES_LEFT, 2L).preview(PILES_TOTAL, 6L).preview(HELPERS, 3L)
                .preview(RATE, 1.2).preview(ETA, 46L).preview(PILE_DISTANCE, 4.2)
                .preview(KuudraSupplies.PHASE, "build").preview(KuudraFresh.VISIBLE, true)
                .preview(KuudraFresh.SECONDS, 7L).preview(KuudraFresh.LIST, "You 7s · Alex 4s")
                .preview(STUN_TARGET, 60L).build()));
    }

    private void configure() {
        low = color(COLOR_LOW);
        high = color(COLOR_HIGH);
        handle.refresh();
        if (building || expires != 0) {
            display();
            if (building) {
                draw();
                values.get(PERCENT).ifPresent(n -> stun(n.intValue()));
            }
        }
    }

    private void display() {
        visible.set(settings.get(HUD));
        stunTarget.set(settings.get(STUN_PERCENT));
    }

    private void phaseChanged(Optional<String> next) {
        // Without a phase the tags alone tell of a build.
        boolean wasBuild = phase.equals("build") || phase.isEmpty() && building;
        phase = next.orElse("");
        handle.refresh();
        if (phase.equals("fuel") && wasBuild) {
            finish(clock.millis());
        } else if (phase.equals("build")) {
            building = !finished;
            if (building) display();
        } else if (!phase.equals("fuel") || !finished) {
            reset();
        }
    }

    private void reset() {
        finished = false;
        lastSeen = nextWarning = Long.MIN_VALUE;
        meter.reset();
        clear();
    }

    private void clear() {
        building = false;
        expires = 0;
        piles = List.of();
        drawn.clear();
        replace(List.of());
        handle.refresh();
        for (var publisher : List.of(percent, estimate, helpers, pilesLeft, pilesTotal,
                rate, eta, pileDistance, visible, stunTarget)) publisher.clear();
    }

    private void update() {
        if (finished) {
            if (expires != 0 && clock.millis() >= expires) clear();
            return;
        }
        if (!phase.isEmpty() && !phase.equals("build")) return;
        long now = clock.millis();
        var site = buildSite.scan(mobs.nameTags());
        var reading = site.percent();
        if (phase.isEmpty()) {
            if (reading.isPresent()) lastSeen = now;
            if (lastSeen < now - 3000) {
                // Walking out of range hides the display but does not start another run.
                if (building) clear();
                return;
            }
        }
        if (!building) {
            building = true;
            handle.refresh();
        }
        display();
        piles = site.piles();
        if (piles.isEmpty()) {
            pilesLeft.clear();
            pilesTotal.clear();
        } else {
            long left = 0;
            for (var pile : piles) if (!pile.done()) left++;
            pilesLeft.set(left);
            pilesTotal.set((long) piles.size());
        }
        site.helpers().ifPresentOrElse(n -> helpers.set((long) n), helpers::clear);
        draw();
        if (reading.isEmpty()) {
            percent.clear();
            estimate.clear();
            rate.clear();
            eta.clear();
            return;
        }
        int n = reading.getAsInt();
        boolean inferred = site.total().isEmpty();
        meter.accept(n, inferred, now);
        percent.set((long) n);
        estimate.set(inferred);
        meter.rate().ifPresentOrElse(speed -> rate.set(tenth(speed)), rate::clear);
        meter.eta(now).ifPresentOrElse(eta::set, eta::clear);
        for (int step = 25; step <= 100; step += 25) {
            if (meter.crossed(step)) fire("step", step, 0);
        }
        stun(n);
        int loss = meter.drop();
        long threshold = settings.get(DROP_ALERT);
        if (threshold > 0 && loss >= threshold) {
            if (now >= nextWarning) {
                alerts.urgent("Build dropped " + loss + "%", 2);
                nextWarning = now + 3000;
            }
            fire("drop", n, loss);
        }
        // One finished pile in view is not the ballista: with the phase known, Elle says when it is built.
        if (n == 100 && (!inferred || phase.isEmpty())) finish(now);
    }

    private void stun(int n) {
        long tier = KuudraPatterns.tier(values);
        if ((tier == 0 || tier >= 3) && meter.stunDue(settings.get(STUN_PERCENT).intValue())) {
            alerts.title("Go stun", 2);
            if (settings.get(SOUND)) alerts.sound(Alerts.Sound.WARNING);
            fire("stun", n, 0);
        }
    }

    private void finish(long now) {
        if (finished) return;
        finished = true;
        building = false;
        expires = now + 3000;
        handle.refresh();
        if (phase.equals("fuel")) {
            percent.set(100L);
            estimate.set(false);
        }
        pilesLeft.set(0L);
        pileDistance.clear();
        eta.set(0L);
        replace(List.of());
        if (settings.get(DONE_ALERT)) alerts.asked("Ballista built", 2);
        fire("done", 100, 0);
    }

    private void fire(String kind, int n, int loss) {
        long tier = KuudraPatterns.tier(values);
        triggers.fire(EVENT, Map.of("kind", kind, "percent", (long) n, "delta", (long) loss,
                "tier", tier == 0 ? -1L : tier));
    }

    private int color(Setting<String> setting) {
        return ColorCode.of(settings.get(setting), setting);
    }

    private int ramp(int n) {
        int result = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int start = (low >>> shift) & 255;
            int end = (high >>> shift) & 255;
            result |= ((start * (100 - n) + end * n + 50) / 100) << shift;
        }
        return result;
    }

    /** The two shapes of one pile, kept while the pile looks the same. */
    private record Drawn(BuildSite.Pile pile, int color, Shape label, Shape outline) {
        static Drawn of(BuildSite.Pile pile, int color) {
            Vec3 pos = pile.position();
            String label = pile.percent().isPresent() ? pile.percent().getAsInt() + "%" : "Build";
            return new Drawn(pile, color, new Shape.Label(pos.add(0, .6, 0), label, color, false, true),
                    new Shape.Outline(Box.around(pos, 1, 1), color, false, false));
        }
    }

    private Drawn drawn(BuildSite.Pile pile, int color) {
        for (var known : drawn) if (known.color == color && known.pile.equals(pile)) return known;
        // At most 16 piles stand at once; an old look is not worth keeping.
        if (drawn.size() >= 32) drawn.clear();
        var made = Drawn.of(pile, color);
        drawn.add(made);
        return made;
    }

    private void draw() {
        var next = new ArrayList<Shape>();
        Vec3 feet = mobs.player().orElse(null);
        double nearest = Double.POSITIVE_INFINITY;
        Shape.Beam beam = null;
        for (var pile : piles) {
            if (pile.done() || feet == null) continue;
            Vec3 pos = pile.position();
            double distance = pos.distanceTo(feet);
            nearest = Math.min(nearest, distance);
            if (!settings.get(MARKERS) || distance > settings.get(MARKER_RANGE)) continue;
            int color = ramp(pile.percent().orElse(0));
            var shown = drawn(pile, color);
            next.add(shown.label);
            next.add(shown.outline);
            if (distance == nearest && settings.get(BEAM)) beam = new Shape.Beam(pos, color);
        }
        if (beam != null) next.add(beam);
        if (Double.isFinite(nearest)) pileDistance.set(tenth(nearest));
        else pileDistance.clear();
        replace(next);
    }

    private void replace(List<Shape> next) {
        if (!previous.equals(next)) {
            previous = List.copyOf(next);
            shapes.set(previous);
        }
    }

    private Optional<Edit> rewrite(Tag tag) {
        if (!building) return Optional.empty();
        String mode = settings.get(TAGS);
        if (mode.equals("keep")) return Optional.empty();
        String text = tag.plain();
        boolean hide = mode.equals("hide");
        if (KuudraPatterns.BUILD.compiled().matcher(text).matches()
                || KuudraBuildPatterns.DONE.compiled().matcher(text).matches()) {
            return hide ? Optional.of(Edit.hide()) : Optional.empty();
        }
        var match = KuudraBuildPatterns.PILE.compiled().matcher(text);
        String prefix = "";
        if (!match.matches()) {
            match = KuudraBuildPatterns.TOTAL.compiled().matcher(text);
            if (!match.matches()) return Optional.empty();
            prefix = "Ballista ";
        }
        if (hide) return Optional.of(Edit.hide());
        int n = Integer.parseInt(match.group("percent"));
        return Optional.of(Edit.text(List.of(new Span(prefix + n + "%", ramp(n) & 0xFFFFFF, n == 100))));
    }

    private static double tenth(double n) {
        return Math.round(n * 10) / 10.0;
    }

    static Element content(ValueReader reader) {
        if (!reader.get(VISIBLE).orElse(false)) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        var header = Ui.header("Ballista");
        long n = reader.get(PERCENT).orElse(-1L);
        if (n >= 0) {
            Tone tone = n == 100 ? Tone.SUCCESS : Tone.NEUTRAL;
            String prefix = reader.get(ESTIMATE).orElse(false) ? "~" : "";
            header = Ui.header("Ballista", Ui.value(prefix + n + "% built", tone));
            rows.add(HealthLabel.meter(n / 100.0, tone));
        } else {
            rows.add(Ui.hint("Go closer to read the progress"));
        }
        // What nobody can tell right now has no row.
        reader.get(ETA).ifPresent(v -> rows.add(Ui.row("Done in", SkyblockCalendar.countdown(v))));
        reader.get(PILES_TOTAL).ifPresent(total -> rows.add(Ui.row("Piles left", reader.get(PILES_LEFT).orElse(0L) + "/" + total)));
        reader.get(HELPERS).ifPresent(count -> rows.add(Ui.row("Players building", count.toString())));
        var speed = reader.get(RATE);
        boolean building = reader.get(KuudraSupplies.PHASE).orElse("").equals("build");
        boolean own = building && reader.get(KuudraFresh.SECONDS).isPresent();
        speed.ifPresent(v -> rows.add(Ui.row("Build speed", "+" + v + "%/s")));
        if (building && reader.get(KuudraFresh.VISIBLE).orElse(false)) {
            reader.get(KuudraFresh.LIST).ifPresent(text -> rows.add(freshRow(text, own)));
        }
        reader.get(PILE_DISTANCE).ifPresent(v -> rows.add(Ui.row("Nearest pile", v + " m")));
        long target = reader.get(STUN_TARGET).orElse(0L);
        if (target > 0) {
            String wait = speed.filter(v -> v > 0.05 && n < target)
                    .map(v -> " · in " + (long) Math.ceil((target - n) / v) + "s").orElse("");
            rows.add(Ui.row("Go stun", "at " + target + "%" + wait));
        }
        return Ui.card(header, rows);
    }

    private static Element freshRow(String text, boolean own) {
        if (!own) return Ui.row("Fresh Tools", text);
        int split = text.indexOf(" · ");
        if (split < 0) return Ui.row("Fresh Tools", text, Tone.SUCCESS);
        return Ui.row("Fresh Tools",
                io.github.maltenn.skyblockultimate.api.ui.Span.of(text.substring(0, split), Tone.SUCCESS.text()),
                io.github.maltenn.skyblockultimate.api.ui.Span.of(text.substring(split), Tone.NEUTRAL.text()));
    }
}
