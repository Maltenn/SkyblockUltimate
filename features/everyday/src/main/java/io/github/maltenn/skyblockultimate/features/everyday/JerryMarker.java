package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RegisterFeature(id = "everyday.jerry_marker")
public final class JerryMarker implements Feature {
    private static final String ID = "everyday.jerry_marker";
    public static final Setting<Boolean> OUTLINE = Setting.toggle(ID + ".outline", true);
    public static final Setting<Boolean> LINE = Setting.toggle(ID + ".line", true);
    public static final Setting<Boolean> LABEL = Setting.toggle(ID + ".label", true);
    public static final Setting<Boolean> BEAM = Setting.toggle(ID + ".golden_beam", true);
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> OTHERS = Setting.toggle(ID + ".others", false);

    static final ValueKey<Boolean> PERK = ValueKey.of("mayor.perk.jerrypocalypse.active", Boolean.class);
    public static final ValueKey<Boolean> ARMED = ValueKey.of("jerry.marker_armed", Boolean.class);
    public static final ValueKey<Long> VISIBLE = ValueKey.of("jerry.visible", Long.class);
    public static final ValueKey<String> COLOUR = ValueKey.of("jerry.nearest_colour", String.class);
    public static final ValueKey<Double> DISTANCE = ValueKey.of("jerry.nearest_distance", Double.class);
    public static final ValueKey<String> DIRECTION = ValueKey.of("jerry.nearest_direction", String.class);
    public static final ValueKey<Long> HITS = ValueKey.of("jerry.nearest_hits", Long.class);
    private static final ValueKey<Boolean> SHOW = ValueKey.of("jerry.marker_show", Boolean.class);

    private final JerryMarkerBook book = new JerryMarkerBook();
    private final Set<Integer> seen = new HashSet<>();
    private final Set<Integer> baseline = new HashSet<>();
    private boolean first = true;
    private boolean perk;
    private long until;
    private Settings settings;
    private Mobs mobs;
    private PlayerPosition player;
    private InstantSource clock;
    private Triggers triggers;
    private Subscription need;
    private WorldShapes.Handle shapes;
    private List<JerryMarkerBook.Entry> drawn = List.of();
    private Vec3 origin;
    private double lastDistance = Double.NaN;
    private int ownCount;
    private ValuePublisher<Boolean> armed;
    private ValuePublisher<Long> visible;
    private ValuePublisher<String> colour;
    private ValuePublisher<Double> distance;
    private ValuePublisher<String> direction;
    private ValuePublisher<Long> hits;
    private ValuePublisher<Boolean> show;

