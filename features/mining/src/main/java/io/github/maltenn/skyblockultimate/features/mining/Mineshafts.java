package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.command.ShareOffers;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.GameContextChanged;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockMined;
import java.time.InstantSource;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Server-reported Glacite progress and the two windows for reaching a shaft. */
@RegisterFeature(id = "mining.mineshaft", islands = {MiningTab.DWARVEN_MINES, MiningTab.MINESHAFT})
public final class Mineshafts implements Feature {
    public static final ValueKey<Long> PITY = ValueKey.of("mining.mineshaft_pity", Long.class);
    public static final ValueKey<Long> PITY_MAX = ValueKey.of("mining.mineshaft_pity_max", Long.class);
    public static final ValueKey<Long> LEFT = ValueKey.of("mining.mineshaft_pity_left", Long.class);
    public static final ValueKey<Double> PITY_PERCENT = ValueKey.of("mining.mineshaft_pity_percent", Double.class);
    public static final ValueKey<Double> CHANCE = ValueKey.of("mining.mineshaft_chance", Double.class);
    public static final ValueKey<Boolean> PARTIAL = ValueKey.of("mining.mineshaft_chance_partial", Boolean.class);
    public static final ValueKey<Double> RATE = ValueKey.of("mining.mineshaft_pity_per_minute", Double.class);
    public static final ValueKey<Long> ETA = ValueKey.of("mining.mineshaft_pity_eta", Long.class);
    public static final ValueKey<String> STATE = ValueKey.of("mining.mineshaft_pity_state", String.class);
    public static final ValueKey<String> DIRECTION = ValueKey.of("mining.mineshaft_pity_direction", String.class);
    public static final ValueKey<String> BLOCKS = ValueKey.of("mining.mineshaft_blocks_left", String.class);
    public static final ValueKey<Long> PORTAL = ValueKey.of("mining.mineshaft_portal_seconds", Long.class);
    public static final ValueKey<Long> SESSION = ValueKey.of("mining.mineshafts_session", Long.class);
    public static final ValueKey<Long> TOTAL = ValueKey.of("mining.mineshafts_total", Long.class);
    public static final ValueKey<Long> AVERAGE = ValueKey.of("mining.mineshaft_average_at_spawn", Long.class);
    public static final ValueKey<Long> SINCE = ValueKey.of("mining.mineshaft_since_last", Long.class);
    public static final ValueKey<Long> CAVE_IN = ValueKey.of("mining.mineshaft_cave_in", Long.class);
    public static final ValueKey<Long> ELAPSED = ValueKey.of("mining.mineshaft_elapsed", Long.class);
    public static final ValueKey<Long> TIME_LEFT = ValueKey.of("mining.mineshaft_time_left", Long.class);
    public static final ValueKey<Long> BREAKS = ValueKey.of("mining.mineshaft_breaks_seen", Long.class);
    public static final ValueKey<Long> AGE = ValueKey.of("mining.mineshaft_pity_age", Long.class);
    public static final ValueKey<Boolean> VISION = ValueKey.of("mining.mineshaft_tunnel_vision", Boolean.class);
    public static final ValueKey<Boolean> SHOW = ValueKey.of("mining.mineshaft_show_pity", Boolean.class);
    public static final ValueKey<Long> WARN = ValueKey.of("mining.mineshaft_warn_seconds", Long.class);

    public static final ValueKey<String> KIND = ValueKey.of("mining.mineshaft_kind", String.class);
    public static final ValueKey<Long> KIND_SINCE = ValueKey.of("mining.mineshaft_kind_since", Long.class);

