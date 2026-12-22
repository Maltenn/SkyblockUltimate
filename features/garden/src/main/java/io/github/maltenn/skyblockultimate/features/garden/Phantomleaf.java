package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "garden.phantomleaf", islands = {"garden"})
public final class Phantomleaf implements Feature {
    public static final Setting<Boolean> MARKS = Setting.toggle("garden.phantomleaf.marks", true);
    public static final Setting<Boolean> BEAM = Setting.toggle("garden.phantomleaf.beam", true);
    public static final Setting<Boolean> CARD = Setting.toggle("garden.phantomleaf.card", true);
    public static final Setting<Double> TOLERANCE = Setting.number("garden.phantomleaf.tolerance", 0.01, 0.001, 0.2);
    public static final Setting<Long> MAX_MARKS = Setting.wholeNumber("garden.phantomleaf.max_marks", 12, 1, 50);
    public static final Setting<Long> TIMEOUT = Setting.wholeNumber("garden.phantomleaf.timeout_seconds", 120, 30, 600);
    public static final ValueKey<Long> SPOTS = ValueKey.of("garden.phantomleaf_spots", Long.class);
    public static final ValueKey<String> SPOT = ValueKey.of("garden.phantomleaf_spot", String.class);
    public static final Id LOCATED = Id.of("garden.phantomleaf_located");
    public static final Id FOUND = Id.of("garden.phantomleaf_found");

    private final PhantomleafHunt hunt = new PhantomleafHunt();
    private FeatureContext context;
    private InstantSource clock;
    private Settings settings;
    private Triggers triggers;
    private Hud hud;
    private PlayerPosition position;
    private ValuePublisher<Long> count;
    private ValuePublisher<String> spot;
    private Subscription watch;
    private Subscription timeout;
    private WorldShapes.Handle marks;
    private boolean restarting;

    @Override
    public void activate(FeatureContext ctx) {
        context = ctx;
        clock = ctx.service(InstantSource.class);
        settings = ctx.service(Settings.class);
        triggers = ctx.service(Triggers.class);
        position = ctx.service(PlayerPosition.class);
        hud = ctx.service(Hud.class);
        var values = ctx.service(Values.class);
        count = ctx.own(values.publish(SPOTS));
        spot = ctx.own(values.publish(SPOT));
        ctx.own(hud.add(HudWidget.builder("garden.phantomleaf").name("Phantomleaf")
                .placement(Placement.below(Id.of("garden.hud"), 4)).show(Show.WHEN_ACTIVE)
                .activity(SPOTS).happening(v -> v.get(SPOTS).isPresent())
                .content(this::card).preview(SPOTS, 4L).build()));
        ctx.own((Subscription) this::stop);
        ctx.own(settings.onChange(MARKS, ignored -> draw()));
        ctx.own(settings.onChange(BEAM, ignored -> draw()));
        ctx.own(settings.onChange(MAX_MARKS, ignored -> draw()));
        ctx.own(settings.onChange(CARD, ignored -> hud.invalidate(ctx.featureId())));
        ctx.on(ChatReceived.class, event -> {
            String line = event.text();
            if (!line.contains("Phantomleaf")) return;
            if (PhantomleafPatterns.START.compiled().matcher(line).matches()
                    && values.get(SkyblockValues.ISLAND).map(Islands::id).filter("garden"::equals).isPresent()) {
                stop();
                hunt.start(clock.millis());
                watch = ctx.service(Sounds.class).watch(Set.of(PhantomleafHunt.DRUM));
                timeout = ctx.scheduler().every(20, this::checkTime);
            } else if (hunt.running() && PhantomleafPatterns.FOUND.compiled().matcher(line).matches()) {
                stop();
                triggers.fire(FOUND, Map.of());
            } else if (hunt.running() && PhantomleafPatterns.FAILED.compiled().matcher(line).matches()) {
                stop();
            }
        });
        ctx.on(SoundHeard.class, this::sound);
    }

    private void checkTime() {
        long now = clock.millis();
        if (hunt.expired(now, settings.get(TIMEOUT))) stop();
        else if (restarting && !hunt.restarted(now)) {
            restarting = false;
            hud.invalidate(context.featureId());
        }
    }

    private void stop() {
        if (!hunt.end()) return;
        watch.close();
        timeout.close();
        restarting = false;
        count.clear();
        spot.clear();
        draw();
    }

    private void sound(SoundHeard sound) {
        if (!hunt.running() || !PhantomleafHunt.DRUM.equals(sound.id())) return;
        var before = hunt.spots();
        if (!hunt.hear(sound, position.feet(), settings.get(TOLERANCE))) return;
        var candidates = hunt.spots();
        if (candidates.isEmpty()) return;
        count.set((long) candidates.size());
        restarting = hunt.restarted(clock.millis());
        if (!before.equals(candidates)) draw();
        if (candidates.size() == 1) {
            var target = candidates.iterator().next();
            spot.set(target.coordinates());
            if (hunt.firstLocation()) triggers.fire(LOCATED,
                    Map.of("x", (long) target.x(), "y", (long) PhantomleafField.Y, "z", (long) target.z()));
        } else spot.clear();
        hud.invalidate(context.featureId());
    }

    private Element card(ValueReader values) {
        if (!settings.get(CARD)) return Element.EMPTY;
        long size = values.get(SPOTS).orElse(0L);
        double distance = size == 1 && hunt.reading() != null ? hunt.reading().distance() : 0;
        return PhantomleafCard.draw(size, settings.get(MAX_MARKS), distance, hunt.restarted(clock.millis()));
    }

    private void draw() {
        hud.invalidate(context.featureId());
        var candidates = hunt.spots();
        if (candidates.isEmpty() || !settings.get(MARKS) || candidates.size() > settings.get(MAX_MARKS)) {
            if (marks != null) marks.close();
            marks = null;
            return;
        }
        var shapes = new ArrayList<Shape>();
        boolean one = candidates.size() == 1;
        int color = one ? 0xff4fd6a8 : 0xffffc870;
        for (var target : candidates) {
            var block = Box.block(target.x(), PhantomleafField.Y, target.z());
            shapes.add(new Shape.Outline(block, color, true, true));
            if (one && settings.get(BEAM)) shapes.add(new Shape.Beam(block.min().add(0.5, 0, 0.5), color));
        }
        if (marks == null) {
            marks = context.service(WorldShapes.class).add(shapes);
            marks.category(MarkerLook.HELPERS);
        } else marks.set(shapes);
    }
}
