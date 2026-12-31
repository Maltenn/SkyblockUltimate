package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.MarkStyle;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.fishing.SeaCreatureCatalog.Species;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;

/** Rare sea creature highlights and local alerts (#294). */
@RegisterFeature(id = "fishing.rare_highlight")
public final class RareHighlight implements Feature {
    private static final String PREFIX = "fishing.rare_highlight.";
    public static final Setting<Boolean> BOX = Setting.toggle(PREFIX + "box", true);
    public static final Setting<String> MARK = MarkStyle.seen(PREFIX + "mark", MarkStyle.OUTLINE).onlyIf(BOX);
    public static final Setting<Boolean> OTHERS = Setting.toggle(PREFIX + "others", true).onlyIf(BOX);
    public static final Setting<Boolean> OTHERS_TITLE = Setting.toggle(PREFIX + "others_title", true);
    public static final Setting<Boolean> OTHERS_SOUND = Setting.toggle(PREFIX + "others_sound", false);
    public static final Setting<Boolean> DESPAWN_ALERT = Setting.toggle(PREFIX + "despawn_alert", true);
    public static final Setting<Long> DESPAWN_MINUTES = Setting.wholeNumber(PREFIX + "despawn_minutes", 6, 1, 15);
    public static final Setting<Long> MAX = Setting.wholeNumber(PREFIX + "max", 10, 1, 30).onlyIf(BOX);
    public static final Setting<String> MIN_RARITY = Setting.text(PREFIX + "min_rarity", "legendary").main();
    public static final Setting<String> CREATURES = Setting.text(PREFIX + "creatures", "").more();
    public static final Setting<String> COLOR_EPIC = Setting.color(PREFIX + "color_epic", "FFAA00AA").onlyIf(BOX);
    public static final Setting<String> COLOR_LEGENDARY = Setting.color(PREFIX + "color_legendary", "FFFFAA00").onlyIf(BOX);
    public static final Setting<String> COLOR_MYTHIC = Setting.color(PREFIX + "color_mythic", "FFFF55FF").onlyIf(BOX);

    public static final ValueKey<Long> NEARBY = ValueKey.of("fishing.rare_nearby", Long.class);
    public static final ValueKey<Long> OWN = ValueKey.of("fishing.rare_own", Long.class);
    public static final ValueKey<String> NEAREST = ValueKey.of("fishing.rare_nearest", String.class);
    public static final ValueKey<Long> DESPAWN_SECONDS = ValueKey.of("fishing.rare_despawn_seconds", Long.class);
    private static final ValueKey<Rows> ROWS = ValueKey.of("fishing.rare_rows", Rows.class);

    private final RareCreatures tracker = new RareCreatures();
    private final SpeciesCounter counter = new SpeciesCounter();
    private Settings settings;
    private Values values;
    private Alerts alerts;
    private Triggers triggers;
    private Mobs mobs;
    private InstantSource clock;
    private Subscription need;
    private WorldShapes.Handle boxes;
    /** What to watch out for, said with every style. */
    private WorldShapes.Handle warnings;
    private ValuePublisher<Long> nearby;
    private ValuePublisher<Long> own;
    private ValuePublisher<String> nearest;
    private ValuePublisher<Long> seconds;
    private ValuePublisher<Rows> rows;

