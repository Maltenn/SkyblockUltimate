package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.KillCredited;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Golden Ghoul, Old Wolf, Soul of the Alpha, Voidling Extremist and Millennia-Aged Blaze: an outline in plain
 * sight, and when asked for, the seconds until the next at each place one died. Quiet until the player has a slayer quest or
 * killed one. Places and times are learned from what the player sees.
 */
@RegisterFeature(id = "combat.area_minibosses", islands = {"hub", "foraging_1", "the_park", "combat_3", "the_end",
        "crimson_isle"})
public final class AreaMinibosses implements Feature {
    private static final String PREFIX = "combat.area_minibosses.";
    public static final Setting<Boolean> BOX = Setting.toggle(PREFIX + "box", true);
    public static final Setting<Boolean> TIMER = Setting.toggle(PREFIX + "timer", false);
    public static final Setting<String> COLOR = Setting.color(PREFIX + "color", "FFFFAA00");
    public static final Setting<String> LEARNED = Setting.text(PREFIX + "learned", "").more();
    /** How long one own kill counts as farming them. */
    static final long FARMING = 300_000;
    private static final int LATER = 0xFFAAB4C8;
    private static final double LABEL_HEIGHT = 1.5;

    private final TextMemo<Optional<AreaMiniboss>> names = new TextMemo<>(AreaMiniboss::of);
    private Settings settings;
    private Values values;
    private InstantSource time;
    private Mobs mobs;
    private WorldShapes.Handle shapes;
    private Subscription need;
    private MinibossPlaces places;
    private String saved;
    private long farmingUntil;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        time = context.service(InstantSource.class);
        mobs = context.service(Mobs.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        farmingUntil = 0;
        saved = settings.get(LEARNED);
        places = new MinibossPlaces(saved);
        context.own(settings.onChange(LEARNED, text -> {
            if (text.equals(saved)) return;
            saved = text;
            places = new MinibossPlaces(text);
        }));
        context.own(() -> {
            if (need != null) need.close();
            need = null;
        });
        for (var key : List.of(SkyblockValues.SERVER, SkyblockValues.ISLAND)) {
            context.own(values.observe(key, ignored -> travelled()));
        }
        context.own(values.observe(SkyblockValues.AREA, ignored -> demand()));
        context.own(values.observe(SlayerTracker.BOSS, ignored -> demand()));
        context.on(MobDied.class, death -> {
            if (need != null) places.died(death.id(), time.millis());
        });
        context.on(KillCredited.class, kill -> {
            if (AreaMiniboss.of(kill.death().name()).isPresent()) farmingUntil = time.millis() + FARMING;
        });
        context.on(MobsUpdated.class, event -> {
            if (need != null) read(event.mobs());
        });
        demand();
    }

    /** Another lobby has its own minibosses: its clocks and entity ids start new, the places are the same. */
    private void travelled() {
        places = new MinibossPlaces(saved);
        farmingUntil = 0;
        shapes.set(List.of());
        demand();
    }

    private boolean quest() {
        return !values.get(SlayerTracker.BOSS).orElse("").isEmpty();
    }

    private void demand() {
        // Sidebar areas in The End are small and Voidling Extremists stand outside the listed ones.
        boolean wanted = quest() || SlayerAreas.area(values.get(SkyblockValues.AREA).orElse("")).isPresent()
                || Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("the_end");
        if (wanted && need == null) {
            need = mobs.need();
        } else if (!wanted && need != null) {
            need.close();
            need = null;
            places.lookedAway();
            shapes.set(List.of());
        }
    }

    private void read(List<Mob> nearby) {
        var feet = mobs.player().orElse(null);
        if (feet == null) {
            shapes.set(List.of());
            return;
        }
        long now = time.millis();
        boolean takesPart = quest() || now < farmingUntil;
        int color = ColorCode.of(settings.get(COLOR), COLOR);
        List<Shape> drawn = new ArrayList<>();
        List<MinibossPlaces.Seen> seen = new ArrayList<>();
        names.begin(AreaMiniboss.NAME.compiled(), SpecialPatterns.CORRUPTED.compiled(),
                HighlightPatterns.MODIFIER.compiled());
        for (Mob mob : nearby) {
            var kind = names.get(mob.name());
            // A loose tag gets its body's id a read later.
            if (kind.isEmpty() || mob.box().isEmpty() || mob.health().orElse(1) == 0) continue;
            seen.add(new MinibossPlaces.Seen(mob.id(), kind.get(), mob.position()));
            if (takesPart && settings.get(BOX)) {
                drawn.add(new Shape.Outline(mob.box().get().grow(0.1), color, false, false));
            }
        }
        places.read(seen, feet, now);
        String next = places.save();
        if (!next.equals(saved)) {
            saved = next;
            settings.set(LEARNED, next);
        }
        if (takesPart && settings.get(TIMER)) {
            for (var due : places.due(feet, now)) {
                drawn.add(new Shape.Label(due.place().add(0, LABEL_HEIGHT, 0), text(due),
                        drawn.stream().noneMatch(Shape.Label.class::isInstance) ? color : LATER, false, false));
            }
        }
        shapes.set(drawn);
    }

    static String text(MinibossPlaces.Due due) {
        return due.kind().shown + (due.left() == 0 ? " any moment"
                : (due.learned() ? " " : " ~") + (due.left() + 999) / 1000 + "s");
    }
}
