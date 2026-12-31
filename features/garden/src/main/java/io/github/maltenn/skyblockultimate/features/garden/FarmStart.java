package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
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
import io.github.maltenn.skyblockultimate.api.world.MarkStyle;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.garden.FarmStartBook.Farm;
import io.github.maltenn.skyblockultimate.features.garden.FarmStartBook.Start;
import io.github.maltenn.skyblockultimate.features.garden.FarmStartBook.Stop;
import java.time.InstantSource;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@RegisterFeature(id = "garden.farm_start", islands = {"garden"}, ownOnly = true)
public final class FarmStart implements Feature {
    private static final String PREFIX = "garden.farm_start.";
    private static final Setting<Boolean> ON = Setting.toggle(PREFIX + "enabled", true);
    public static final Setting<String> SHOW = Setting.choice(PREFIX + "show", "both", "both", "start", "last_stop");
    public static final Setting<Boolean> BEAM = Setting.toggle(PREFIX + "beam", true);
    public static final Setting<String> MARK = MarkStyle.place(PREFIX + "mark", MarkStyle.WALLS);
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> ALL_PLOTS = Setting.toggle(PREFIX + "all_plots", false).more();
    public static final Setting<Boolean> PIN_START = Setting.toggle(PREFIX + "pin_start", false);
    public static final Setting<Boolean> UNPIN = Setting.toggle(PREFIX + "unpin", false);
    public static final Setting<Boolean> FORGET = Setting.toggle(PREFIX + "forget", false);
    public static final Setting<Long> MIN_BLOCKS = Setting.wholeNumber(PREFIX + "min_blocks", 20, 5, 200);
    public static final Setting<Long> NEAR_BLOCKS = Setting.wholeNumber(PREFIX + "near_blocks", 4, 2, 16);
    public static final Setting<Long> KEEP_HOURS = Setting.wholeNumber(PREFIX + "keep_hours", 12, 0, 72);

    public static final ValueKey<String> CROP = ValueKey.of("garden.farm_start_crop", String.class);
    public static final ValueKey<String> PLOT = ValueKey.of("garden.farm_start_plot", String.class);
    public static final ValueKey<Long> DISTANCE = ValueKey.of("garden.farm_start_distance", Long.class);
    public static final ValueKey<Boolean> PINNED = ValueKey.of("garden.farm_start_pinned", Boolean.class);
    public static final ValueKey<String> STOP_PLOT = ValueKey.of("garden.farm_stop_plot", String.class);
    public static final ValueKey<Long> STOP_DISTANCE = ValueKey.of("garden.farm_stop_distance", Long.class);
    public static final ValueKey<Long> STOP_AGE = ValueKey.of("garden.farm_stop_age", Long.class);
    public static final ValueKey<Long> STOP_BLOCKS = ValueKey.of("garden.farm_stop_blocks", Long.class);
    public static final ValueKey<String> STATE = ValueKey.of("garden.farm_start_state", String.class);
    public static final ValueKey<Long> RUNS_SESSION = ValueKey.of("garden.farm_runs_session", Long.class);
    static final ValueKey<String> LOOK = ValueKey.of("garden.farm_start_look", String.class);
    static final ValueKey<String> CARD = ValueKey.of("garden.farm_start_card", String.class);

    private static final class Output<T> {
        private final ValuePublisher<T> publisher;
        private T current;

        Output(FeatureContext ctx, ValueKey<T> key) {
            publisher = ctx.own(ctx.service(Values.class).publish(key));
        }

        void set(T next) {
            if (Objects.equals(current, next)) return;
            current = next;
            if (next == null) publisher.clear();
            else publisher.set(next);
        }
    }

    private Output<String> crop;
    private Output<String> plot;
    private Output<Long> distance;
    private Output<Boolean> pinned;
    private Output<String> stopPlot;
    private Output<Long> stopDistance;
    private Output<Long> stopAge;
    private Output<Long> stopBlocks;
    private Output<String> state;
    private Output<Long> runsSession;
    private Output<String> look;
    private Output<String> card;
    private Values values;
    private Settings settings;
    private Tracker tracker;
    private Triggers triggers;
    private PlayerPosition position;
    private Mobs mobs;
    private WorldShapes.Handle shapes;
    private InstantSource clock;
    private FarmStartBook book;
    private Map<String, String> saved;
    private FarmStartRun run;
    private String held;
    private Vec3 drawn;
    private Stop visible;
    private boolean dirty;
    private boolean feedback;
    private long checkedSecond;

