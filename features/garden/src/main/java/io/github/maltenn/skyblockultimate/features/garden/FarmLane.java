package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@RegisterFeature(id = "garden.lane_alerts", islands = {"garden"}, ownOnly = true)
public final class FarmLane implements Feature {
    static final String ID = "garden.lane_alerts";
    public static final Setting<Long> BEFORE = Setting.wholeNumber(ID + ".seconds_before", 3, 1, 10).main();
    public static final Setting<Boolean> LINE = Setting.toggle(ID + ".line", false);
    public static final Setting<Boolean> TITLE = Setting.toggle(ID + ".title", false);
    public static final Setting<String> SOUND = Setting.choice(ID + ".sound", "off", "off", "ping", "bell");
    public static final Setting<Boolean> MARKER = Setting.toggle(ID + ".marker", true);
    public static final Setting<Boolean> THROUGH = Setting.toggle(ID + ".through_walls", true).more().onlyIf(MARKER);
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Long> MIN_PASS = Setting.wholeNumber(ID + ".min_pass", 10, 4, 60);
    public static final Setting<Boolean> FORGET = Setting.toggle(ID + ".forget", false).more();

    public static final ValueKey<String> HEADING = ValueKey.of("garden.lane_heading", String.class);
    public static final ValueKey<Long> BLOCKS = ValueKey.of("garden.lane_blocks_left", Long.class);
    public static final ValueKey<Double> SECONDS = ValueKey.of("garden.lane_seconds_left", Double.class);
    public static final ValueKey<Long> LENGTH = ValueKey.of("garden.lane_length", Long.class);
    public static final ValueKey<Long> PASSES = ValueKey.of("garden.lane_passes", Long.class);
    public static final ValueKey<String> STATE = ValueKey.of("garden.lane_state", String.class);
    static final ValueKey<String> ICON = ValueKey.of("garden.lane_icon", String.class);

    private Values values;
    private Settings settings;
    private InstantSource clock;
    private PlayerPosition position;
    private Mobs mobs;
    private Alerts alerts;
    private Triggers triggers;
    private Tracker tracker;
    private WorldShapes.Handle shapes;
    private FarmLaneCard.Marker marker;
    private FarmLaneBook book;
    private FarmLaneWalk walk;
    private String crop;
    private String key;
    private String icon;
    private long lastHit;
    private int pending;
    private Output<String> heading;
    private Output<Long> blocks;
    private Output<Double> seconds;
    private Output<Long> length;
    private Output<Long> passes;
    private Output<String> state;
    private Output<String> card;

    private static final class Output<T> {
        private final ValuePublisher<T> publisher;
        private T current;

        Output(FeatureContext context, ValueKey<T> key) {
            publisher = context.own(context.service(Values.class).publish(key));
        }

