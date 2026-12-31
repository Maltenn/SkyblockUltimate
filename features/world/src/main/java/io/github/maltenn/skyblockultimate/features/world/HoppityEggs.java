package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.skyblock.HoppityEggPatterns;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.*;
import io.github.maltenn.skyblockultimate.api.time.ClockFormat;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "world.hoppity_eggs")
public final class HoppityEggs implements Feature {
    private static final String PREFIX = "world.hoppity_eggs.";
    public static final Setting<String> JINGLE = Setting.choice(PREFIX + "jingle", "keep", "keep", "mute", "soft");
    public static final Setting<Boolean> PET_LINE = Setting.toggle(PREFIX + "pet_line", false);
    public static final Setting<Boolean> LOCATOR = Setting.toggle(PREFIX + "locator", true);
    public static final Setting<Boolean> CARD = Setting.toggle(PREFIX + "card", true);
    public static final Setting<Boolean> WARN = Setting.toggle(PREFIX + "warn", false);
    public static final Setting<Long> WARN_MINUTES = Setting.wholeNumber(PREFIX + "warn_minutes", 3, 1, 15).main();
    public static final Setting<Boolean> WARN_SOUND = Setting.toggle(PREFIX + "warn_sound", false).more().onlyIf(WARN);
    public static final Setting<Boolean> MARKERS = Setting.toggle(PREFIX + "markers", true);
    /** Where the Egglocator points. */
    public static final Setting<String> GUESS_MARK = MarkStyle.place(PREFIX + "guess_mark", MarkStyle.BOTH).more();
    public static final Setting<String> MARK = MarkStyle.place(PREFIX + "mark", MarkStyle.OUTLINE);
    public static final Setting<Long> MARKER_RANGE = Setting.wholeNumber(PREFIX + "marker_range", 48, 16, 128).onlyIf(MARKERS);
    public static final Setting<Boolean> SHARED = Setting.toggle(PREFIX + "shared", true);
    public static final Setting<Boolean> ALL_OUT = Setting.toggle(PREFIX + "all_out", false).more();
    public static final Setting<String> ISLANDS = Setting.text(PREFIX + "islands",
            "hub,farming_islands,the_park,spiders_den,the_end,crimson_isle,gold_mine,deep_caverns,dwarven_mines,backwater_bayou,dungeon_hub,crystal_hollows,galatea,torrhus_canyon,lotus_atoll");
    /** Skins in hour order. OBSERVED, Skyblocker EggFinder.java EggType. */
    public static final Setting<String> TEXTURES = Setting.text(PREFIX + "textures",
            "a49333d85b8a315d0336eb2df37d8a714ca24c51b8c6074f1b5b927deb516c24,"
            + "7ae6d2d31d8167bcaf95293b68a4acd872d66e751db5a34f2cbc6766a0356d0a,"
            + "e5e36165819fd2850f98552edcd763ff986313119283c126ace0c4cc495e76a8");
    public static final Setting<Long> SPOTS_PER_ISLAND = Setting.wholeNumber(PREFIX + "spots_per_island", 15, 1, 100);
    public static final Setting<String> LEARNED = Setting.text(PREFIX + "learned", "");
    public static final Setting<Boolean> WARP_COUNT = Setting.toggle(PREFIX + "warp_count", true);