    @Override
    public void activate(FeatureContext context) {
        MayorPerks.READING.join(context);
        settings = context.service(Settings.class);
        mobs = context.service(Mobs.class);
        player = context.service(PlayerPosition.class);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        var values = context.service(Values.class);
        armed = context.own(values.publish(ARMED));
        visible = context.own(values.publish(VISIBLE));
        colour = context.own(values.publish(COLOUR));
        distance = context.own(values.publish(DISTANCE));
        direction = context.own(values.publish(DIRECTION));
        hits = context.own(values.publish(HITS));
        show = context.own(values.publish(SHOW));
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.category(MarkerLook.HELPERS);
        shapes.living();
        context.own(this::release);
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> reset()));
        context.on(ProfileChanged.class, ignored -> reset());
        context.on(MobsUpdated.class, update -> {
            if (need == null) return;
            if (update.self().isEmpty()) reset();
            else scan(update.mobs());
        });
        context.on(MobDied.class, death -> {
            var removed = book.remove(death.id());
            if (removed == null) return;
            if (removed.mob().ownedByPlayer() && !baseline.contains(death.id())) {
                triggers.fire(Id.of("jerry.killed"), Map.of("colour", removed.tag().colour()));
            }
            refresh(feet(), false);
        });
        book.others = settings.get(OTHERS);
        context.own(settings.onChange(OTHERS, enabled -> {
            book.others = enabled;
            if (need != null && !first) scan(mobs.nearby());
        }));
        for (var toggle : List.of(OUTLINE, LINE, LABEL, BEAM)) {
            context.own(settings.onChange(toggle, ignored -> refresh(feet(), true)));
        }
        context.own(settings.onChange(HUD, enabled -> {
            if (ownCount > 0) show.set(enabled);
        }));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), JerryPatterns.FOUND, match -> {
            until = clock.millis() + 600_000;
            check();
        }));
        context.own(values.observe(PERK, value -> {
            perk = value.orElse(false);
            check();
        }));
        perk = values.get(PERK).orElse(false);
        check();
        context.scheduler().every(20, this::check);
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("Your Jerry")
                .placement(Placement.below(Id.of("everyday.jerry"), 4)).rows(2).show(Show.WHEN_ACTIVE)
                .activity(COLOUR).happening(v -> v.get(COLOUR).isPresent()).content(JerryMarker::content)
                .preview(COLOUR, "green").preview(DISTANCE, 12.0).preview(DIRECTION, "ahead left")
                .preview(HITS, 3L).build()));
    }

    private void check() {
        if (perk || (until != 0 && clock.millis() < until) || ownCount > 0) {
            if (need == null) {
                need = mobs.need();
                armed.set(true);
            }
        } else if (need != null) {
            release();
            armed.clear();
            clear();
        }
    }

    private void release() {
        if (need != null) {
            var old = need;
            need = null;
            old.close();
        }
    }

    private void reset() {
        clear();
        check();
    }

    private void clear() {
        first = true;
        seen.clear();
        baseline.clear();
        book.clear();
        refresh(null, false);
    }

    private Vec3 feet() {
        return player.feet().or(mobs::player).orElse(null);
    }

    private void scan(List<Mob> nearby) {
        Vec3 feet = feet();
        book.update(nearby, feet);
        for (var entry : book.entries()) {
            int id = entry.mob().id();
            if (!entry.mob().ownedByPlayer() || !seen.add(id)) continue;
            if (first) baseline.add(id);
            else if (feet != null) triggers.fire(Id.of("jerry.spotted"),
                    Map.of("colour", entry.tag().colour(), "distance", Math.round(entry.distance())));
        }
        first = false;
        refresh(feet, false);
    }

    private void refresh(Vec3 feet, boolean force) {
        var nearest = book.nearest();
        if (nearest == null && ownCount > 0) {
            ownCount = 0;
            visible.clear();
            colour.clear();
            distance.clear();
            direction.clear();
            hits.clear();
            show.clear();
            lastDistance = Double.NaN;
        } else if (nearest != null) {
            int count = 0;
            for (var entry : book.entries()) if (entry.mob().ownedByPlayer()) count++;
            if (ownCount == 0) show.set(settings.get(HUD));
            if (ownCount != count) visible.set((long) count);
            ownCount = count;
            colour.set(nearest.tag().colour());
            hits.set((long) nearest.tag().hits());
            String word = JerryDirection.word(feet, nearest.mob().position(), player.look().orElse(null));
            if (word == null) direction.clear();
            else direction.set(word);
            if (feet == null) {
                distance.clear();
                lastDistance = Double.NaN;
            } else if (Double.isNaN(lastDistance) || Math.abs(nearest.distance() - lastDistance) >= 0.5) {
                lastDistance = Math.round(nearest.distance() * 10) / 10.0;
                distance.set(lastDistance);
            }
        }
        boolean line = nearest != null && settings.get(LINE);
        boolean moved = line && (origin == null ? feet != null : feet == null || origin.distanceTo(feet) >= 0.5);
        if (force || moved || book.moved(drawn)) {
            shapes.set(book.shapes(feet, settings.get(OUTLINE), line, settings.get(LABEL), settings.get(BEAM)));
            drawn = List.copyOf(book.entries());
            origin = feet;
        }
        if (nearest == null && need != null) check();
    }

    static Element content(ValueReader values) {
        String colour = values.get(COLOUR).orElse("");
        if (colour.isEmpty() || !values.get(SHOW).orElse(true)) return Element.EMPTY;
        String where = values.get(DISTANCE).map(d -> Math.round(d) + " m").orElse("");
        String word = values.get(DIRECTION).map(JerryDirection::display).orElse("");
        long hits = values.get(HITS).orElse(0L);
        long more = values.get(VISIBLE).orElse(1L) - 1;
        return Ui.card(Ui.row(JerryMarkerBook.title(colour), (where + " " + word).strip(),
                        colour.equals("golden") ? Tone.WARNING : Tone.NEUTRAL),
                hits > 0 ? Ui.row("Hits", Long.toString(hits), Tone.NEUTRAL) : Element.EMPTY,
                more > 0 ? Ui.hint("More " + more) : Element.EMPTY);
    }
}
