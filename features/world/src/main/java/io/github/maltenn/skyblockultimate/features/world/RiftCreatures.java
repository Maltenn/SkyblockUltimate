package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.HeadStand;
import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;

@RegisterFeature(id = "world.rift_creatures", islands = {RiftTime.ISLAND, "the_rift"})
public final class RiftCreatures implements Feature {
    private static final String PREFIX = "world.rift_creatures.";
    public static final Setting<Boolean> LARVA = Setting.toggle(PREFIX + "larva", true);
    public static final Setting<Boolean> ODONATA = Setting.toggle(PREFIX + "odonata", true);
    public static final Setting<Long> RANGE = Setting.wholeNumber(PREFIX + "range", 24, 8, 48);
    public static final Setting<Long> MAX_MARKS = Setting.wholeNumber(PREFIX + "max_marks", 12, 1, 32);
    public static final Setting<Boolean> OUTLINE = Setting.toggle(PREFIX + "outline", true);
    public static final Setting<Boolean> HOLD_TIMER = Setting.toggle(PREFIX + "hold_timer", true);
    public static final Setting<Long> BOTTLE_RANGE = Setting.wholeNumber(PREFIX + "bottle_range", 4, 2, 8);
    public static final Setting<Long> FACING_DEGREES = Setting.wholeNumber(PREFIX + "facing_degrees", 15, 5, 45);
    public static final Setting<Boolean> LEARN = Setting.toggle(PREFIX + "learn", true).more();
    // SkyHanni-REPO constants/Skulls.json RIFT_LARVA and MOB_ODONATA (MIT, notice in data/world/head_skins.LICENSE.txt),
    // read by SkyHanni RiftLarva.kt and RiftOdonata.kt. Not seen in our recordings.
    public static final Setting<String> LARVA_TEXTURES = Setting.text(PREFIX + "larva_textures",
            "4ceb0ed8fc2272b3d3d820676d52a38e7b2e8da8c687a233e0dabaa16c0e96df").onlyIf(LARVA);
    public static final Setting<String> ODONATA_TEXTURES = Setting.text(PREFIX + "odonata_textures",
            "9fd806defdfdf59b1f2609c8ee364666de66127a623415b5430c9358c601ef7c").onlyIf(ODONATA);

    static final ValueKey<Long> LARVAS = ValueKey.of("world.larvas_near", Long.class);
    static final ValueKey<Long> ODONATAS = ValueKey.of("world.odonatas_near", Long.class);
    static final ValueKey<Double> LARVA_DISTANCE = ValueKey.of("world.larva_distance", Double.class);
    static final ValueKey<Double> ODONATA_DISTANCE = ValueKey.of("world.odonata_distance", Double.class);
    static final ValueKey<Double> HOLD = ValueKey.of("world.odonata_hold", Double.class);
    static final ValueKey<String> LARVA_TEXTURE = ValueKey.of("world.larva_texture", String.class);
    static final ValueKey<String> ODONATA_TEXTURE = ValueKey.of("world.odonata_texture", String.class);
    static final Id LEARNED = Id.of("world.creature_learned");
    static final Id HELD = Id.of("world.odonata_held");