    @Override
    public void activate(FeatureContext ctx) {
        values = ctx.service(Values.class);
        settings = ctx.service(Settings.class);
        tracker = ctx.service(Trackers.class).tracker(ctx.featureId());
        triggers = ctx.service(Triggers.class);
        clock = ctx.service(InstantSource.class);
        position = ctx.service(PlayerPosition.class);
        mobs = ctx.service(Mobs.class);
        shapes = ctx.own(ctx.service(WorldShapes.class).add(List.of()));
        shapes.style(MARK);
        shapes.category(MarkerLook.HELPERS);
        crop = new Output<>(ctx, CROP);
        plot = new Output<>(ctx, PLOT);
        distance = new Output<>(ctx, DISTANCE);
        pinned = new Output<>(ctx, PINNED);
        stopPlot = new Output<>(ctx, STOP_PLOT);
        stopDistance = new Output<>(ctx, STOP_DISTANCE);
        stopAge = new Output<>(ctx, STOP_AGE);
        stopBlocks = new Output<>(ctx, STOP_BLOCKS);
        state = new Output<>(ctx, STATE);
        runsSession = new Output<>(ctx, RUNS_SESSION);
        look = new Output<>(ctx, LOOK);
        card = new Output<>(ctx, CARD);
        ctx.own(ctx.service(Hud.class).add(FarmStartCard.widget()));
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> load()));
        ctx.own(values.observe(SkyblockValues.ISLAND, ignored -> world()));
        ctx.own(values.observe(SkyblockValues.SERVER, ignored -> world()));
        ctx.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> hold()));
        ctx.own(values.observe(FarmingRate.CROP, ignored -> hold()));
        ctx.own(values.observe(PlotBorders.NAME, ignored -> dirty = true));
        ctx.own(values.observe(PlotBorders.NUMBER, ignored -> dirty = true));
        for (var key : List.of(SHOW, BEAM, HUD, ALL_PLOTS, MIN_BLOCKS, NEAR_BLOCKS,
                KEEP_HOURS, BlocksPerSecond.RUN_GAP)) {
            ctx.own(settings.onChange(key, ignored -> refresh()));
        }
        for (var key : List.of(PIN_START, UNPIN, FORGET)) {
            ctx.own(settings.onChange(key, on -> {
                if (on) action(key);
            }));
        }
        ctx.own(triggers.listen(Id.of("garden.farm_start_reset"), fields -> {
            Object name = fields.get("crop");
            if (name == null) book.reset(null);
            else if (name instanceof String s) book.reset(s);
            save();
            refresh();
        }));
        ctx.on(BlockBroken.class, this::hit);
        ctx.scheduler().every(4, this::sample);
        ctx.own(() -> end(garden() ? "off" : "world"));
        held = null;
        load();
        hold();
    }

    private boolean garden() {
        return values.get(SkyblockValues.ISLAND).map(Islands::id).filter("garden"::equals).isPresent();
    }

    private boolean known() {
        return values.get(SkyblockValues.PROFILE_ID).filter(id -> !id.isBlank()).isPresent();
    }

    private void load() {
        // The tracker has already switched profiles. Never finish the previous run into this one.
        run = null;
        book = known() ? FarmStartBook.decode(tracker::label) : new FarmStartBook();
        saved = book.encode();
        clear(null);
        refresh();
    }

    private void save() {
        var next = book.encode();
        saved.keySet().stream().filter(k -> !next.containsKey(k)).forEach(tracker::removeLabel);
        next.forEach((key, value) -> {
            if (!value.equals(saved.get(key))) tracker.setLabel(key, value);
        });
        saved = next;
        dirty = true;
    }

    private void world() {
        end("world");
        clear(null);
        dirty = true;
    }

    private String resolve(String name) {
        return CropBlocks.resolve(name, values.get(FarmingRate.CROP).orElse(""));
    }

    private void hold() {
        String next = values.get(SkyblockValues.HELD_ITEM).flatMap(FarmingRate::crop)
                .map(c -> resolve(c.name())).orElse(null);
        if (Objects.equals(held, next)) return;
        held = next;
        if (run != null) run.tool(held, clock.millis());
        clear(run == null ? null : "farming");
        dirty = true;
    }

    private Vec3 feet() {
        return position.feet().orElseGet(() -> mobs.player().orElse(null));
    }

    /** Where the farm of the first of these crops is, or empty. Silent when the player switched the farm marks off. */
    static String contestFarm(FeatureContext context, List<String> crops) {
        if (!context.service(Settings.class).get(ON)) return "";
        Values values = context.service(Values.class);
        if (crops.isEmpty() || values.get(SkyblockValues.PROFILE_ID).filter(id -> !id.isBlank()).isEmpty()) return "";
        Tracker saved = context.service(Trackers.class).tracker(Id.of("garden.farm_start"));
        for (String crop : crops) {
            if (!ContestPace.CROPS.contains(crop)) continue;
            var plot = FarmStartBook.savedPlot(crop, saved::label);
            if (plot.isEmpty()) continue;
            if (values.get(SkyblockValues.ISLAND).map(Islands::id).filter("garden"::equals).isPresent()
                    && !values.get(SkyblockValues.GUEST).orElse(false)) {
                Vec3 feet = context.service(PlayerPosition.class).feet()
                        .orElseGet(() -> context.service(Mobs.class).player().orElse(null));
                String here = feet == null ? values.get(PlotBorders.NUMBER).map(Object::toString).orElse("") : number(feet);
                if (plot.get().equals(here)) return "";
            }
            return crop + " on Plot " + plot.get();
        }
        return "";
    }

    private static String number(Vec3 p) {
        return p == null ? null : PlotGrid.locate(p.x(), p.z()).flatMap(PlotGrid::number).orElse(null);
    }

    private long gap() { return settings.get(BlocksPerSecond.RUN_GAP) * 1000; }

    private void hit(BlockBroken event) {
        if (held == null || CropBlocks.crop(event.block()).map(this::resolve).filter(held::equals).isEmpty()
                || !garden() || !known()) return;
        String number = number(event.position());
        if (number == null) return;
        Farm farm = new Farm(held, number);
        long now = event.atMillis();
        Vec3 p = feet();
        if (p == null) p = event.position();
        if (run != null) {
            String reason = run.change(farm, now, gap());
            if (reason == null) {
                run.hit(p, now);
                return;
            }
            end(reason);
        }
        expire(now);
        run = new FarmStartRun(farm, p, position.look(), now);
        clear("farming");
        Start start = book.start(farm);
        triggers.fire(Id.of("garden.farm_run_start"), Map.of("crop", held, "plot", number,
                "resumed", book.resumed(farm, run.start.feet()), "at_start", start != null
                        && start.feet().distanceTo(run.start.feet()) <= settings.get(NEAR_BLOCKS)));
    }

    private void end(String reason) {
        if (run == null) return;
        var finished = run.finish(reason, settings.get(MIN_BLOCKS));
        run = null;
        dirty = true;
        if (finished.isEmpty()) return;
        var result = finished.get();
        Farm farm = result.farm();
        Start before = book.start(farm);
        Stop stop = result.stop();
        book.store(farm, result.start(), stop);
        tracker.add("runs", 1);
        save();
        if (before != null && FarmStartBook.horizontal(before, book.start(farm)) > 3) {
            triggers.fire(Id.of("garden.farm_start_moved"), Map.of("crop", farm.crop(), "plot", farm.plot()));
        }
        triggers.fire(Id.of("garden.farm_run_end"), Map.of("crop", farm.crop(), "plot", farm.plot(),
                "blocks", stop.blocks(), "seconds", (stop.time() - result.start().time()) / 1000, "reason", reason));
    }

    private void action(Setting<Boolean> key) {
        settings.reset(key);
        if (!garden()) return;
        Vec3 p = feet();
        String number = number(p);
        String message = "no_plot";
        if (known() && held != null) {
            if (key == FORGET) {
                book.forget(held);
                message = "forgot";
            } else if (number != null) {
                Farm farm = new Farm(held, number);
                if (key == PIN_START) {
                    book.pin(farm, new Start(FarmStartRun.block(p), position.look(), clock.millis()));
                    message = "pinned";
                    triggers.fire(Id.of("garden.farm_start_pinned"), Map.of("crop", held, "plot", number));
                } else {
                    book.unpin(farm);
                    message = "unpinned";
                }
            }
            save();
            refresh();
        }
        state.set(message);
        feedback = true;
    }

    private void clear(String status) {
        feedback = false;
        drawn = null;
        visible = null;
        shapes.set(List.of());
        crop.set(null);
        plot.set(null);
        distance.set(null);
        pinned.set(null);
        stopPlot.set(null);
        stopDistance.set(null);
        stopAge.set(null);
        stopBlocks.set(null);
        state.set(status);
        runsSession.set(null);
        look.set(null);
        card.set(null);
    }

    private void expire(long now) {
        checkedSecond = now / 1000;
        if (book.expire(now, settings.get(KEEP_HOURS))) save();
    }

    private void refresh() {
        dirty = true;
        checkedSecond = -1;
        sample();
    }

    private void sample() {
        if (feedback) {
            feedback = false;
            state.set(run == null ? null : "farming");
            dirty = true;
        }
        if ((held == null && run == null) || !garden() || !known()) return;
        long now = clock.millis();
        Vec3 p = feet();
        if (run != null) {
            String reason = run.sample(p, now, gap());
            if (reason == null) return;
            end(reason);
            clear(null);
        }
        if (held == null || p == null) {
            if (drawn != null) clear(null);
            return;
        }
        if (checkedSecond != now / 1000) expire(now);
        if (dirty || drawn == null || drawn.distanceTo(p) >= .5) draw(p);
        if (visible != null) stopAge.set(Math.max(0, now - visible.time()) / 1000);
    }

    private String label(Farm farm) {
        if (values.get(PlotBorders.NUMBER).map(Object::toString).filter(farm.plot()::equals).isPresent()) {
            return values.get(PlotBorders.NAME).filter(s -> !s.isBlank() && !s.equals(farm.plot()))
                    .orElse("Plot " + farm.plot());
        }
        return "Plot " + farm.plot();
    }

    private void draw(Vec3 p) {
        dirty = false;
        drawn = p;
        long near = settings.get(NEAR_BLOCKS);
        String mode = settings.get(SHOW);
        var farms = book.farms(held);
        var stops = farms.stream().filter(f -> book.stop(f) != null).toList();
        Farm last = stops.stream().filter(f -> book.stop(f).feet().distanceTo(p) > near)
                .max(Comparator.comparingLong(f -> book.stop(f).time())).orElse(null);
        Farm primary = last != null ? last : farms.stream().max(Comparator.comparingLong(book::latest)).orElse(null);
        visible = mode.equals("start") || last == null ? null : book.stop(last);
        Start start = mode.equals("last_stop") || primary == null ? null : book.start(primary);
        boolean atStart = start != null && start.feet().distanceTo(p) <= near;
        boolean atStop = last == null && !stops.isEmpty();
        boolean showing = visible != null || start != null;
        String status = atStart ? "at_start" : atStop ? "at_stop" : showing ? "away" : null;
        state.set(status);
        runsSession.set(showing ? (long) tracker.session("runs") : null);
        crop.set(showing ? held : null);
        plot.set(start == null ? null : label(primary));
        distance.set(start == null ? null : Math.round(start.feet().distanceTo(p)));
        pinned.set(start == null ? null : book.pinned(primary));
        look.set(start == null ? null : start.look().map(l -> LookText.angle(l.yaw(), 1, true)
                + "° · " + LookText.angle(l.pitch(), 1, false) + "°").orElse(null));
        stopPlot.set(visible == null ? null : label(last));
        stopDistance.set(visible == null ? null : Math.round(visible.feet().distanceTo(p)));
        stopBlocks.set(visible == null ? null : visible.blocks());
        if (visible == null) stopAge.set(null);
        card.set(showing && settings.get(HUD) ? status : null);

        List<Vec3> starts = start == null ? List.of() : (settings.get(ALL_PLOTS) ? farms : List.of(primary))
                .stream().map(f -> book.start(f).feet()).filter(point -> point.distanceTo(p) > near)
                .sorted(Comparator.comparingDouble(p::distanceTo)).limit(6).toList();
        shapes.set(FarmStartCard.shapes(held, starts, visible == null ? null : visible.feet(),
                settings.get(BEAM)));
    }
}
