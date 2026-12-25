package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.TimiteSignals.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;

@RegisterFeature(id = "world.rift_timite", islands = {RiftTime.ISLAND, "the_rift"})
public final class RiftTimite implements Feature {
    private static final String PREFIX = "world.rift_timite.";
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> COUNTDOWN = Setting.toggle(PREFIX + "countdown", true);
    public static final Setting<String> TARGET = Setting.choice(PREFIX + "target", "auto", "auto", "timite", "obsolite");
    public static final Setting<Boolean> EXPIRY = Setting.toggle(PREFIX + "expiry", true);
    public static final Setting<Long> WARN = Setting.wholeNumber(PREFIX + "warn", 6, 1, 30);
    public static final Setting<Long> RANGE = Setting.wholeNumber(PREFIX + "range", 16, 6, 32);
    public static final Setting<Boolean> OWN_TOOL = Setting.toggle(PREFIX + "own_tool", true).more();
    public static final Setting<Boolean> HIGHLITE_LINE = Setting.toggle(PREFIX + "highlite_line", true);
    public static final Setting<String> FORGET = Setting.choice(PREFIX + "forget", "off", "off", "all").more();
    static final Setting<String> LEARNED = Setting.text(PREFIX + "learned", "");

    public static final ValueKey<Boolean> ACTIVE = ValueKey.of("world.timite_active", Boolean.class);
    public static final ValueKey<Long> YOUNGITE = ValueKey.of("world.timite_youngite", Long.class);
    public static final ValueKey<Long> TIMITE = ValueKey.of("world.timite_timite", Long.class);
    public static final ValueKey<Long> OBSOLITE = ValueKey.of("world.timite_obsolite", Long.class);
    public static final ValueKey<Long> MOTES = ValueKey.of("world.timite_motes", Long.class);
    public static final ValueKey<Long> MOTES_PER_HOUR = ValueKey.of("world.timite_motes_per_hour", Long.class);
    public static final ValueKey<Long> HIGHLITE = ValueKey.of("world.timite_highlite", Long.class);
    public static final ValueKey<Boolean> EVOLVING = ValueKey.of("world.timite_evolving", Boolean.class);
    public static final ValueKey<Long> EVOLVE_LEFT_TENTHS = ValueKey.of("world.timite_evolve_left_tenths", Long.class);
    public static final ValueKey<Boolean> AT_TARGET = ValueKey.of("world.timite_at_target", Boolean.class);
    public static final ValueKey<Long> EXPIRING = ValueKey.of("world.timite_expiring", Long.class);
    public static final ValueKey<Long> NEXT_EXPIRY = ValueKey.of("world.timite_next_expiry", Long.class);
    public static final ValueKey<Long> ORES_PER_HOUR = ValueKey.of("world.timite_ores_per_hour", Long.class);
    public static final ValueKey<Long> TIMITE_MS = ValueKey.of("world.timite_timite_ms", Long.class);
    public static final ValueKey<Long> OBSOLITE_MS = ValueKey.of("world.timite_obsolite_ms", Long.class);

    static final Id EVOLVED = Id.of("world.timite_evolved");
    static final Id MINED = Id.of("world.timite_mined");
    static final Id CRAFTABLE = Id.of("world.timite_highlite");

    /** As far as {@link VisibleBlocks#near} looks. */
    private static final int SIGHT = 8;