    public static final Setting<String> KIND_ALERT = Setting.text("mining.mineshaft.kind_alert", "");
    /** Offers the kind to the Share key while friends can still come in. Nothing is sent without its press. */
    public static final Setting<Boolean> KIND_SHARE = Setting.toggle("mining.mineshaft.kind_share", true);
    public static final Setting<Boolean> ENABLE_PITY = Setting.toggle("mining.mineshaft.pity", true);
    public static final Setting<Boolean> PITY_ALERT = Setting.toggle("mining.mineshaft.pity_alert", true);
    public static final Setting<String> PITY_STEPS = Setting.text("mining.mineshaft.pity_steps", "90");
    public static final Setting<String> MODE = Setting.choice("mining.mineshaft.direction", "auto", "auto", "progress", "remaining").more();
    public static final Setting<String> WEIGHTS = Setting.text("mining.mineshaft.weights", PityModel.DEFAULTS);
    public static final Setting<Long> STALE_MINUTES = Setting.wholeNumber("mining.mineshaft.stale_minutes", 30, 1, 1440);
    public static final Setting<Long> PORTAL_SECONDS = Setting.wholeNumber("mining.mineshaft.portal_seconds", 30, 10, 120);
    public static final Setting<Boolean> PORTAL_ALERT = Setting.toggle("mining.mineshaft.portal_alert", false);
    public static final Setting<Boolean> ENABLE_CAVE_IN = Setting.toggle("mining.mineshaft.cave_in", true);
    public static final Setting<Long> CAVE_IN_SECONDS = Setting.wholeNumber("mining.mineshaft.cave_in_seconds", 60, 10, 300)
            .onlyIf(ENABLE_CAVE_IN);
    public static final Setting<Long> CAVE_IN_WARN = Setting.wholeNumber("mining.mineshaft.cave_in_warn", 15, 0, 55).onlyIf(ENABLE_CAVE_IN);
    public static final Setting<Boolean> CAVE_IN_ALERT = Setting.toggle("mining.mineshaft.cave_in_alert", false).onlyIf(ENABLE_CAVE_IN);
    public static final Setting<Boolean> CAVE_IN_CHAT = Setting.toggle("mining.mineshaft.cave_in_chat", false).more().onlyIf(ENABLE_CAVE_IN);
    public static final Setting<Boolean> COUNT_BREAKS = Setting.toggle("mining.mineshaft.count_breaks", false).more();

    private ValuePublisher<Long> pity;
    private ValuePublisher<Long> pityMax;
    private ValuePublisher<Long> left;
    private ValuePublisher<Double> pityPercent;
    private ValuePublisher<Double> chance;
    private ValuePublisher<Boolean> partial;
    private ValuePublisher<Double> rate;
    private ValuePublisher<Long> eta;
    private ValuePublisher<String> state;
    private ValuePublisher<String> direction;
    private ValuePublisher<String> blocks;
    private ValuePublisher<Long> portal;
    private ValuePublisher<Long> session;
    private ValuePublisher<Long> total;
    private ValuePublisher<Long> average;
    private ValuePublisher<Long> since;
    private ValuePublisher<Long> caveIn;
    private ValuePublisher<Long> elapsed;
    private ValuePublisher<Long> timeLeft;
    private ValuePublisher<Long> breaks;
    private ValuePublisher<Long> age;
    private ValuePublisher<Boolean> vision;
    private ValuePublisher<Boolean> show;
    private ValuePublisher<Long> warn;

    private ValuePublisher<String> kind;
    private ValuePublisher<Long> kindSince;
    private ShaftLog log;
    private ShareOffers.Handle offers;
    /** The kind this shaft was counted as, or null. */
    private ShaftKind here;
    private String corpses = "";
    private long offerEnd;
    /** Whether this is a shaft the player was already in before a relog. */
    private boolean again;
    private boolean profileWaited;
    private InstantSource clock;
    private Tracker tracker;
    private Triggers triggers;
    private Alerts alerts;
    private Values values;
    private Settings settings;
    private final PityModel model = new PityModel();
    private Map<String, Long> displayedBlocks;
    private String lastArea;
    private Pattern glacitePattern, campPattern;
    private boolean glacite, camp;
    private CaveIn cave;
    private String island = "";
    private String server = "";
    private long portalEnd;
    private boolean closing;
    private long visionEnd;
    private boolean widget;
    private long missingSince = -1;
    private long highest;
    private long lastSpawn;
    private long seen;
    private long[] steps;