    static final ValueKey<Long> SLOTS = ValueKey.of("items.hitman_open_slots", Long.class);
    /** How many eggs the slots above were reduced by: present means that nobody has read them so. */
    static final ValueKey<Long> TAKEN = ValueKey.of("items.hitman_taken_since", Long.class);
    static final ValueKey<Long> FULL = ValueKey.of("items.hitman_full_since", Long.class);
    static final ValueKey<Boolean> ABOUT = ValueKey.of("items.hitman_about", Boolean.class);
    static final ValueKey<Long> READY = ValueKey.of("world.hoppity_eggs_ready", Long.class);
    static final ValueKey<Long> NEXT = ValueKey.of("world.hoppity_next_egg_seconds", Long.class);
    static final ValueKey<String> MEAL = ValueKey.of("world.hoppity_next_meal", String.class);
    static final ValueKey<Long> WASTE = ValueKey.of("world.hoppity_wasted_soon_seconds", Long.class);
    static final ValueKey<Long> FOUND = ValueKey.of("world.hoppity_found_hunt", Long.class);
    static final ValueKey<Long> VISITED = ValueKey.of("world.hoppity_spots_found_here", Long.class);
    static final ValueKey<Long> KNOWN = ValueKey.of("world.hoppity_spots_known_here", Long.class);
    static final ValueKey<Boolean> ACTIVE = ValueKey.of("world.hoppity_hunt_active", Boolean.class);
    static final ValueKey<HoppityEggCard> DISPLAY = ValueKey.of("world.hoppity_egg_card", HoppityEggCard.class);
    private static final HoppityEggCard PREVIEW = new HoppityEggCard(Arrays.stream(EggMeal.values())
            .map(meal -> new HoppityEggCard.Egg(meal, meal == EggMeal.LUNCH ? EggBook.State.READY : EggBook.State.FOUND,
                    720, false)).toList(), null, 86_400, new HoppityEggCard.Hitman(2, 0, false, "24h"), Map.of(), "");
    private ValuePublisher<Long> ready;
    private ValuePublisher<Long> next;
    private ValuePublisher<String> meal;
    private ValuePublisher<Long> waste;
    private ValuePublisher<Long> found;
    private ValuePublisher<Long> visited;
    private ValuePublisher<Long> known;
    private ValuePublisher<Boolean> active;
    private ValuePublisher<HoppityEggCard> display;
    private ValuePublisher<MissedEggs> missed;

    /** Since when, and until when, the game has been running on this profile, in epoch seconds. A warp is no gap. */
    private static final class Presence {
        private long since, last;
    }

    private static final Kept<Presence> PRESENCE = new Kept<>(Presence::new);
    /** Seconds. Longer than a slow warp, much shorter than finding an egg elsewhere and coming back. */
    private static final long GAP = 90;

    private FeatureContext context;
    private InstantSource time;
    private Settings settings;
    private Values values;
    private Tracker tracker;
    private Triggers triggers;
    private Mobs mobs;
    private PlayerPosition position;
    private VisibleBlocks blocks;
    private EggBook book;
    private EggSpots spots;
    /** What {@link #spots} was read from, or null once a find changed it. */
    private String readLearned, readMarks;
    private EggMarkers markers;
    private EggGuide guide;
    private final EggLooks looks = new EggLooks();
    /** The places to look at, while one is near, and the reader that takes. */
    private List<EggLooks.Site> watched = List.of();
    private Watched targets;
    /** The places here that may hold an egg, or null after a change. */
    private List<EggSpots.Spot> open;
    private Subscription watching;
    /** The latest spawn of any meal. */
    private long lastSpawn;
    private EggWarps warps;
    private String island;
    private List<EggSpots.Spot> here;
    private Map<String, String> counts;
    private long foundHere;
    private boolean eggIsland;
    private long activated;
    /** How many eggs were out at the last look, -1 before the first one here. */
    private long lastOut = -1;
    // Each warp constructs a new feature. Keep clock corrections only for the live session.
    private static final Map<SkyblockState, Long> DISABLED = new WeakHashMap<>();
    private SkyblockState session;
    private boolean invalidImport;
    private String self = "";
    private Share share;
    private Search pending;
    private Subscription demand, timeout;
    private record Share(EggMeal meal, Waypoint point, long until, Subscription handle) {
        EggSpots.Spot spot(String island) { return new EggSpots.Spot(island, point.x(), point.y(), point.z(), "", false); }
    }
    /** What {@link #watched} was made of. */
    private record Watched(List<EggSpots.Spot> here, List<EggSpots.Spot> guided, Share share) {
        boolean same(Watched other) {
            return other != null && here == other.here && guided == other.guided && share == other.share;
        }
    }
    private record Search(EggMeal meal, String note, Vec3 feet, boolean notifyFind) {}