    private final TimiteOres ores = new TimiteOres();
    private FeatureContext context;
    private Settings settings;
    private Values values;
    private Tracker tracker;
    private Triggers triggers;
    private InstantSource time;
    private PlayerPosition player;
    private TimiteClock clock;
    private TimiteDisplay display;
    private Subscription watch, widget, task;
    private int period;
    private BlockMined broken;
    private boolean gun, tool, chrono;
    private long until, nextLook;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        context.own(tracker.onReset(() -> {
            if (watch == null) return;
            display.totals(tracker);
            update();
        }));
        triggers = context.service(Triggers.class);
        time = context.service(InstantSource.class);
        player = context.service(PlayerPosition.class);
        clock = TimiteClock.parse(settings.get(LEARNED));
        display = new TimiteDisplay(context, values);
        context.own((Subscription) this::close);
        for (var key : List.of(SkyblockValues.ISLAND, SkyblockValues.SERVER, SkyblockValues.PROFILE_ID))
            context.own(values.observe(key, ignored -> {
                chrono = false;
                travel();
            }));
        context.own(values.observe(SkyblockValues.AREA, ignored -> travel()));
        context.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> held()));
        for (var key : List.of(HUD, COUNTDOWN, TARGET, EXPIRY, WARN, RANGE, OWN_TOOL, FORGET))
            context.own(settings.onChange(key, ignored -> configure()));
        context.on(InventorySnapshot.class, snapshot -> {
            boolean next = TimiteSignals.chrono(snapshot);
            if (chrono != next) {
                chrono = next;
                update();
            }
        });
        context.on(BlockUsed.class, this::use);
        context.on(BlockChanged.class, this::change);
        context.on(BlockMined.class, event -> {
            if (watch != null && BLOCKS.contains(event.block())) broken = event;
        });
        context.on(ItemGained.class, this::gain);
        held();
        travel();
    }

    private void close() {
        if (watch != null) watch.close();
        if (widget != null) widget.close();
        if (task != null) task.close();
        watch = widget = task = null;
        period = 0;
        broken = null;
        until = nextLook = 0;
        ores.clear();
        clock.end();
    }

    private void travel() {
        if (watch != null) {
            close();
            display.clear();
        }
        if ("the_rift".equals(Islands.id(values.get(SkyblockValues.ISLAND).orElse("")))
                && inMountaintop(values.get(SkyblockValues.AREA).orElse(""))) {
            watch = context.service(BlockChanges.class).watch(BLOCKS);
            display.totals(tracker);
        }
        configure();
    }

    private void held() {
        String id = values.get(SkyblockValues.HELD_ITEM).map(SkyblockItem::id).orElse("");
        gun = TIME_GUN.equals(id);
        tool = gun || PICKAXES.containsKey(id);
        if (!gun) clock.end();
        update();
    }

    private void configure() {
        if (settings.get(FORGET).equals("all")) {
            clock.forget();
            settings.set(LEARNED, "");
            settings.set(FORGET, "off");
            return;
        }
        if (watch == null) return;
        if (settings.get(HUD) && widget == null) widget = context.service(Hud.class).add(display.widget());
        if (!settings.get(HUD) && widget != null) {
            widget.close();
            widget = null;
        }
        display.times(clock);
        update();
    }

    private void use(BlockUsed event) {
        if (watch == null || !gun) return;
        if (clock.use(event)) update();
    }

    private void change(BlockChanged event) {
        if (watch == null || !BLOCKS.contains(event.from()) && !BLOCKS.contains(event.to())) return;
        var evolution = clock.change(event);
        long age = ores.change(event, player.feet().orElse(null));
        if (age > 0) clock.expired(age);
        if (age >= 10000 && age <= 60000 || evolution != null && evolution.ms() >= 500 && evolution.ms() <= 6000) {
            String saved = clock.encode();
            if (!saved.equals(settings.get(LEARNED))) settings.set(LEARNED, saved);
            display.times(clock);
        }
        update();
        if (evolution != null) triggers.fire(EVOLVED, Map.of("to", evolution.to().counter,
                "ms", evolution.ms(), "learned", evolution.learned()));
    }

    private void gain(ItemGained item) {
        if (watch == null || !TimiteBook.accepts(broken, item, time.millis())) return;
        String counter = ORES.get(item.id()).counter;
        long before = TimiteBook.session(tracker).highlite();
        if (!tracker.count(counter, item.count())) return;
        double value = TimiteBook.value(item.count(), context.service(Prices.class).motesSell(item.id()),
                values.get(RiftMotes.BONUS).orElse(0.0));
        if (value > 0) tracker.count("motes", value);
        until = time.millis() + 120000;
        display.totals(tracker);
        update();
        long after = TimiteBook.session(tracker).highlite();
        triggers.fire(MINED, Map.of("ore", counter, "count", (long) item.count(), "session", (long) tracker.session(counter)));
        if (after > before) {
            triggers.fire(CRAFTABLE, Map.of("craftable", after));
            if (settings.get(HIGHLITE_LINE)) context.service(Alerts.class).line("Highlite craftable · " + after, 2);
        }
    }

    /** Ores that were aged before we came, by you or somebody else. Only what the player can see. */
    private void look(long now) {
        if (!tool || !settings.get(EXPIRY) || now < nextLook) return;
        nextLook = now + 1000;
        ores.seen(context.service(VisibleBlocks.class).near(AGED, SIGHT), now);
    }

    private void update() {
        if (watch == null) return;
        long now = time.millis();
        look(now);
        clock.tick(now);
        boolean visible = tool || now < until;
        var marks = ores.size() == 0 ? List.<TimiteOres.Warning>of() : ores.warnings(now, clock.expiry(),
                settings.get(EXPIRY) ? settings.get(WARN) : 0, player.feet().orElse(null), settings.get(RANGE),
                chrono || !settings.get(OWN_TOOL));
        display.update(visible, clock, TimiteClock.target(settings.get(TARGET), chrono), now,
                settings.get(COUNTDOWN), marks);
        int next = clock.position() != null ? 2 : ores.size() > 0 || tool && settings.get(EXPIRY) ? 20 : 0;
        if (next == period && (next != 0 || (task != null) == (visible && !tool))) return;
        if (task != null) task.close();
        period = next;
        task = null;
        if (next > 0) task = context.scheduler().every(next, this::update);
        else if (visible && !tool) {
            // No idle polling. Wake once at the end of the post-mining grace period.
            task = context.scheduler().after((int) Math.max(1, (until - now + 49) / 50), () -> {
                task = null;
                update();
            });
        }
    }
}
