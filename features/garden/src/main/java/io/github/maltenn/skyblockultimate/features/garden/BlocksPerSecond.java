package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import io.github.maltenn.skyblockultimate.api.world.BlockChanged;
import io.github.maltenn.skyblockultimate.api.world.BlockChanges;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** Local crop hits are independent of fortune and of HUD visibility. */
@RegisterFeature(id = "garden.bps", islands = {"garden"})
public final class BlocksPerSecond implements Feature {
    public static final ValueKey<Double> BPS = ValueKey.of("garden.bps", Double.class);
    public static final ValueKey<Double> RUN = ValueKey.of("garden.bps_run", Double.class);
    public static final ValueKey<Double> PEAK = ValueKey.of("garden.bps_peak", Double.class);
    public static final ValueKey<Long> CAP_PERCENT = ValueKey.of("garden.bps_cap_percent", Long.class);
    public static final ValueKey<Long> MISSED = ValueKey.of("garden.bps_missed", Long.class);
    public static final ValueKey<String> CROP = ValueKey.of("garden.bps_crop", String.class);
    public static final ValueKey<String> CROP_ICON = ValueKey.of("garden.bps_crop_icon", String.class);
    public static final ValueKey<Long> RUN_SECONDS = ValueKey.of("garden.bps_run_seconds", Long.class);
    public static final ValueKey<Long> BLOCKS_RUN = ValueKey.of("garden.blocks_run", Long.class);
    public static final ValueKey<Long> BLOCKS_SESSION = ValueKey.of("garden.blocks_session", Long.class);
    public static final ValueKey<Long> GHOSTS = ValueKey.of("garden.bps_ghosts", Long.class);
    public static final ValueKey<Double> DROPS = ValueKey.of("garden.drops_per_block", Double.class);
    public static final ValueKey<Double> BEST = ValueKey.of("garden.bps_best", Double.class);
    public static final ValueKey<String> BESTS = ValueKey.of("garden.bps_bests", String.class);
    public static final ValueKey<String> STATE = ValueKey.of("garden.bps_state", String.class);
    public static final ValueKey<String> NEW_BEST = ValueKey.of("garden.bps_new_best", String.class);

    public static final Setting<Long> WINDOW = Setting.wholeNumber("garden.bps.window", 5, 2, 15);
    public static final Setting<Long> RUN_GAP = Setting.wholeNumber("garden.bps.run_gap", 5, 2, 30);
    public static final Setting<Long> BEST_SECONDS = Setting.wholeNumber("garden.bps.best_seconds", 60, 10, 600);
    public static final Setting<Long> LOW_ALERT = Setting.wholeNumber("garden.bps.low_alert", 0, 0, 20);
    public static final Setting<Boolean> LOW_TITLE = Setting.toggle("garden.bps.low_title", false);

    private static final Map<String, String> ICONS = FarmingRate.TOOLS.values().stream()
            .collect(Collectors.toUnmodifiableMap(FarmingRate.Crop::name, FarmingRate.Crop::icon));
    private final Map<String, Double> records = new TreeMap<>();
    private static final String CACTUS = "minecraft:cactus";
    /** Skyblocker FarmingHud counts server cactus updates up to this far from the player. */
    private static final double CACTUS_REACH = 8;
    private BlockChanges changes;
    private PlayerPosition position;
    private Subscription cactus;
    private Values values;
    private Settings settings;
    private InstantSource clock;
    private Tracker tracker;
    private Alerts alerts;
    private Triggers triggers;
    private BreakMeter meter;
    private DropsPerBlock drops;
    private long accepted;
    private boolean finished, warned;
    private long positiveSince, lowSince, nextAlert, bestUntil;
    private String bestCrop;

    private static final class Output<T> {
        private final ValuePublisher<T> publisher;
        private T current;

        Output(FeatureContext context, ValueKey<T> key) {
            publisher = context.own(context.service(Values.class).publish(key));
        }

        void update(T next) {
            if (Objects.equals(current, next)) return;
            current = next;
            if (next == null) publisher.clear();
            else publisher.set(next);
        }
    }