    @Override
    public void activate(FeatureContext context) {
        clock = context.service(InstantSource.class);
        values = context.service(Values.class);
        tracker = context.service(Trackers.class).tracker(Id.of("mining_mineshaft"));
        context.own(tracker.onReset(this::stats));
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        settings = context.service(Settings.class);
        pity = context.own(values.publish(PITY));
        pityMax = context.own(values.publish(PITY_MAX));
        left = context.own(values.publish(LEFT));
        pityPercent = context.own(values.publish(PITY_PERCENT));
        chance = context.own(values.publish(CHANCE));
        partial = context.own(values.publish(PARTIAL));
        rate = context.own(values.publish(RATE));
        eta = context.own(values.publish(ETA));
        state = context.own(values.publish(STATE));
        direction = context.own(values.publish(DIRECTION));
        blocks = context.own(values.publish(BLOCKS));
        portal = context.own(values.publish(PORTAL));
        session = context.own(values.publish(SESSION));
        total = context.own(values.publish(TOTAL));
        average = context.own(values.publish(AVERAGE));
        since = context.own(values.publish(SINCE));
        caveIn = context.own(values.publish(CAVE_IN));
        elapsed = context.own(values.publish(ELAPSED));
        timeLeft = context.own(values.publish(TIME_LEFT));
        breaks = context.own(values.publish(BREAKS));
        age = context.own(values.publish(AGE));
        vision = context.own(values.publish(VISION));
        show = context.own(values.publish(SHOW));
        warn = context.own(values.publish(WARN));

        kind = context.own(values.publish(KIND));
        kindSince = context.own(values.publish(KIND_SINCE));
        log = new ShaftLog(tracker, clock);
        here = null;
        corpses = "";
        offerEnd = 0;
        again = profileWaited = false;
        settings.get(KIND_ALERT);
        offers = context.own(context.service(ShareOffers.class).open(context.featureId(), ignored -> { }));
        context.own(settings.onChange(KIND_SHARE, ignored -> share()));
        MiningTab.watch(context, "Frozen Corpses", tab -> {
            corpses = corpses(tab.map(TabWidget::lines).orElse(List.of()));
            share();
        });
        context.own(context.service(ModCommands.class).add(context.featureId(), "shafts", log));

        configure();
        context.own(settings.onChange(WEIGHTS, ignored -> configure()));
        context.own(settings.onChange(PITY_STEPS, ignored -> configure()));
        context.own(settings.onChange(MODE, ignored -> configure()));
        island = values.get(SkyblockValues.ISLAND).orElse("");
        server = values.get(SkyblockValues.SERVER).orElse("");
        reload();
        enter();
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            reload();
            // The widget came before the id and does not repeat itself.
            if (id.isPresent()) context.service(SkyblockState.class).tabList().widget("Pity").ifPresent(w -> read(w.lines()));
            kind();
            update();
        }));
        context.own(values.observe(SkyblockValues.MINESHAFT_LAYOUT, next -> {
            if (next.isEmpty()) forgetKind();
            else kind();
        }));
        // The counts belong to a profile, which a warp hides for a moment.
        context.scheduler().after(100, () -> {
            profileWaited = true;
            kind();
        });
        // ISLAND changes before scoped features are torn down, including a warp to the hub.
        context.own(values.observe(SkyblockValues.ISLAND, next -> {
            leave();
            island = next.orElse("");
            server = "";
            cave = null;
            forgetKind();
            resetLocation();
        }));
        context.on(GameContextChanged.class, event -> enter());
        context.own(values.observe(SkyblockValues.SERVER, next -> next.ifPresent(id -> {
            if (!server.isEmpty() && !server.equals(id)) {
                leave();
                cave = null;
                forgetKind();
                resetLocation();
                enter();
            }
            server = id;
        })));
        context.own(values.observe(SkyblockValues.AREA, ignored -> update()));
        context.own(values.observe(Cold.LEFT, ignored -> update()));
        context.own(values.observe(Hotm.TREE, ignored -> update()));
        context.own(triggers.listen(Id.of("mining.mineshaft_reset"), ignored -> tracker.resetSession()));
        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), MiningEvents.MINESHAFT_PORTAL, ignored -> spawn()));
        context.own(chat.on(context.featureId(), PickaxeAbility.USED, match -> {
            visionEnd = "Tunnel Vision".equals(match.group("ability")) ? clock.millis() + 30_000 : 0;
            update();
        }));
        context.on(BlockMined.class, ignored -> {
            if (settings.get(COUNT_BREAKS) && MiningTab.DWARVEN_MINES.equals(island)) {
                readArea();
                if (glacite) breaks.set(++seen);
            }
        });
        MiningTab.watch(context, "Pity", tab -> {
            widget = tab.isPresent();
            tab.ifPresent(w -> read(w.lines()));
            update();
        });
        var pityMenu = new LineMatcher(MiningPatterns.PITY_MENU);
        context.on(MenuChanged.class, e -> e.menu()
                .filter(menu -> pityMenu.matches(menu.title()))
                .ifPresent(menu -> read(menu.items().stream().flatMap(item -> item.lore().stream()).toList())));
        context.scheduler().every(20, this::update);
    }

    /** The sidebar names the shaft a moment after arrival. The value ends with its server. */
    private void kind() {
        var code = values.get(SkyblockValues.MINESHAFT_LAYOUT);
        if (here != null || cave == null || code.isEmpty()) return;
        if (!profileWaited && values.get(SkyblockValues.PROFILE_ID).isEmpty()) return;
        here = ShaftKind.of(code.get());
        var visit = log.enter(here, values.get(SkyblockValues.SERVER).orElse(""));
        again = !visit.fresh();
        String name = here.name();
        kind.set(name);
        if (visit.since() >= 0) kindSince.set(visit.since());
        else kindSince.clear();
        if (!visit.fresh()) return;
        triggers.fire(Id.of("mining.mineshaft_entered"), Map.of("kind", name, "since", visit.since(),
                "seconds", visit.seconds()));
        boolean wanted = Arrays.stream(settings.get(KIND_ALERT).split(",")).map(String::strip)
                .anyMatch(word -> !word.isEmpty() && name.regionMatches(true, 0, word, 0, word.length()));
        if (wanted) {
            alerts.notice("minecraft:minecart", name + " shaft", 3);
            alerts.sound(Alerts.Sound.RARE);
        }
        offerEnd = clock.millis() + settings.get(CAVE_IN_SECONDS) * 1000;
        share();
    }

    /** One line for the party on the Share key, for as long as a friend can still warp in. */
    private void share() {
        long left = offerEnd - clock.millis();
        if (here == null || left < 1000 || !settings.get(KIND_SHARE)) {
            offers.clear();
            return;
        }
        offers.set(new ShareOffers.Offer("kind " + here.code(), "Mineshaft", ShareOffers.Channel.PARTY,
                here.name() + " mineshaft" + (corpses.isEmpty() ? "" : ", corpses: " + corpses), left, true));
    }

    private static String corpses(List<String> lines) {
        var count = new EnumMap<CorpseType, Integer>(CorpseType.class);
        for (String line : lines) {
            var match = ShaftMarkPatterns.STATUS.compiled().matcher(line);
            if (match.matches()) CorpseType.of(match.group("type")).ifPresent(type -> count.merge(type, 1, Integer::sum));
        }
        return count.entrySet().stream().map(e -> e.getValue() + " " + e.getKey().label()).collect(Collectors.joining(", "));
    }

    private void forgetKind() {
        here = null;
        offerEnd = 0;
        offers.clear();
        kind.clear();
        kindSince.clear();
    }

    private void configure() {
        model.direction(settings.get(MODE));
        model.weights(PityModel.parseWeights(settings.get(WEIGHTS)));
        steps = Arrays.stream(settings.get(PITY_STEPS).split(",")).map(String::strip)
                .filter(s -> s.matches("[1-9]\\d?|100")).mapToLong(Long::parseLong).distinct().sorted().toArray();
        if (steps.length == 0) steps = new long[] {50, 75, 90};
    }

    private long label(String key) {
        try {
            return Long.parseLong(tracker.label(key).orElse("0"));
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private void reload() {
        long maximum = Math.max(0, label("max"));
        model.restore(Math.clamp(label("progress"), 0L, maximum), maximum, label("read_at"),
                tracker.label("direction").orElse("unknown"));
        highest = (long) model.snapshot(clock.millis()).percent();
        lastSpawn = label("last_spawn");
        stats();
        resetLocation();
    }

    private void resetLocation() {
        model.resetWindow();
        missingSince = -1;
        portalEnd = visionEnd = seen = 0;
        update();
    }

    private void enter() {
        if (MiningTab.MINESHAFT.equals(island) && cave == null) {
            cave = new CaveIn();
            again = false; // Kept until leave() has counted, which can be after the kind ended.
            cave.entered(clock.millis());
            kind();
            update();
        }
    }

    private void stats() {
        session.set(Math.round(tracker.session("mineshafts")));
        total.set(Math.round(tracker.total("mineshafts")));
        double count = tracker.total("spawns_with_progress");
        if (count > 0) average.set(Math.round(tracker.total("progress_at_spawn") / count));
        else average.clear();
    }

    private void save(PityModel.Snapshot s) {
        tracker.setLabel("progress", Long.toString(s.progress()));
        tracker.setLabel("max", Long.toString(s.max()));
        tracker.setLabel("direction", model.learned());
        tracker.setLabel("read_at", Long.toString(model.readAt()));
    }

    private void read(List<String> lines) {
        for (String line : lines) {
            var reading = PityLine.parse(line);
            if (reading.isEmpty()) continue;
            long now = clock.millis();
            model.reading(reading.get(), now);
            var s = model.snapshot(now);
            save(s);
            update();
            // Lower than before: a mineshaft was found while the mod did not look.
            highest = Math.min(highest, (long) s.percent());
            long crossed = 0;
            for (long step : steps) {
                if (highest < step && s.percent() >= step) crossed = step;
            }
            if (crossed > 0) {
                highest = crossed;
                triggers.fire(PITY.id(), Map.of("progress", s.progress(), "max", s.max(), "percent", s.percent()));
                if (settings.get(PITY_ALERT)) {
                    alerts.notice("minecraft:minecart", "Shaft pity " + crossed + "%", 1.5);
                    alerts.sound(Alerts.Sound.PING);
                }
            }
            return;
        }
    }

    private void spawn() {
        if (!MiningTab.DWARVEN_MINES.equals(island)) return;
        lastSpawn = clock.millis();
        var progress = model.spawned(lastSpawn);
        highest = 0;
        save(model.snapshot(lastSpawn));
        tracker.setLabel("last_spawn", Long.toString(lastSpawn));
        tracker.add("mineshafts", 1);
        progress.ifPresent(n -> {
            tracker.add("progress_at_spawn", n);
            tracker.add("spawns_with_progress", 1);
        });
        stats();
        portalEnd = lastSpawn + settings.get(PORTAL_SECONDS) * 1000;
        closing = false;
        update();
        triggers.fire(Id.of("mining.mineshaft_spawned"), Map.of("progress", progress.orElse(0),
                "known", progress.isPresent(), "session", Math.round(tracker.session("mineshafts")),
                "total", Math.round(tracker.total("mineshafts"))));
    }

    private void readArea() {
        String area = values.get(SkyblockValues.AREA).orElse("");
        var tunnels = MiningPatterns.GLACITE.compiled();
        var base = MiningPatterns.CAMP.compiled();
        if (area.equals(lastArea) && tunnels == glacitePattern && base == campPattern) return;
        lastArea = area;
        glacitePattern = tunnels;
        campPattern = base;
        glacite = tunnels.matcher(area).matches();
        camp = base.matcher(area).matches();
    }

    private int rank(String name) {
        return values.get(Hotm.TREE).map(tree -> tree.perks().get(HotmCosts.key(name)))
                .map(HotmPerk::level).orElse(-1);
    }

    private void update() {
        long now = clock.millis();
        if (lastSpawn > 0) since.set(Math.max(0, now - lastSpawn) / 1000);
        else since.clear();
        if (settings.get(COUNT_BREAKS)) breaks.set(seen);
        else breaks.clear();
        if (portalEnd > now) {
            long seconds = Math.ceilDiv(portalEnd - now, 1000);
            portal.set(seconds);
            if (!closing && seconds <= 10) {
                closing = true;
                triggers.fire(Id.of("mining.mineshaft_portal_closing"), Map.of("seconds", seconds));
                if (settings.get(PORTAL_ALERT)) alerts.sound(Alerts.Sound.PING);
            }
        } else portal.clear();

        if (cave != null && settings.get(ENABLE_CAVE_IN)) {
            entrance(now);
        } else {
            caveIn.clear();
            elapsed.clear();
            timeLeft.clear();
        }
        readArea();
        boolean mines = MiningTab.DWARVEN_MINES.equals(island);
        boolean tunnels = mines && (glacite || camp);
        show.set(settings.get(ENABLE_PITY) && mines && (tunnels || lastArea.isEmpty()));
        if (!tunnels || widget) missingSince = -1;
        else if (missingSince < 0) missingSince = now;

        model.staleMinutes(settings.get(STALE_MINUTES));
        model.surveyor(rank("Surveyor"));
        model.core(rank(HotmCosts.CORE));
        model.tunnelVision(now < visionEnd);
        var s = model.snapshot(now);
        boolean missing = missingSince >= 0 && now - missingSince >= 10_000;
        state.set(missing ? "no_widget" : s.stale() ? "stale" : "live");
        direction.set(s.direction());
        partial.set(s.partial());
        vision.set(s.tunnelVision());
        if (s.max() == 0) {
            pity.clear();
            pityMax.clear();
            pityPercent.clear();
            left.clear();
            rate.clear();
            chance.clear();
            eta.clear();
            age.clear();
            blocks.clear();
            displayedBlocks = null;
            return;
        }
        pity.set(s.progress());
        pityMax.set(s.max());
        pityPercent.set(s.percent());
        left.set(s.remaining());
        chance.set(s.chancePerBlock());
        rate.set(s.perMinute());
        s.etaSeconds().ifPresentOrElse(eta::set, eta::clear);
        if (s.stale()) age.set(Math.max(0, now - model.readAt()) / 1000);
        else age.clear();
        // PityModel publishes a new ordered map only when the estimates can change.
        if (displayedBlocks != s.blocksLeft()) {
            displayedBlocks = s.blocksLeft();
            blocks.set(displayedBlocks.entrySet().stream().map(e -> e.getKey() + ": " + e.getValue())
                    .collect(Collectors.joining("\n")));
        }
    }

    private void entrance(long now) {
        long threshold = settings.get(CAVE_IN_WARN);
        warn.set(threshold);
        cave.configure(settings.get(CAVE_IN_SECONDS), threshold);
        var tick = cave.tick(now);
        caveIn.set(tick.left());
        elapsed.set(tick.elapsed());
        values.get(Cold.LEFT).ifPresentOrElse(timeLeft::set, timeLeft::clear);
        if (tick.warn() || tick.closed()) {
            triggers.fire(CAVE_IN.id(), Map.of("state", tick.warn() ? "warn" : "closed", "seconds", tick.left()));
            if (tick.warn() && settings.get(CAVE_IN_ALERT)) {
                alerts.title("Entrance closes in " + tick.left() + "s", 1.5);
                alerts.sound(Alerts.Sound.WARNING);
            }
            if (tick.closed() && settings.get(CAVE_IN_CHAT)) alerts.chat("Mineshaft entrance closed");
        }
    }

    private void leave() {
        if (cave == null) return;
        long seconds = cave.tick(clock.millis()).elapsed();
        tracker.add("mineshaft_seconds", seconds);
        if (!again) tracker.add("mineshafts_entered", 1);
        triggers.fire(Id.of("mining.mineshaft_left"), Map.of("seconds", seconds));
    }
}
