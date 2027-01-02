package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.combat.MinibossClock.Change;
import io.github.maltenn.skyblockultimate.features.combat.MinibossClock.Source;
import io.github.maltenn.skyblockultimate.features.combat.MinibossClock.State;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;

@RegisterFeature(id = "combat.crimson_minibosses", islands = {"crimson_isle"})
public final class CrimsonMinibosses implements Feature {
    private static final String ID = "combat.crimson_minibosses";
    private static final String PREFIX = "crimson_miniboss.";
    private static final List<CrimsonBoss> BOSSES = List.of(CrimsonBoss.values());
    public static final Setting<Boolean> TITLE = Setting.toggle(ID + ".title", false)
            .onlyIf("combat.crimson_minibosses.alert_scope", "all", "zone");
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", false)
            .onlyIf("combat.crimson_minibosses.alert_scope", "all", "zone");
    public static final Setting<Boolean> CHAT = Setting.toggle(ID + ".chat", false).more()
            .onlyIf("combat.crimson_minibosses.alert_scope", "all", "zone");
    public static final Setting<Long> REMIND = Setting.wholeNumber(ID + ".remind_seconds", 15, 0, 120);
    public static final Setting<String> SCOPE = Setting.choice(ID + ".alert_scope", "zone", "all", "zone", "off");
    // Unverified fallback. Wiki pages disagree even for the same boss.
    private static final long USUAL_SECONDS = 120;
    /** The wiki: he "spawns around 5 minutes after being defeated", the other four after two (read 2026-12-28). */
    static final long BLADESOUL_SECONDS = 300;
    public static final Setting<Long> RESPAWN = Setting.wholeNumber(ID + ".respawn_seconds", USUAL_SECONDS, 30, 900);
    public static final Setting<Boolean> LEARN = Setting.toggle(ID + ".learn", true).more();
    public static final Setting<Long> FORGET = Setting.wholeNumber(ID + ".forget_minutes", 15, 1, 60);
    public static final Setting<Boolean> SHOW_UNKNOWN = Setting.toggle(ID + ".show_unknown", true).more();
    public static final Setting<Boolean> BLADESOUL = CrimsonBoss.BLADESOUL.toggle;
    public static final Setting<Boolean> ASHFANG = CrimsonBoss.ASHFANG.toggle;
    public static final Setting<Boolean> MAGE_OUTLAW = CrimsonBoss.MAGE_OUTLAW.toggle;
    public static final Setting<Boolean> BARBARIAN_DUKE_X = CrimsonBoss.BARBARIAN_DUKE_X.toggle;
    public static final Setting<Boolean> MAGMA_BOSS = CrimsonBoss.MAGMA_BOSS.toggle;

    private final List<Consumer<Instant>> publishers = new ArrayList<>();
    private final Map<CrimsonBoss, Vec3> spots = new EnumMap<>(CrimsonBoss.class);
    private final Set<CrimsonBoss> displaced = EnumSet.noneOf(CrimsonBoss.class);
    private final Set<CrimsonBoss> seen = EnumSet.noneOf(CrimsonBoss.class);
    private InstantSource time;
    private Values values;
    private Settings settings;
    private Triggers triggers;
    private Alerts alerts;
    private Tracker tracker;
    private Mobs mobs;
    private PlayerPosition player;
    private Subscription need;
    private RespawnBook book;
    private MinibossClock clock;
    private CrimsonBoss zone;