        void update(T value) {
            if (Objects.equals(current, value)) return;
            current = value;
            if (value == null) publisher.clear();
            else publisher.set(value);
        }
    }

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        position = context.service(PlayerPosition.class);
        mobs = context.service(Mobs.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        marker = null;
        heading = new Output<>(context, HEADING);
        blocks = new Output<>(context, BLOCKS);
        seconds = new Output<>(context, SECONDS);
        length = new Output<>(context, LENGTH);
        passes = new Output<>(context, PASSES);
        state = new Output<>(context, STATE);
        card = new Output<>(context, ICON);
        load();
        hold();
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> load()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> drop()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> drop()));
        context.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> hold()));
        context.own(values.observe(FarmingRate.CROP, ignored -> hold()));
        context.own(triggers.listen(Id.of("garden.lane_reset"), fields -> {
            if (fields.getOrDefault("crop", "") instanceof String name) forget(CropBlocks.key(name));
        }));
        context.own(settings.onChange(FORGET, this::resetSwitch));
        resetSwitch(settings.get(FORGET));
        context.on(BlockBroken.class, this::hit);
        context.scheduler().every(4, this::sample);
        context.own(context.service(Hud.class).add(FarmLaneCard.widget()));
    }

    private void load() {
        drop();
        book = values.get(SkyblockValues.PROFILE_ID).isPresent() ? FarmLaneBook.decode(tracker::label) : null;
    }

    private void resetSwitch(boolean requested) {
        if (!requested) return;
        forget(key);
        settings.set(FORGET, false);
    }

    private void forget(String which) {
        if (book == null) return;
        var previous = book.encode();
        book.forget(which);
        var remaining = book.encode();
        previous.keySet().stream().filter(k -> !remaining.containsKey(k)).forEach(tracker::removeLabel);
        if (which.isEmpty() || which.equals(key)) drop();
    }

    private String resolve(String name) {
        return CropBlocks.resolve(name, values.get(FarmingRate.CROP).orElse(""));
    }

    private void hold() {
        var tool = values.get(SkyblockValues.HELD_ITEM).flatMap(FarmingRate::crop);
        String next = tool.map(c -> resolve(c.name())).orElse("");
        if (!next.equals(crop)) drop();
        crop = next;
        key = CropBlocks.key(crop);
        icon = tool.map(FarmingRate.Crop::icon).orElse("");
    }

    private void drop() {
        walk = null;
        pending = 0;
        lastHit = -1;
        heading.update(null);
        blocks.update(null);
        seconds.update(null);
        length.update(null);
        passes.update(null);
        state.update(null);
        card.update(null);
        mark(null);
    }

    private void hit(BlockBroken event) {
        if (book == null || crop.isEmpty()) return;
        var name = CropBlocks.crop(event.block());
        if (name.isEmpty() || !crop.equals(resolve(name.get()))) return;
        if (lastHit >= 0 && expired(event.atMillis())) drop();
        lastHit = event.atMillis();
        pending++;
    }

    private boolean expired(long time) {
        return time - lastHit > settings.get(BlocksPerSecond.RUN_GAP) * 1000;
    }

    private void sample() {
        if (lastHit < 0) return;
        long now = clock.millis();
        Vec3 feet = position.feet().orElseGet(() -> mobs.player().orElse(null));
        if (expired(now) || !"garden".equals(Islands.id(values.get(SkyblockValues.ISLAND).orElse("")))
                || feet == null || PlotGrid.locate(feet.x(), feet.z()).isEmpty()) {
            drop();
            return;
        }
        if (walk == null) walk = new FarmLaneWalk();
        var sample = walk.sample(book, key, feet, now, pending, settings.get(MIN_PASS), settings.get(BEFORE));
        pending = 0;
        var v = sample.view();
        heading.update(v.heading());
        blocks.update(v.blocks());
        seconds.update(v.seconds() == null ? null : Math.round(v.seconds() * 10) / 10.0);
        length.update(v.length());
        passes.update(v.passes());
        state.update(v.state());
        card.update(v.blocks() != null && settings.get(HUD) ? icon : null);
        mark(v.ending() && settings.get(MARKER) ? FarmLaneCard.Marker.at(v, feet, settings.get(THROUGH)) : null);
        if (sample.end() != null) {
            book.encode().forEach(tracker::setLabel);
            triggers.fire(Id.of("garden.lane_switched"), Map.of("crop", crop, "passes", v.passes(),
                    "reason", sample.reason()));
            if (sample.learnedLength() != null) {
                triggers.fire(Id.of("garden.lane_learned"), Map.of("crop", crop, "length", sample.learnedLength()));
            }
        }
        if (v.soon()) remind(v);
    }

    private void mark(FarmLaneCard.Marker next) {
        if (Objects.equals(marker, next)) return;
        marker = next;
        shapes.set(next == null ? List.of() : next.shapes());
    }

    private void remind(FarmLaneWalk.View v) {
        long left = (long) Math.ceil(v.seconds());
        if (settings.get(LINE)) alerts.urgent("Lane end in " + left + "s · then " + v.next(), 2);
        if (settings.get(TITLE)) alerts.title("Lane end", 2);
        switch (settings.get(SOUND)) {
            case "ping" -> alerts.play(SoundChoice.of(Alerts.Sound.PING));
            case "bell" -> alerts.play(SoundChoice.of(Alerts.Sound.BELL));
            default -> { }
        }
        triggers.fire(Id.of("garden.lane_end_soon"), Map.of("crop", crop, "heading", v.heading(),
                "next", v.next(), "blocks", v.blocks(), "seconds", left));
    }
}