    @Override public void activate(FeatureContext context) {
        this.context = context;
        time = context.service(InstantSource.class);
        session = context.service(SkyblockState.class);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        tracker = context.service(Trackers.class).tracker(Id.of("world_hoppity"));
        triggers = context.service(Triggers.class);
        mobs = context.service(Mobs.class);
        position = context.service(PlayerPosition.class);
        blocks = context.service(VisibleBlocks.class);
        new EggExtras(context, this::hunting);
        warps = new EggWarps(context, tracker, () -> settings.get(WARP_COUNT) && values.get(ACTIVE).isPresent(),
                this::hasEggs, id -> (int) spots.here(id).stream().filter(spots::found).count());
        context.own(settings.onChange(WARP_COUNT, ignored -> warps.changed()));
        markers = new EggMarkers(context.own(context.service(WorldShapes.class).add(List.of())));
        ready = context.own(values.publish(READY));
        next = context.own(values.publish(NEXT));
        meal = context.own(values.publish(MEAL));
        waste = context.own(values.publish(WASTE));
        found = context.own(values.publish(FOUND));
        visited = context.own(values.publish(VISITED));
        known = context.own(values.publish(KNOWN));
        active = context.own(values.publish(ACTIVE));
        display = context.own(values.publish(DISPLAY));
        missed = context.own(values.publish(MissedEggs.KEY));
        PRESENCE.open(context);
        context.own(context.service(Hud.class).add(HudWidget.builder("world.hoppity_eggs").hiddenByDefault()
                .name("Hoppity eggs").placement(Placement.below(Id.of("world.diana_loot"), 4))
                .happening(r -> r.get(DISPLAY).isPresent())
                .content(r -> r.get(DISPLAY).map(c -> c.render(r.get(HudWidget.EXPANDED).orElse(false)))
                        .orElse(Element.EMPTY))
                .preview(DISPLAY, PREVIEW)
                .build()));
        guide = new EggGuide(context, this::hunting, () -> here, p -> spots.found(p), looks, () -> {
            markers.invalidate();
            refresh();
        });
        context.own(this::reset);
        load();
        // The id comes seconds after a warp: an Egglocator used or an egg shared before it still counts.
        ProfileSwitch.on(context, this::reset);
        context.on(ProfileChanged.class, ignored -> load());
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> load()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> {
            reset();
            load();
        }));
        context.own(values.observe(SLOTS, ignored -> refresh()));
        context.own(values.observe(FULL, ignored -> refresh()));
        context.own(settings.onChange(LEARNED, text -> {
            if (invalidImport || !text.equals(spots.export())) readSpots();
        }));
        for (var key : List.of(CARD, WARN, WARN_MINUTES, SHARED, MARKERS,
                MARKER_RANGE, ISLANDS, SPOTS_PER_ISLAND))
            context.own(settings.onChange(key, ignored -> updateIsland()));
        context.on(MobsUpdated.class, update -> {
            if (!update.self().isBlank()) self = update.self();
            if (pending != null) scan();
            if (watching != null && !update.self().isBlank()) look();
        });
        var chat = context.service(ChatPatterns.class);
        for (var p : List.of(HoppityEggPatterns.SPAWN, HoppityEggPatterns.FOUND, HoppityEggPatterns.ALREADY,
                HoppityEggPatterns.NONE, HoppityEggPatterns.OFF, HoppityEggPatterns.BEGIN,
                HoppityEggPatterns.HANNI, HoppityEggPatterns.BLOCKER))
            context.own(chat.on(context.featureId(), p, this::chat));
        context.own(context.scheduler().every(20, this::refresh));
    }

    private void reset() {
        cancelSearch();
        stopWatching();
        watched = List.of();
        targets = null;
        open = null;
        looks.clear();
        clearShare();
        guide.clear();
    }

    private void load() {
        lastOut = -1;
        activated = time.millis();
        book = EggBook.decode(tracker.label("meals").orElse(""));
        missed.clear();
        readSpots();
        warps.load();
    }

    /** Writes down which eggs were replaced, once it is known whose they are. */
    private void settle(EggClock clock) {
        String profile = values.get(SkyblockValues.PROFILE_ID).orElse("");
        if (profile.isEmpty()) return;
        var here = PRESENCE.of(values);
        if (here.last == 0 || clock.now() - here.last > GAP || clock.now() < here.last) here.since = clock.now();
        here.last = clock.now();
        boolean changed = book.settle(clock, here.since);
        if (changed) save();
        if (changed || values.get(MissedEggs.KEY).isEmpty()) missed.set(new MissedEggs(profile, book.missed(clock)));
    }

    private void readSpots() {
        String learned = settings.get(LEARNED), marks = tracker.label("spots").orElse("");
        // Profile and island facts of one warp all come here, mostly with the same two texts.
        if (learned.equals(readLearned) && marks.equals(readMarks)) {
            updateIsland();
            return;
        }
        readLearned = readMarks = null;
        try {
            spots = EggSpots.load(learned, marks);
            readLearned = learned;
            readMarks = marks;
            invalidImport = false;
        } catch (IllegalArgumentException invalid) {
            invalidImport = true;
            System.getLogger("world.hoppity_eggs").log(System.Logger.Level.WARNING, invalid.getMessage());
            spots = EggSpots.load("", "");
        }
        updateIsland();
    }

    private void updateIsland() {
        island = Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
        eggIsland = !island.isBlank() && hasEggs(island);
        if (!eggIsland || invalidImport) cancelSearch();
        counts = spots.counts();
        here = eggIsland ? spots.here(island) : List.of();
        open = null;
        foundHere = here.stream().filter(spots::found).count();
        warps.changed();
        markers.invalidate();
        refresh();
    }

    private boolean hasEggs(String id) {
        return Arrays.stream(settings.get(ISLANDS).split(",")).anyMatch(s -> s.strip().equals(id));
    }

    private void save() { tracker.setLabel("meals", book.encode()); }

    private void chat(TextMatch match) {
        EggClock clock = EggClock.at(time.instant());
        if (clock == null) return;
        settle(clock);
        var key = match.pattern().key();
        if (key.equals(HoppityEggPatterns.OFF.key())) {
            DISABLED.put(session, clock.start());
            System.getLogger("world.hoppity_eggs").log(System.Logger.Level.DEBUG, "Server says Hunt inactive");
        } else if (key.equals(HoppityEggPatterns.BEGIN.key())) {
            DISABLED.remove(session);
        } else if (disabled(clock)) return;
        else if (key.equals(HoppityEggPatterns.NONE.key())) {
            for (var m : EggMeal.values()) book.collect(m, clock, false);
            clearShare();
            guide.clear();
            save();
        } else {
            EggMeal m = EggMeal.parse(match.group("meal"));
            if (m == null) return;
            if (key.equals(HoppityEggPatterns.SPAWN.key())) {
                // The egg it was for may be gone. A meal collected before this spawn was not the one.
                boolean replaced = book.state(m, new EggClock(clock.start(), clock.end(), clock.now() - 90))
                        != EggBook.State.FOUND;
                boolean fresh = book.spawn(m, clock);
                // The clock may have said so a moment ago, before the egg stood there.
                spawned(clock);
                if (fresh) {
                    if (replaced) guide.clear();
                    save();
                    fire("egg_spawned", Map.of("meal", m.label));
                }
            } else if (key.equals(HoppityEggPatterns.HANNI.key()) || key.equals(HoppityEggPatterns.BLOCKER.key())) {
                shared(match, m, clock);
            } else {
                boolean real = key.equals(HoppityEggPatterns.FOUND.key());
                boolean fresh = real && book.state(m, clock) != EggBook.State.FOUND;
                book.collect(m, clock, real);
                save();
                if (share != null && share.meal == m) clearShare();
                guide.collected();
                search(new Search(m, real ? match.group("note") : "", position.feet().orElse(null), fresh));
            }
        }
        refresh();
    }

    private void fire(String suffix, Map<String, Object> fields) {
        triggers.fire(Id.of("world.hoppity_" + suffix), fields);
    }

    private void shared(TextMatch match, EggMeal m, EggClock clock) {
        String sender = match.group("sender");
        if (!eggIsland || !settings.get(SHARED) || book.state(m, clock) == EggBook.State.FOUND
                || sender.equalsIgnoreCase(self)
                || sender.equalsIgnoreCase(context.service(Party.class).localName().orElse(""))) return;
        Waypoint point = new Waypoint(m.label + " egg", (int) match.number("x"), (int) match.number("y"),
                (int) match.number("z"), 0xFF74B9FF);
        if (position.feet().filter(p -> p.distanceTo(point.center()) <= 400).isEmpty()) return;
        // From another server, or for a player who had not taken it yet.
        if (looks.emptyNear(new EggSpots.Spot(island, point.x(), point.y(), point.z(), "", false), 2.5)) return;
        clearShare();
        share = new Share(m, point, clock.now() + 120, context.service(Waypoints.class)
                .temporary(values.get(SkyblockValues.ISLAND).orElse(island), point));
        markers.invalidate();
    }

    private void clearShare() {
        if (share == null) return;
        share.handle.close();
        share = null;
        markers.invalidate();
    }

    /** Any place can hold the new egg. */
    private void spawned(EggClock clock) {
        lastSpawn = latest(clock);
        if (looks.spawned(meal -> book.state(meal, clock) == EggBook.State.FOUND)) forgetOpen();
    }

    private long latest(EggClock clock) {
        long latest = 0;
        for (var m : EggMeal.values()) latest = Math.max(latest, book.cycle(m, clock));
        return latest;
    }

    private void forgetOpen() {
        open = null;
        markers.invalidate();
    }

    /** Reads what is around only while a place to look at is near. */
    private void watch(boolean hunted) {
        var share = this.share;
        var target = new Watched(hunted ? here : List.of(), guide.places(), share);
        if (!target.same(targets)) {
            targets = target;
            Set<EggLooks.Site> sites = new LinkedHashSet<>();
            for (var place : target.here) sites.add(looks.site(place));
            for (var place : target.guided) sites.add(looks.site(place));
            if (share != null) sites.add(looks.site(share.spot(island)));
            watched = List.copyOf(sites);
        }
        Vec3 feet = watched.isEmpty() ? null : position.feet().orElse(null);
        boolean near = feet != null && EggLooks.anyNear(watched, feet);
        if (near == (watching != null)) return;
        if (near) watching = mobs.need();
        else stopWatching();
    }

    private void stopWatching() {
        if (watching != null) watching.close();
        watching = null;
    }

    /** One look at the places near the player: those without an egg go, with every mark and line to them. */
    private void look() {
        Vec3 feet = position.feet().orElse(null);
        if (feet == null || !mobs.headsAvailable()
                || !looks.look(feet, watched, mobs.heads(), this::head, blocks::figureInSight)) return;
        if (share != null && looks.empty(share.spot(island))) clearShare();
        guide.looked();
        forgetOpen();
        refresh();
    }

    /** An egg of a meal the player had is none for them. */
    private EggLooks.Head head(HeadStand stand) {
        String[] skins = settings.get(TEXTURES).split(",");
        EggClock clock = EggClock.at(time.instant());
        for (var m : EggMeal.values()) {
            int index = m.hour / 7 - 1;
            if (index >= skins.length || !skins[index].strip().equalsIgnoreCase(stand.texture())) continue;
            for (var other : EggMeal.values())
                if (other.hour == m.hour && (clock == null || book.state(other, clock) != EggBook.State.FOUND))
                    return EggLooks.Head.WANTED;
            return EggLooks.Head.TAKEN;
        }
        return EggLooks.Head.OTHER;
    }

    private void search(Search request) {
        if (pending != null) {
            if (pending.meal == request.meal && !request.notifyFind) return;
            finish(null);
        }
        pending = request;
        if (!eggIsland || invalidImport || request.feet == null) {
            cancelSearch();
            notifyFind(request, false);
            return;
        }
        demand = mobs.need();
        timeout = context.scheduler().after(40, () -> finish(null));
        scan();
    }

    private void scan() {
        String[] hashes = settings.get(TEXTURES).split(",");
        int index = pending.meal.hour / 7 - 1;
        if (index >= hashes.length || hashes[index].isBlank()) return;
        Vec3 exact = null;
        for (var head : mobs.heads()) {
            if (!hashes[index].strip().equalsIgnoreCase(head.texture())
                    || head.position().distanceTo(pending.feet) > 4) continue;
            if (exact != null) return;
            exact = head.position().add(0, 2, 0);
        }
        if (exact != null) finish(exact);
    }

    private void cancelSearch() {
        if (demand != null) demand.close();
        if (timeout != null) timeout.close();
        demand = null;
        timeout = null;
        pending = null;
    }

    private void finish(Vec3 exact) {
        Search request = pending;
        cancelSearch();
        boolean approx = exact == null;
        Vec3 p = approx ? request.feet.add(.5, .5, .5) : exact;
        readLearned = readMarks = null;
        var change = spots.learn(new EggSpots.Spot(island, (int) Math.floor(p.x()), (int) Math.floor(p.y()),
                (int) Math.floor(p.z()), request.note, approx));
        tracker.setLabel("spots", spots.marks());
        String exported = spots.export();
        if (!exported.equals(settings.get(LEARNED))) settings.set(LEARNED, exported);
        var s = change.spot();
        looks.took(s, request.meal);
        if (change.added()) fire("spot_learned", Map.of("island", island, "x", s.x(), "y", s.y(), "z", s.z()));
        notifyFind(request, change.firstVisit());
        updateIsland();
    }

    private void notifyFind(Search request, boolean first) {
        if (request.notifyFind) fire("egg_found", Map.of("meal", request.meal.label, "note", request.note,
                "island", island, "new_spot", first));
    }

    private boolean hunting() {
        EggClock clock = EggClock.at(time.instant());
        return clock != null && !disabled(clock);
    }

    private static void number(ValuePublisher<Long> publisher, long value) {
        if (value > 0) publisher.set(value);
        else publisher.clear();
    }

    private boolean disabled(EggClock clock) {
        Long start = DISABLED.get(session);
        return start != null && start == clock.start();
    }

    private void refresh() {
        EggClock clock = EggClock.at(time.instant());
        if (clock == null || disabled(clock)) {
            lastOut = -1;
            if (values.get(ACTIVE).isEmpty() && pending == null && share == null) return;
            reset();
            active.clear();
            for (var p : List.of(ready, next, meal, waste, found, visited, known, display, missed)) p.clear();
            markers.draw(null, List.of(), spots, null, 0);
            return;
        }
        active.set(true);
        settle(clock);
        if (latest(clock) != lastSpawn) spawned(clock);
        if (share != null && (!eggIsland || !settings.get(SHARED) || clock.now() >= share.until)) clearShare();
        long slots = values.get(SLOTS).orElse(-1L);
        boolean fighting = InFight.now(values);
        // Worked out slots never bring calls that the slots as read kept quiet.
        boolean quiet = slots > 0 || values.get(TAKEN).isPresent();
        long total = 0, soonest = clock.end(), replacement = clock.end();
        EggMeal upcoming = null;
        for (var m : EggMeal.values()) {
            long spawn = book.next(m, clock);
            if (spawn > 0 && spawn < soonest) {
                soonest = spawn;
                upcoming = m;
            }
            if (book.state(m, clock) != EggBook.State.READY) continue;
            total++;
            if (quiet || spawn == 0) continue;
            replacement = Math.min(spawn, replacement);
            long seconds = spawn - clock.now();
            if (seconds <= settings.get(WARN_MINUTES) * 60
                    && time.millis() - activated >= 10000 && book.warn(m, clock)) {
                save();
                // In a run or boss fight nobody can look for it, and afterwards it is gone.
                if (settings.get(WARN) && !fighting) {
                    var alerts = context.service(Alerts.class);
                    alerts.asked(m.label + " egg respawns in " + HoppityEggCard.time(seconds) + ": find it or lose it", 4);
                    if (settings.get(WARN_SOUND)) alerts.sound(Alerts.Sound.PING);
                }
                fire("egg_wasting", Map.of("meal", m.label, "seconds", seconds));
            }
        }
        if (total == EggMeal.values().length && lastOut >= 0 && lastOut < total && settings.get(ALL_OUT) && !fighting)
            context.service(Alerts.class).asked("All " + total + " eggs are out", 4);
        lastOut = total;
        number(ready, total);
        number(waste, replacement == clock.end() ? 0 : replacement - clock.now());
        number(found, book.count(clock));
        number(known, here.size());
        number(visited, foundHere);
        number(next, upcoming == null ? 0 : soonest - clock.now());
        if (upcoming == null) meal.clear();
        else meal.set(upcoming.label);
        if (total > 0 && settings.get(CARD)) {
            String progress = here.isEmpty() ? "" : "Spots here · " + foundHere + "/" + Math.max(settings.get(SPOTS_PER_ISLAND), here.size());
            var card = HoppityEggCard.create(clock, book, upcoming, new HoppityEggCard.Hitman(slots, values.get(FULL).orElse(0L),
                    values.get(ABOUT).orElse(false), settings.get(ClockFormat.STYLE)), counts, progress);
            if (!card.equals(values.get(DISPLAY).orElse(null))) display.set(card);
        } else display.clear();
        // While it is known where to look, the other places are in the way.
        boolean hunted = total > 0 && settings.get(MARKERS);
        watch(hunted);
        if (open == null) open = here.stream().filter(p -> !looks.empty(p)).toList();
        boolean show = hunted && !guide.active() && !open.isEmpty();
        int range = settings.get(MARKER_RANGE).intValue();
        if (show) {
            int limit = context.service(MarkerLooks.class).look(MarkerLook.HELPERS).maxDistance();
            if (limit > 0) range = Math.min(limit, range);
        }
        Waypoint shared = share == null || guide.marks(share.point.center()) ? null : share.point;
        markers.draw(show || shared != null ? position.feet().orElse(null) : null, show ? open : List.of(),
                spots, shared, range);
    }
}