    @Override
    public void activate(FeatureContext context) {
        FishingActivity.READING.join(context);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        mobs = context.service(Mobs.class);
        clock = context.service(InstantSource.class);
        boxes = context.own(context.service(WorldShapes.class).add(List.of()));
        boxes.style(MARK);
        warnings = context.own(context.service(WorldShapes.class).add(List.of()));
        nearby = context.own(values.publish(NEARBY));
        own = context.own(values.publish(OWN));
        nearest = context.own(values.publish(NEAREST));
        seconds = context.own(values.publish(DESPAWN_SECONDS));
        rows = context.own(values.publish(ROWS));
        context.own((Subscription) this::release);
        context.own(values.observe(FishingTracker.ACTIVE, ignored -> demand()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> reset()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> reset()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> reset()));
        SeaCreatureSpecies.listen(context, counter, clock, (species, inline) -> {
            Instant now = clock.instant();
            int count = counter.count(now, inline, true);
            if (allowed()) tracker.caught(species, count, now);
        });
        SeaCreatureSpecies.cocoons(context, species -> {
            if (allowed()) tracker.cocooned(species, clock.instant());
        });
        context.on(MobsUpdated.class, event -> {
            if (need == null) return;
            Instant now = clock.instant();
            tracker.snapshot(event.mobs(), mobs.player(), now);
            publish(now);
        });
        context.scheduler().every(20, this::tick);
        settings.get(OTHERS_TITLE);
        settings.get(OTHERS_SOUND);
        settings.get(DESPAWN_ALERT);
        for (Setting<?> setting : List.of(BOX, OTHERS, MAX, COLOR_EPIC, COLOR_LEGENDARY, COLOR_MYTHIC)) {
            settings.get(setting);
            context.own(settings.onChange(setting, ignored -> draw(tracker.alive(clock.instant()))));
        }
        context.own(settings.onChange(MIN_RARITY, ignored -> configure()));
        context.own(settings.onChange(CREATURES, ignored -> configure()));
        context.own(settings.onChange(DESPAWN_MINUTES, ignored -> configure()));
        configure();
        reset();
        context.own(context.service(Hud.class).add(widget()));
    }

    private void configure() {
        tracker.configure(settings.get(MIN_RARITY), settings.get(DESPAWN_MINUTES), settings.get(CREATURES));
        tick();
    }

    private boolean allowed() {
        return switch (values.get(SkyblockValues.ISLAND).orElse("")) {
            case "dungeon", "kuudra", "kuudras_hollow" -> false;
            default -> true;
        };
    }

    private void reset() {
        tracker.clear();
        counter.cancel();
        publish(clock.instant());
    }

    private void release() {
        if (need != null) need.close();
        need = null;
    }

    private void demand() {
        if (!allowed() || !(tracker.tracking() || values.get(FishingTracker.ACTIVE).orElse(false))) release();
        else if (need == null) need = mobs.need();
    }

    private void tick() {
        Instant now = clock.instant();
        tracker.advance(now);
        if (need != null) publish(now);
    }

    private void publish(Instant now) {
        List<RareCreature> alive = tracker.alive(now);
        nearby.set((long) alive.size());
        own.set(alive.stream().filter(RareCreature::own).count());
        alive.stream().min(Comparator.comparingDouble(RareCreature::distance))
                .ifPresentOrElse(c -> nearest.set(c.species().name()), nearest::clear);
        alive.stream().filter(RareCreature::own).mapToLong(RareCreature::seconds).min()
                .ifPresentOrElse(seconds::set, seconds::clear);
        if (alive.isEmpty()) rows.clear();
        else rows.set(new Rows(alive.stream().limit(4)
                .map(c -> new Row(c.species(), c.own(), c.health(), c.seconds(), c.immune(), c.shield())).toList()));
        draw(alive);
        demand();
        tracker.drain().forEach(this::fire);
    }

    private void fire(RareCreatures.Event event) {
        switch (event) {
            case RareCreatures.Seen(Species s, boolean mine) -> {
                triggers.fire(Id.of("fishing.rare_seen"), Map.of("species", s.key(), "name", s.name(),
                        "rarity", s.rarity(), "own", mine));
                // A party line can have told about this one a moment ago.
                if (mine) return;
                SameCatch same = SameCatch.of(values);
                boolean title = settings.get(OTHERS_TITLE);
                // A sound names nobody, so on its own it does not count as told.
                if (title ? !same.news(SameCatch.Source.SIGHT, s.key(), 1, clock.instant())
                        : same.known(SameCatch.Source.SIGHT, s.key(), 1, clock.instant())) return;
                if (title) alerts.notice("minecraft:prismarine_crystals", s.name() + " nearby", 2);
                if (settings.get(OTHERS_SOUND)) alerts.sound(Alerts.Sound.MOB);
            }
            case RareCreatures.Soon(Species s, long left) -> {
                triggers.fire(Id.of("fishing.rare_despawn_soon"), Map.of("species", s.key(),
                        "name", s.name(), "seconds", left));
                if (settings.get(DESPAWN_ALERT)) {
                    alerts.notice("minecraft:prismarine_crystals", s.name() + " despawns soon", 2);
                    alerts.sound(Alerts.Sound.WARNING);
                }
            }
            case RareCreatures.Gone(Species s, boolean mine, String reason, long alive) ->
                    triggers.fire(Id.of("fishing.rare_gone"), Map.of("species", s.key(), "name", s.name(),
                            "own", mine, "reason", reason, "seconds_alive", alive));
        }
    }