    @Override
    public void activate(FeatureContext context) {
        time = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        mobs = context.service(Mobs.class);
        player = context.service(PlayerPosition.class);
        context.own(this::release);
        context.own(() -> tracker.setLabel("timers", clock.save(time.instant())));
        registerValues(context);
        load();
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(ignored -> load())));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> travel()));
        for (var key : List.of(SkyblockValues.ISLAND, SkyblockValues.AREA)) {
            context.own(values.observe(key, ignored -> refresh()));
        }
        for (var setting : List.of(REMIND, SCOPE, RESPAWN, LEARN, FORGET, SHOW_UNKNOWN)) {
            context.own(settings.onChange(setting, ignored -> configure()));
        }
        for (var boss : BOSSES) context.own(settings.onChange(boss.toggle, ignored -> configure()));
        listen(context, CrimsonPatterns.DOWN);
        listen(context, CrimsonPatterns.SPAWNING);
        context.on(MobDied.class, death -> {
            if (onIsland()) CrimsonBoss.byName(death.name()).ifPresent(boss -> signal(boss, Source.DEATH_SEEN));
        });
        context.on(MobsUpdated.class, ignored -> scan());
        context.scheduler().every(20, () -> {
            Instant now = time.instant();
            demand(player.feet().orElse(null));
            var changes = clock.tick(now, settings.get(REMIND));
            publish(now);
            for (var change : changes) fire(change, clock.next(now));
        });
        hud(context);
    }

    private void load() {
        spots.clear();
        book = new RespawnBook(settings.get(RESPAWN));
        for (var boss : BOSSES) {
            tracker.label("respawn." + boss.id()).ifPresent(text -> book.decode(boss, text));
            boss.seed().ifPresentOrElse(point -> spots.put(boss, point),
                    () -> tracker.label("spot." + boss.id()).ifPresent(text -> readSpot(boss, text)));
        }
        clock = new MinibossClock(book);
        configureClock();
        tracker.label("timers").ifPresent(text -> clock.restore(text, time.instant()));
        travel();
    }

    private void configureClock() {
        book.configure(settings.get(RESPAWN), settings.get(LEARN));
        // A time the player chose counts for all five.
        book.start(CrimsonBoss.BLADESOUL, settings.get(RESPAWN) == USUAL_SECONDS ? BLADESOUL_SECONDS : 0);
        var enabled = EnumSet.noneOf(CrimsonBoss.class);
        for (var boss : BOSSES) if (settings.get(boss.toggle)) enabled.add(boss);
        clock.configure(settings.get(FORGET), enabled, time.instant());
    }

    private void configure() {
        configureClock();
        clock.recalculate(time.instant());
        publish(time.instant());
    }

    private void travel() {
        displaced.clear();
        clock.server(values.get(SkyblockValues.SERVER).orElse(""), time.instant());
        refresh();
    }

    private boolean onIsland() {
        return "crimson_isle".equals(values.get(SkyblockValues.ISLAND).orElse(""));
    }

    private void refresh() {
        String area = values.get(SkyblockValues.AREA).orElse("");
        zone = BOSSES.stream().filter(b -> b.zone().equals(area)).findFirst().orElse(null);
        demand(player.feet().orElse(null));
        publish(time.instant());
    }

    private void release() {
        if (need != null) need.close();
        need = null;
    }

    private boolean near(Vec3 feet, Vec3 spot) {
        return feet != null && spot != null && feet.distanceTo(spot) <= MinibossClock.SIGHT_BLOCKS;
    }

    private void demand(Vec3 feet) {
        if (onIsland() && (zone != null || spots.values().stream().anyMatch(spot -> near(feet, spot)))) {
            if (need == null) need = mobs.need();
        } else if (need != null) {
            release();
            for (var boss : BOSSES) clock.absent(boss, false, time.instant());
        }
    }

    private void readSpot(CrimsonBoss boss, String text) {
        String[] parts = text.split(",", -1);
        if (parts.length != 3) return;
        try {
            spots.put(boss, new Vec3(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]),
                    Integer.parseInt(parts[2])));
        } catch (NumberFormatException ignored) {
            // A future sighting can repair the label.
        }
    }

    private void locate(CrimsonBoss boss, Vec3 point) {
        if (boss.seed().isPresent()) return;
        var previous = spots.get(boss);
        if (previous != null) {
            if (previous.distanceTo(point) <= 16) {
                displaced.remove(boss);
                return;
            }
            if (displaced.add(boss)) return;
            displaced.remove(boss);
        }
        long x = Math.round(point.x()), y = Math.round(point.y()), z = Math.round(point.z());
        spots.put(boss, new Vec3(x, y, z));
        tracker.setLabel("spot." + boss.id(), x + "," + y + "," + z);
    }

    private void scan() {
        if (!onIsland()) return;
        Vec3 feet = mobs.player().orElseGet(() -> player.feet().orElse(null));
        demand(feet);
        if (need == null) return;
        Instant now = time.instant();
        seen.clear();
        for (var mob : mobs.nearby()) {
            var boss = CrimsonBoss.byName(mob.name()).orElse(null);
            if (boss == null || mobs.leftOver(mob) || !seen.add(boss)) continue;
            locate(boss, mob.position());
            var previous = clock.reading(boss, now);
            var next = previous.state() == State.ALIVE ? null : clock.next(now);
            var change = clock.sighted(boss, now);
            if (previous.state() != State.ALIVE) publish(now);
            if (change != null) fire(change, next);
        }
        boolean inferred = false;
        for (var boss : BOSSES) {
            if (!seen.contains(boss)) inferred |= clock.absent(boss, near(feet, spots.get(boss)), now);
        }
        if (inferred) publish(now);
    }

    private void listen(FeatureContext context, TextPattern pattern) {
        context.own(context.service(ChatPatterns.class).on(context.featureId(), pattern, match -> {
            if (onIsland()) CrimsonBoss.byName(match.group("name")).ifPresent(boss ->
                    signal(boss, pattern == CrimsonPatterns.DOWN ? Source.KILL_LINE : Source.WARNING));
        }));
    }

    private void signal(CrimsonBoss boss, Source source) {
        Instant now = time.instant();
        Change change;
        if (source == Source.WARNING) {
            String before = book.encode(boss);
            change = clock.warning(boss, now);
            String after = book.encode(boss);
            if (!before.equals(after)) tracker.setLabel("respawn." + boss.id(), after);
        } else {
            change = clock.kill(boss, source, now);
        }
        if (change == null) return;
        publish(now);
        fire(change, clock.next(now));
    }

    private void fire(Change change, CrimsonBoss next) {
        var boss = change.boss();
        String name = boss.displayName();
        Map<String, Object> fields = switch (change.edge()) {
            case KILLED -> Map.of("boss", name, "seconds_alive", change.seconds(), "respawn_min", book.min(boss),
                    "respawn_max", book.max(boss), "learned", book.learned(boss));
            case SOON, SPAWNING -> Map.of("boss", name, "seconds", change.seconds());
            case SPAWNED -> Map.of("boss", name);
        };
        triggers.fire(Id.of(PREFIX + change.edge().name().toLowerCase(Locale.ROOT)), fields);
        String scope = settings.get(SCOPE);
        if (!settings.get(boss.toggle) || scope.equals("off")
                || (scope.equals("zone") && boss != (zone == null ? next : zone))) return;
        switch (change.edge()) {
            case KILLED -> {
                if (settings.get(CHAT)) alerts.chat(name + " down, back in " + (book.learned(boss)
                        ? duration(book.min(boss)) + "–" + duration(book.max(boss)) : "about " + duration(book.max(boss))));
            }
            case SOON -> {
                notifyLocal(name + " soon", 2, Alerts.Sound.WARNING);
                if (settings.get(CHAT)) alerts.chat(name + " respawns in " + (book.learned(boss) ? "" : "about ") + duration(change.seconds()));
            }
            case SPAWNING -> notifyLocal(name + " spawning", 2, Alerts.Sound.MOB);
            case SPAWNED -> notifyLocal(name + "!", 3, Alerts.Sound.MOB);
        }
    }

    private void notifyLocal(String title, int seconds, Alerts.Sound sound) {
        if (settings.get(TITLE)) alerts.title(title, seconds);
        else alerts.line(title, seconds + 1);
        if (settings.get(SOUND)) alerts.sound(sound);
    }

    private static long left(Instant now, Instant target) {
        return target == null ? 0 : Math.max(0, Duration.between(now, target).toSeconds());
    }

    private <T> void bind(FeatureContext context, ValueKey<T> key, Function<Instant, T> read) {
        var publisher = context.own(values.publish(key));
        publishers.add(now -> {
            T data = read.apply(now);
            if (data == null) publisher.clear();
            else publisher.set(data);
        });
    }

    /** The state of a boss on this server, such as {@code waiting} for one that is dead. */
    static ValueKey<String> state(CrimsonBoss boss) {
        return ValueKey.of(PREFIX + boss.id() + "_state", String.class);
    }

    static ValueKey<Long> seconds(CrimsonBoss boss) {
        return ValueKey.of(PREFIX + boss.id() + "_seconds", Long.class);
    }

    private void registerValues(FeatureContext context) {
        for (var boss : BOSSES) {
            String base = PREFIX + boss.id();
            bind(context, state(boss),
                    now -> clock.reading(boss, now).state().name().toLowerCase(Locale.ROOT));
            bind(context, seconds(boss), now -> {
                var r = clock.reading(boss, now);
                return r.state() == State.WAITING ? left(now, r.latest()) : null;
            });
            bind(context, ValueKey.of(base + "_earliest_seconds", Long.class), now -> {
                var r = clock.reading(boss, now);
                return r.state() == State.WAITING ? left(now, r.earliest()) : null;
            });
        }
        bind(context, ValueKey.of(PREFIX + "next", String.class), now -> {
            var next = clock.next(now);
            return next == null ? null : next.displayName();
        });
        bind(context, ValueKey.of(PREFIX + "next_seconds", Long.class), now -> {
            var next = clock.next(now);
            return next == null ? null : left(now, clock.reading(next, now).earliest());
        });
        bind(context, ValueKey.of(PREFIX + "zone_boss", String.class), now -> zone == null ? null : zone.displayName());
        bind(context, ValueKey.of(PREFIX + "learned", Long.class), now -> BOSSES.stream().filter(book::learned).count());
        bind(context, DISPLAY, this::display);
    }

    private void publish(Instant now) {
        for (var publisher : publishers) publisher.accept(now);
    }

    private record Row(String name, State state, long earliest, long latest, boolean learned) {
        int order() {
            return switch (state) {
                case ALIVE, SPAWNING -> 0;
                case WAITING -> 1;
                case DUE -> 2;
                case UNKNOWN -> 3;
            };
        }
    }
    private record Display(List<Row> rows, long remind) {}
    private static final ValueKey<Display> DISPLAY = ValueKey.of(ID + ".display", Display.class);

    private Display display(Instant now) {
        var rows = new ArrayList<Row>();
        for (var boss : BOSSES) {
            var r = clock.reading(boss, now);
            if (!settings.get(boss.toggle) || (r.state() == State.UNKNOWN && !settings.get(SHOW_UNKNOWN))) continue;
            rows.add(new Row(boss.displayName(), r.state(), left(now, r.earliest()), left(now, r.latest()),
                    book.learned(boss)));
        }
        rows.sort(Comparator.comparingInt(Row::order).thenComparingLong(Row::earliest));
        return new Display(List.copyOf(rows), settings.get(REMIND));
    }

    private void hud(FeatureContext context) {
        var preview = new Display(List.of(new Row("Magma Boss", State.ALIVE, 0, 0, false),
                new Row("Bladesoul", State.WAITING, 80, 80, true)), 15);
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).takesTurns("combat.area_bosses", 20).hiddenByDefault()
                .name("hud." + ID)
                .placement(new Placement(new Placement.Target.Vanilla(VanillaElement.SIDEBAR),
                        Anchor.TOP_RIGHT, Anchor.BOTTOM_RIGHT, -8, -16, 1f))
                .content(CrimsonMinibosses::content).activity(DISPLAY).preview(DISPLAY, preview).build()));
    }

    private static String duration(long seconds) {
        return SkyblockCalendar.countdown(seconds);
    }

    static Element content(ValueReader values) {
        Display display = values.get(DISPLAY).orElse(null);
        if (display == null || display.rows.isEmpty()) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        for (var row : display.rows) {
            rows.add(switch (row.state) {
                case ALIVE -> Ui.row(row.name, "Alive", Tone.SUCCESS);
                case SPAWNING -> Ui.row(row.name, "Spawning", Tone.WARNING);
                case WAITING -> {
                    String about = row.learned ? "" : "~";
                    String window = row.latest == row.earliest ? "in " + about + duration(row.earliest)
                            : row.earliest == 0 ? "within " + about + duration(row.latest)
                            : "in " + about + duration(row.earliest) + "–" + duration(row.latest);
                    yield Ui.row(row.name, window, row.earliest <= display.remind ? Tone.WARNING : Tone.NEUTRAL);
                }
                // Not a warning tone: it would hold the card up until somebody finds the boss.
                case DUE -> Ui.row(row.name, "Probably alive", Tone.NEUTRAL);
                case UNKNOWN -> Ui.row(row.name, "Not seen", Tone.NEUTRAL);
            });
        }
        return Ui.card("Minibosses", rows.toArray(Element[]::new));
    }
}