    private Output<Double> bps;
    private Output<Double> run;
    private Output<Double> peak;
    private Output<Long> capPercent;
    private Output<Long> missed;
    private Output<String> crop;
    private Output<String> cropIcon;
    private Output<Long> runSeconds;
    private Output<Long> blocksRun;
    private Output<Long> blocksSession;
    private Output<Long> ghosts;
    private Output<Double> dropsValue;
    private Output<Double> best;
    private Output<String> bests;
    private Output<String> state;
    private Output<String> newBest;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        context.own(tracker.onReset(() -> blocksSession.update(0L)));
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        bps = new Output<>(context, BPS);
        run = new Output<>(context, RUN);
        peak = new Output<>(context, PEAK);
        capPercent = new Output<>(context, CAP_PERCENT);
        missed = new Output<>(context, MISSED);
        crop = new Output<>(context, CROP);
        cropIcon = new Output<>(context, CROP_ICON);
        runSeconds = new Output<>(context, RUN_SECONDS);
        blocksRun = new Output<>(context, BLOCKS_RUN);
        blocksSession = new Output<>(context, BLOCKS_SESSION);
        ghosts = new Output<>(context, GHOSTS);
        dropsValue = new Output<>(context, DROPS);
        best = new Output<>(context, BEST);
        bests = new Output<>(context, BESTS);
        state = new Output<>(context, STATE);
        newBest = new Output<>(context, NEW_BEST);
        changes = context.service(BlockChanges.class);
        position = context.service(PlayerPosition.class);
        context.own(this::stopCactus);
        warned = false;
        reset();
        hold(values.get(SkyblockValues.HELD_ITEM));
        context.own(values.observe(SkyblockValues.HELD_ITEM, this::hold));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> {
            warned = false;
            reset();
        }));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> reset()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> reset()));
        context.own(values.observe(FarmingRate.PER_SECOND_TENTHS, rate -> {
            if (rate.orElse(0L) <= 0) positiveSince = -1;
            else if (positiveSince < 0) positiveSince = clock.millis();
            refresh(clock.millis());
        }));
        context.on(BlockBroken.class, e -> CropBlocks.crop(e.block())
                .ifPresent(name -> hit(e.position(), e.atMillis(), resolve(name), false)));
        context.on(BlockChanged.class, this::cactusGone);
        context.scheduler().every(10, () -> {
            if (meter.runBlocks() > 0 || positiveSince >= 0 || newBest.current != null) refresh(clock.millis());
        });
        context.own(context.service(Hud.class).add(widget()));
    }

    private void reset() {
        meter = new BreakMeter();
        drops = new DropsPerBlock();
        accepted = nextAlert = bestUntil = 0;
        lowSince = -1;
        positiveSince = values.get(FarmingRate.PER_SECOND_TENTHS).orElse(0L) > 0 ? clock.millis() : -1;
        bestCrop = null;
        finished = false;
        records.clear();
        ICONS.keySet().forEach(this::load);
        load("Moonflower");
        publishRecords();
        refresh(clock.millis());
    }

    private void load(String name) {
        tracker.label("best_" + CropBlocks.key(name)).ifPresent(text -> {
            try {
                double value = Double.parseDouble(text);
                if (value > 0 && value <= BreakMeter.CAP) records.put(name, value);
            } catch (NumberFormatException ignored) {
                // A damaged label must not hide the other crops.
            }
        });
    }

    private void publishRecords() {
        bests.update(records.isEmpty() ? null : records.entrySet().stream()
                .map(e -> e.getKey() + ": " + speed(e.getValue())).collect(Collectors.joining("\n")));
    }

    private String resolve(String name) {
        return CropBlocks.resolve(name, values.get(FarmingRate.CROP).orElse(""));
    }

    private void hold(Optional<SkyblockItem> held) {
        var tool = held.flatMap(FarmingRate::crop);
        // Watching costs a lookup per changed block nearby, so only while the knife is out.
        boolean knife = tool.filter(t -> t.name().equals("Cactus")).isPresent();
        if (!knife) stopCactus();
        else if (cactus == null) cactus = changes.watch(Set.of(CACTUS));
        String key = held.flatMap(i -> i.number("farmed_cultivating")).isPresent()
                ? "farmed_cultivating" : FarmingRate.COUNTER;
        var counter = held.flatMap(i -> i.number(key));
        if (counter.isEmpty() || tool.isEmpty()) {
            drops = new DropsPerBlock();
        } else {
            var item = held.orElseThrow();
            String identity = item.uuid().orElse(item.id()) + ":" + key;
            drops.counter(identity, resolve(tool.get().name()), counter.get().longValue(), accepted);
        }
        publishDrops();
    }

    private void stopCactus() {
        if (cactus != null) cactus.close();
        cactus = null;
    }

    /**
     * The Cactus Knife breaks nothing on the client: the server replaces the block with air (Skyblocker
     * FarmingHud.java). Everything the player breaks on the client is air already and never comes here.
     */
    private void cactusGone(BlockChanged e) {
        if (cactus == null || !e.from().equals(CACTUS) || !e.to().equals("minecraft:air")) return;
        var feet = position.feet();
        if (feet.isEmpty() || feet.get().distanceTo(e.position()) > CACTUS_REACH) return;
        hit(e.position(), e.atMillis(), "Cactus", true);
    }

    private void publishDrops() {
        OptionalDouble ratio = drops.ratio();
        dropsValue.update(meter.runBlocks() > 0 && !finished && ratio.isPresent()
                ? Math.round(ratio.getAsDouble() * 100) / 100.0 : null);
    }

    private void hit(Vec3 p, long now, String name, boolean fromServer) {
        finishIfDue(now);
        if (finished) clearRun();
        if (meter.expired(now, 1000)) lowSince = -1;
        if (!meter.add(name, (long) p.x(), (long) p.y(), (long) p.z(), now, fromServer)) {
            ghosts.update(meter.ghosts());
            return;
        }
        if (positiveSince >= 0) positiveSince = now;
        accepted++;
        tracker.add("blocks", 1);
        drops.block(name);
        refresh(now);
    }

    private void clearRun() {
        meter.endRun();
        finished = false;
        lowSince = -1;
    }

    private void finishIfDue(long now) {
        if (finished || !meter.expired(now, settings.get(RUN_GAP) * 1000)) return;
        // Keep the deque for decay if the player chose a window longer than the gap.
        finished = true;
        drops = new DropsPerBlock();
        hold(values.get(SkyblockValues.HELD_ITEM));
        meter.snapshot().filter(r -> r.seconds() >= 10).ifPresent(r -> {
            triggers.fire(Id.of("garden.bps_run_end"), Map.of("crop", r.crop(), "blocks", r.blocks(),
                    "seconds", (long) r.seconds(), "bps", speed(r.bps()), "peak", speed(r.peak())));
            double previous = records.getOrDefault(r.crop(), 0.0);
            if (meter.overCap() || r.seconds() < settings.get(BEST_SECONDS) || r.purity() < .9
                    || r.bps() <= previous || r.bps() > BreakMeter.CAP) return;
            records.put(r.crop(), r.bps());
            tracker.setLabel("best_" + CropBlocks.key(r.crop()), Double.toString(r.bps()));
            publishRecords();
            bestCrop = r.crop();
            bestUntil = now + 10_000;
            triggers.fire(Id.of("garden.bps_best"), Map.of("crop", r.crop(), "bps", speed(r.bps()),
                    "previous", speed(previous)));
        });
    }

    private static double speed(double value) {
        return Math.round(Math.min(BreakMeter.CAP, value) * 10) / 10.0;
    }

    private void refresh(long now) {
        finishIfDue(now);
        long width = settings.get(WINDOW) * 1000;
        if (finished && meter.expired(now, width)) clearRun();
        String reported = values.get(FarmingRate.CROP).orElse("");
        boolean missing = positiveSince >= 0 && (now - positiveSince >= 10_000
                || (!changes.available() && reported.equals("Cactus") && meter.runBlocks() == 0));
        boolean live = !missing && meter.runBlocks() > 0;
        String name = live ? meter.runCrop() : null;
        boolean sustained = live && meter.runBps().isPresent();
        OptionalDouble current = meter.current(now, width);
        bps.update(live && current.isPresent() ? speed(current.getAsDouble()) : null);
        run.update(sustained ? speed(meter.runBps().orElseThrow()) : null);
        peak.update(live && meter.peak().isPresent() ? speed(meter.peak().orElseThrow()) : null);
        capPercent.update(sustained ? Math.round(meter.capPercent()) : null);
        missed.update(live ? meter.missed() : null);
        runSeconds.update(live ? (long) meter.runSeconds() : null);
        blocksRun.update(live ? meter.runBlocks() : null);
        blocksSession.update((long) tracker.session("blocks"));
        ghosts.update(meter.ghosts());
        crop.update(name);
        cropIcon.update(live ? ICONS.getOrDefault(name, "blue_orchid") : null);
        best.update(live && records.containsKey(name) ? speed(records.get(name)) : null);
        newBest.update(now < bestUntil ? bestCrop : null);
        if (live) publishDrops();
        else dropsValue.update(null);
        state.update(missing ? "no_signal" : !live || finished ? "idle" : meter.overCap() ? "suspect" : "ok");
        if (missing && !warned) {
            warned = true;
            triggers.fire(Id.of("garden.bps_no_signal"), Map.of("crop", reported));
        }
        checkLow(now);
    }

    private void checkLow(long now) {
        long threshold = settings.get(LOW_ALERT);
        if (threshold == 0 || bps.current == null || bps.current >= threshold || finished
                || meter.expired(now, 1000) || meter.overCap()) {
            lowSince = -1;
            return;
        }
        if (lowSince < 0) lowSince = now;
        if (meter.runSeconds() >= 10 && now - lowSince >= 3000 && now >= nextAlert) {
            nextAlert = now + 30_000;
            triggers.fire(Id.of("garden.bps_low"), Map.of("crop", meter.runCrop(),
                    "bps", bps.current, "threshold", threshold));
            if (settings.get(LOW_TITLE)) alerts.title("Slow: " + bps.current + " blocks per second", 1.5);
        }
    }

    static HudWidget widget() {
        return HudWidget.builder("garden.bps").hiddenByDefault().name("Blocks per second").settings("garden.bps")
                .placement(Placement.below(Id.of("garden.hud"), 4)).show(Show.WHEN_ACTIVE)
                .happening(v -> v.get(BPS).isPresent() || "no_signal".equals(v.get(STATE).orElse("")))
                .activity(BPS, BLOCKS_RUN, STATE).content(BlocksPerSecond::content)
                .preview(CROP, "Wheat").preview(CROP_ICON, "wheat").preview(BPS, 19.4)
                .preview(RUN, 19.1).preview(PEAK, 19.8).preview(CAP_PERCENT, 96L)
                .preview(MISSED, 38L).preview(RUN_SECONDS, 40L).preview(DROPS, 3.12)
                .preview(BEST, 19.6).preview(BLOCKS_RUN, 812L).build();
    }

    static Element content(ValueReader v) {
        String status = v.get(STATE).orElse("");
        if (status.equals("no_signal")) {
            boolean cactus = v.get(FarmingRate.CROP).orElse("").equals("Cactus");
            return Ui.card(Ui.header("Blocks per second"), Ui.hint(cactus ? "Cactus breaks not seen yet" : "Your block breaks are not seen"));
        }
        String winner = v.get(NEW_BEST).orElse("");
        if (v.get(BPS).isEmpty() && !status.equals("suspect")) {
            return winner.isEmpty() ? Element.EMPTY : Ui.card(Ui.header(winner), Ui.chip("New best", Tone.SUCCESS));
        }
        long percent = v.get(CAP_PERCENT).orElse(0L);
        Tone tone = percent >= 95 ? Tone.SUCCESS : percent >= 80 ? Tone.NEUTRAL : Tone.WARNING;
        var rows = new ArrayList<Element>();
        if (status.equals("suspect")) rows.add(Ui.chip("Blocks may count twice", Tone.WARNING));
        String name = v.get(CROP).orElse("Blocks per second");
        if (winner.equals(name)) rows.add(Ui.chip("New best", Tone.SUCCESS));
        if (v.get(CAP_PERCENT).isPresent()) rows.add(Ui.meter(percent / 100f, tone));
        v.get(RUN).ifPresent(rate -> rows.add(Ui.row("This run", rate + "/s" + v.get(PEAK)
                .map(p -> " · peak " + p + "/s").orElse(""))));
        v.get(MISSED).filter(n -> n > 0).ifPresent(n -> rows.add(Ui.row("Missed",
                n + " blocks in " + v.get(RUN_SECONDS).orElse(0L) + "s", Tone.WARNING)));
        v.get(DROPS).ifPresent(d -> rows.add(Ui.row("Drops per block", String.format(Locale.ROOT, "%.2f", d))));
        v.get(BEST).ifPresent(b -> rows.add(Ui.row("Best run", b + "/s")));
        return Ui.card(Ui.header(v.get(CROP_ICON).orElse("wheat"), name,
                Ui.value(v.get(BPS).map(b -> b + " blocks/s").orElse("No reading"), tone)), rows);
    }
}