    private void draw(List<RareCreature> alive) {
        List<Shape> shapes = new ArrayList<>();
        List<Shape> warned = new ArrayList<>();
        if (settings.get(BOX)) {
            for (RareCreature c : RareCreatures.visible(alive, settings.get(OTHERS), settings.get(MAX))) {
                var box = c.box().orElseThrow().grow(.1);
                int color = color(c);
                shapes.add(new Shape.Outline(box, color, false, false));
                // The game's own name tag says who it is and how much health it has, so the name is a choice.
                String text = c.immune() > 0 ? "Immune " + c.immune() + "s" : !c.shield().isEmpty() ? capital(c.shield())
                        : c.seconds() < LATE ? time(c.seconds()) + " left" : "";
                Vec3 at = new Vec3(box.center().x(), box.max().y() + .25, box.center().z());
                if (!text.isEmpty()) warned.add(new Shape.Label(at, text, color, false, false));
                else shapes.add(new Shape.Label(at, c.species().name() + (c.own() ? "" : " · other player"), color, false, false));
            }
        }
        boxes.set(shapes);
        warnings.set(warned);
    }

    private int color(RareCreature c) {
        Setting<String> key = switch (c.species().rarity()) {
            case "mythic" -> COLOR_MYTHIC;
            case "legendary" -> COLOR_LEGENDARY;
            default -> COLOR_EPIC;
        };
        int argb = ColorCode.of(settings.get(key), key);
        return c.own() ? argb : (argb & 0xffffff) | ((argb >>> 25) << 24);
    }

    private static String time(long left) {
        return SkyblockCalendar.countdown(Duration.ofSeconds(left));
    }

    /** From here on the time it has left matters. */
    private static final long LATE = 60;

    private static String capital(String word) {
        return Character.toUpperCase(word.charAt(0)) + word.substring(1);
    }

    private static String health(OptionalLong hp) {
        return FishingProfit.compact(hp.orElseThrow()) + " HP";
    }

    // Only display fields participate in HUD invalidation, never movement or entity ids.
    private record Rows(List<Row> entries) {}
    private record Row(Species species, boolean mine, OptionalLong hp, long left, long immune, String shield) {
        Element element() {
            if (immune > 0) return Ui.row(species.name(), "Immune " + immune + "s");
            if (!shield.isEmpty()) return Ui.row(species.name(), capital(shield), Tone.WARNING);
            if (left < LATE) return Ui.row(species.name(), time(left) + " left", Tone.WARNING);
            return Ui.row(species.name(), mine && hp.isPresent() ? health(hp) : time(left) + " left");
        }
    }

    private static HudWidget widget() {
        return HudWidget.builder("fishing.rare_highlight").name("hud.fishing.rare_highlight")
                .placement(new Placement(new Placement.Target.Widget(Id.of("fishing.species")),
                        Anchor.BOTTOM_RIGHT, Anchor.TOP_RIGHT, 0, 4, 1f)).takesTurns("fishing.tracker", 40)
                // Your own creature keeps the card up as long as it lives, another player's shows for a moment.
                .content(RareHighlight::content).activity(NEARBY).happening(RareHighlight::own).preview(NEARBY, 2L)
                .preview(ROWS, new Rows(List.of(
                        new Row(SeaCreatureCatalog.byKey("lord_jawbus").orElseThrow(), true, OptionalLong.of(12300000), 261, 0, ""),
                        new Row(SeaCreatureCatalog.byKey("thunder").orElseThrow(), false, OptionalLong.empty(), 182, 0, ""))))
                .build();
    }

    private static boolean own(ValueReader values) {
        return values.get(ROWS).filter(rows -> rows.entries().stream().anyMatch(Row::mine)).isPresent();
    }

    static Element content(ValueReader values) {
        // Read so that the HUD watches the count from the start: the first one nearby has to wake the card.
        values.get(NEARBY);
        return values.get(ROWS).map(rows -> Ui.card(rows.entries().stream()
                .map(Row::element).toArray(Element[]::new))).orElse(Element.EMPTY);
    }
}