    private static final int BLUE = 0x7058C4FF, REACHABLE = 0xC058C4FF;
    private static final int PURPLE = 0x70B78CFF, FACED = 0xC0B78CFF;
    private static final int WHITE = 0xFFFFFFFF, GREEN = 0xFF6EE7A0;
    // Feature instances are per activation. Keep only learned skins across visits in this client.
    private static final Map<Values, CreatureWatch> SESSIONS = new WeakHashMap<>();
    private final Set<String> warned = new HashSet<>();
    private CreatureWatch watch;
    private CreatureWatch.Options options;
    private Settings settings;
    private Mobs mobs;
    private PlayerPosition player;
    private InstantSource clock;
    private Triggers triggers;
    private Subscription demand;
    private WorldShapes.Handle shapes;
    private ValuePublisher<Long> larvas, odonatas;
    private ValuePublisher<Double> larvaDistance, odonataDistance, hold;
    private ValuePublisher<String> larvaTexture, odonataTexture;
    private String item = "";
    private boolean larva;
    private Sample sample;
    private record Sample(List<HeadStand> worn, List<HeadStand> held, Vec3 feet, Optional<Look> look, long time) {}
    private Display drawn;
    private record Display(Set<Integer> ids, Integer focus, int tenths) {}

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        mobs = context.service(Mobs.class);
        player = context.service(PlayerPosition.class);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        Values values = context.service(Values.class);
        watch = SESSIONS.computeIfAbsent(values, ignored -> new CreatureWatch());
        larvas = context.own(values.publish(LARVAS));
        odonatas = context.own(values.publish(ODONATAS));
        larvaDistance = context.own(values.publish(LARVA_DISTANCE));
        odonataDistance = context.own(values.publish(ODONATA_DISTANCE));
        hold = context.own(values.publish(HOLD));
        larvaTexture = context.own(values.publish(LARVA_TEXTURE));
        odonataTexture = context.own(values.publish(ODONATA_TEXTURE));
        context.own(() -> {
            release();
            watch.reset();
        });
        values.get(SkyblockValues.PROFILE_ID).ifPresent(watch::profile);
        watch.last(true).ifPresent(larvaTexture::set);
        watch.last(false).ifPresent(odonataTexture::set);
        context.own(values.observe(SkyblockValues.PROFILE_ID, profile -> {
            // Every island change withdraws the id first. The skins still belong to the same profile.
            if (profile.isEmpty()) return;
            watch.profile(profile.get());
            watch.last(true).ifPresentOrElse(larvaTexture::set, larvaTexture::clear);
            watch.last(false).ifPresentOrElse(odonataTexture::set, odonataTexture::clear);
            clear();
        }));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> {
            watch.reset();
            clear();
        }));
        for (var setting : List.of(LARVA, ODONATA, RANGE, MAX_MARKS, OUTLINE, HOLD_TIMER, BOTTLE_RANGE,
                FACING_DEGREES, LEARN, LARVA_TEXTURES, ODONATA_TEXTURES))
            context.own(settings.onChange(setting, ignored -> configure()));
        context.own(values.observe(SkyblockValues.HELD_ITEM, held -> {
            item = held.map(SkyblockItem::id).orElse("");
            updateTool(true);
        }));
        context.on(MobsUpdated.class, ignored -> {
            if (demand != null) scan(true);
        });
        item = values.get(SkyblockValues.HELD_ITEM).map(SkyblockItem::id).orElse("");
        configure();
    }

    private void configure() {
        options = new CreatureWatch.Options(settings.get(RANGE).intValue(), settings.get(MAX_MARKS).intValue(),
                settings.get(BOTTLE_RANGE).intValue(), settings.get(FACING_DEGREES).intValue(), settings.get(LEARN),
                CreatureWatch.textures(settings.get(LARVA_TEXTURES)), CreatureWatch.textures(settings.get(ODONATA_TEXTURES)));
        for (String hash : options.larvas()) {
            if (options.odonatas().contains(hash) && warned.add(hash))
                System.getLogger(getClass().getName()).log(System.Logger.Level.INFO,
                        "Ignoring skin listed for both Rift creatures: " + hash);
        }
        drawn = null;
        updateTool(false);
    }

    private void updateTool(boolean handChanged) {
        boolean hook = CreatureWatch.HOOK.equals(item) && settings.get(LARVA);
        boolean bottle = CreatureWatch.BOTTLE.equals(item) && settings.get(ODONATA);
        if (!hook && !bottle) {
            if (demand != null) {
                release();
                clear();
            }
            return;
        }
        boolean starting = demand == null;
        if (starting) demand = mobs.need();
        if (larva != hook) clear();
        larva = hook;
        if (handChanged || starting) scan(false);
        else if (sample != null) apply(false);
    }

    private void release() {
        if (demand != null) demand.close();
        demand = null;
    }

    private void clear() {
        watch.stop();
        sample = null;
        drawn = null;
        shapes.set(List.of());
        larvas.clear();
        odonatas.clear();
        larvaDistance.clear();
        odonataDistance.clear();
        hold.clear();
    }

    private void scan(boolean fresh) {
        var feet = mobs.player();
        if (feet.isEmpty()) {
            clear();
            return;
        }
        sample = new Sample(mobs.heads(), mobs.heldHeads(), feet.get(),
                larva ? Optional.empty() : player.look(), clock.millis());
        apply(fresh);
    }

    private void apply(boolean fresh) {
        var reading = watch.read(sample.worn, sample.held, sample.feet, sample.look,
                item, options, sample.time, fresh);
        var marks = reading.marks();
        (larva ? larvas : odonatas).set((long) marks.size());
        var distance = larva ? larvaDistance : odonataDistance;
        if (marks.isEmpty()) distance.clear();
        else distance.set(Math.round(marks.getFirst().distance() * 10) / 10.0);
        if (!larva && reading.focus() != null) hold.set(reading.tenths() / 10.0);
        else hold.clear();
        draw(reading);
        for (String hash : reading.learned()) {
            (larva ? larvaTexture : odonataTexture).set(hash);
            triggers.fire(LEARNED, Map.of("kind", larva ? "larva" : "odonata", "texture", hash));
        }
        if (reading.completed() && settings.get(HOLD_TIMER)) triggers.fire(HELD, Map.of("seconds", 3.0));
    }

    private void draw(CreatureWatch.Reading reading) {
        var focus = reading.focus();
        boolean label = !larva && focus != null && settings.get(HOLD_TIMER) && settings.get(OUTLINE);
        Set<Integer> ids = new HashSet<>();
        for (var mark : reading.marks()) ids.add(mark.id());
        Display next = new Display(ids, focus == null ? null : focus.id(), label ? reading.tenths() : 0);
        if (next.equals(drawn)) return;
        drawn = next;
        List<Shape> result = new ArrayList<>();
        if (settings.get(OUTLINE)) {
            for (var mark : reading.marks()) {
                int color = larva ? BLUE : PURPLE;
                if (mark == focus) color = larva ? REACHABLE : FACED;
                result.add(new Shape.Outline(mark.box(), color, false, false));
            }
            if (label) {
                var box = focus.box();
                var at = box.center().add(0, (box.max().y() - box.min().y()) / 2 + .6, 0);
                int color = reading.tenths() == CreatureWatch.HOLD_TENTHS ? GREEN : WHITE;
                result.add(new Shape.Label(at, reading.tenths() / 10.0 + "s", color, false, false));
            }
        }
        shapes.set(result);
    }
}
