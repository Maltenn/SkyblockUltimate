package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.world.MarkStyle;
import io.github.maltenn.skyblockultimate.api.world.ParticleSent;
import io.github.maltenn.skyblockultimate.api.world.Particles;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Marks where the game's own Secret Tracker item points: its particles give the direction, its chat line the distance. */
@RegisterFeature(id = "dungeons.secret_tracker", islands = {"dungeon"})
public final class SecretTracker implements Feature {
    public static final Setting<String> MARK = MarkStyle.place("dungeons.secret_tracker.mark", MarkStyle.BOTH);
    public static final ValueKey<Long> DISTANCE = ValueKey.of("dungeon.tracked_secret", Long.class);

    /** Source: SkyHanni DungeonSecretTrackerLocator.kt; OBSERVED */
    static final TextPattern FOUND = TextPattern.anchored("chat.dungeon.secret_tracker", "There's a secret",
            "^There's a secret (?<distance>\\d{1,3}) blocks?(?:.* and (?<height>\\d{1,3}) blocks?)?\\b.*!$",
            "There's a secret 11 blocks in front of you!",
            "There's a secret 38 blocks in front of you and 15 blocks above you!");
    /** Source: SkyHanni DungeonSecretTrackerLocator.kt; OBSERVED */
    static final TextPattern NONE = TextPattern.anchored("chat.dungeon.secret_tracker_none", "There are no missing secrets",
            "^There are no missing secrets near you!$", "There are no missing secrets near you!");

    static final String ITEM = "SECRET_TRACKER", PARTICLE = "minecraft:happy_villager";
    private static final int COLOR = 0xffce9aff;
    private static final long WATCH_MS = 5_000, SHOWN_MS = 120_000;
    /** A known secret this close to the spot is the one meant. */
    private static final double SAME = 4;

    private FeatureContext context;
    private Values values;
    private InstantSource time;
    private PlayerPosition player;
    private WorldShapes.Handle shapes;
    private ValuePublisher<Long> distance;
    private TrackerTrail trail;
    private Subscription watch;
    private long usedAt;
    private Vec3 spot;
    /** The known secret that the spot is, and its room. */
    private Vec3 known;
    private String room;
    private String name;

    @Override public void activate(FeatureContext context) {
        this.context = context;
        values = context.service(Values.class);
        time = context.service(InstantSource.class);
        player = context.service(PlayerPosition.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.style(MARK);
        distance = context.own(values.publish(DISTANCE));
        trail = null;
        watch = null;
        spot = null;
        context.own(this::stop);
        context.on(ItemUsed.class, this::used);
        context.on(ParticleSent.class, packet -> {
            if (watch != null && packet.type().equals(PARTICLE) && trail.accept(packet)) locate();
        });
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), FOUND, match -> {
            if (trail == null || time.millis() - usedAt > WATCH_MS) return;
            String height = match.group("height");
            trail.far(Math.hypot(Integer.parseInt(match.group("distance")), height == null ? 0 : Integer.parseInt(height)));
            locate();
        }));
        context.own(chat.on(context.featureId(), NONE, _ -> clear()));
        context.own(chat.on(context.featureId(), SplitCues.ENTRY, _ -> clear()));
        context.own(values.observe(SkyblockValues.SERVER, _ -> clear()));
        context.scheduler().every(4, this::update);
    }

    private void used(ItemUsed event) {
        if (event.item() == null || !event.item().id().equals(ITEM)) return;
        // The game ignores a click while the last trail still flies.
        if (trail != null && trail.flying(event.atMillis())) return;
        clear();
        trail = new TrackerTrail(event.eye());
        usedAt = event.atMillis();
        watch = context.service(Particles.class).watchSent(Set.of(PARTICLE));
    }

    private void locate() {
        Vec3 found = trail.end();
        if (found == null) return;
        spot = found;
        name = "Secret";
        known = null;
        double near = SAME;
        var places = values.get(RoomMarks.PLACES).orElse(new RoomMarks.Places("", Map.of()));
        for (var open : places.open().entrySet()) {
            Vec3 centre = open.getKey().add(.5, .5, .5);
            if (centre.distanceTo(found) >= near) continue;
            near = centre.distanceTo(found);
            spot = centre;
            name = open.getValue();
            known = open.getKey();
            room = places.room();
        }
        update();
    }

    private void update() {
        long now = time.millis();
        if (watch != null && now - usedAt > WATCH_MS) stop();
        if (spot == null) return;
        // Taken from further away than three blocks.
        if (known != null && values.get(RoomMarks.PLACES).filter(p -> p.room().equals(room) && !p.open().containsKey(known)).isPresent()) {
            clear();
            return;
        }
        var feet = player.feet().orElse(null);
        if (feet == null) return;
        double far = feet.add(0, 1, 0).distanceTo(spot);
        if (far <= 3 || now - usedAt > SHOWN_MS) {
            clear();
            return;
        }
        distance.set(Math.round(far));
        // The item itself tells the player this place, so it shows through walls.
        shapes.set(List.of(new Shape.Outline(new Box(spot.add(-.5, -.5, -.5), spot.add(.5, .5, .5)), COLOR, false, true),
                new Shape.Label(spot.add(0, 1.1, 0), name, COLOR, true, true)));
    }

    private void stop() {
        if (watch != null) watch.close();
        watch = null;
    }

    private void clear() {
        stop();
        trail = null;
        spot = null;
        shapes.set(List.of());
        distance.clear();
    }
}
