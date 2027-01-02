package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.MarkStyle;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.Particles;
import io.github.maltenn.skyblockultimate.api.world.ParticleSeen;
import io.github.maltenn.skyblockultimate.api.world.ParticleSent;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.world.BurrowTracker.Burrow;
import io.github.maltenn.skyblockultimate.features.world.BurrowTracker.Event;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.stream.Stream;

@RegisterFeature(id = "world.diana_burrows", islands = {"hub"})
public final class DianaBurrows implements Feature {
    private static final String PREFIX = "world.diana_burrows.";
    public static final Setting<Boolean> OUTLINE = Setting.toggle(PREFIX + "outline", true);
    public static final Setting<Boolean> OPEN_FACES = Setting.toggle(PREFIX + "open_faces", true).more();
    public static final Setting<Boolean> FILLED = Setting.toggle(PREFIX + "filled", false).more();
    public static final Setting<Boolean> BEAMS = Setting.toggle(PREFIX + "beams", true);
    /** Without it only the next burrow has a beam: four at once are a fence. */
    public static final Setting<Boolean> BEAMS_ALL = Setting.toggle(PREFIX + "beams_all", false).onlyIf(BEAMS).more();
    public static final Setting<Long> BEAM_DISTANCE = Setting.wholeNumber(PREFIX + "beam_distance", 8, 0, 64).onlyIf(BEAMS);
    public static final Setting<String> MARK = MarkStyle.place(PREFIX + "mark", MarkStyle.NAME);
    public static final Setting<Boolean> NUMBERS = Setting.toggle(PREFIX + "numbers", true).more();
    public static final Setting<Boolean> LINE = Setting.toggle(PREFIX + "line", true);
    public static final Setting<Boolean> RARE_FOCUS = Setting.toggle(PREFIX + "rare_focus", false).more();
    public static final Setting<Boolean> ARROW_OTHERS = Setting.toggle(PREFIX + "arrow_others", false).more();
    public static final Setting<Boolean> PARTICLE_HINT = Setting.toggle(PREFIX + "particle_hint", true).more();
    public static final Setting<Long> MAX_MARKERS = Setting.wholeNumber(PREFIX + "max_markers", 10, 1, 30);
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> ALERT = Setting.toggle(PREFIX + "alert", false);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false).more();
    public static final Setting<String> COLOR_START = Setting.color(PREFIX + "color_start", "FF9ECE6A");
    public static final Setting<String> COLOR_MOB = Setting.color(PREFIX + "color_mob", "FFF7768E");
    public static final Setting<String> COLOR_TREASURE = Setting.color(PREFIX + "color_treasure", "FFE0AF68");
    public static final Setting<String> COLOR_UNKNOWN = Setting.color(PREFIX + "color_unknown", "FFC0CAF5");

    public static final Setting<Boolean> ARROW = Setting.toggle(PREFIX + "arrow", true).more();
    public static final Setting<Boolean> ARROW_WORDS = Setting.toggle(PREFIX + "arrow_words", true).more().onlyIf(ARROW);
    static final ValueKey<String> ARROW_RANGE = ValueKey.of("diana.arrow_range", String.class);
    public static final Setting<Boolean> GUESS = Setting.toggle(PREFIX + "guess", true);
    public static final Setting<String> GUESS_COLOR = Setting.color(PREFIX + "guess_color", "FFB18CFF").onlyIf(GUESS);

    public static final Setting<Boolean> CHAIN_STEP = Setting.toggle(PREFIX + "chain_step", true).more();
    public static final Setting<Boolean> CHAIN_END = Setting.toggle(PREFIX + "chain_end", true).more();
    public static final Setting<String> COLOR_CHAIN_END = Setting.color(PREFIX + "color_chain_end", "FF7DCFFF").onlyIf(CHAIN_END);
    private static final AcrossWarps<boolean[]> PARTICLES_TOLD = new AcrossWarps<>(() -> new boolean[1]);
    /** A little more than an arm reaches, as a burrow is known to within a block. */
    private static final double CLICK_REACH = 6;
    private static final int OTHER_COLOUR = 0x99A9B1D6;
    static final int CHAIN_END_COLOUR = 0xFF7DCFFF;

    static final ValueKey<Long> CHAINS_ACTIVE = ValueKey.of("diana.chains_active", Long.class);
    static final ValueKey<Long> CHAIN_NEXT_STEP = ValueKey.of("diana.chain_next_step", Long.class);
    static final ValueKey<Long> CHAIN_NEXT_LENGTH = ValueKey.of("diana.chain_next_length", Long.class);
    static final ValueKey<Boolean> CHAIN_NEXT_END = ValueKey.of("diana.chain_next_end", Boolean.class);
    static final Id CHAIN_DUG = Id.of("diana.chain_dug");
    static final Id CHAIN_FINISHED = Id.of("diana.chain_finished");
    static final Id CHAIN_FAILED = Id.of("diana.chain_failed");

    private static final Setting<Boolean> ENABLED = Setting.toggle("world.diana_burrows.enabled", true);
    /**
     * Burrows belong to the player, not to a lobby: SBO and Skysoft both keep them over a warp. Each warp
     * restarts this feature, so what is found, guessed and counted waits here for the return to the Hub.
     */
    private static final class Kept {
        private final BurrowTracker tracker = new BurrowTracker();
        private final List<SpadeGuess> guesses = new ArrayList<>();
        private final BurrowChains chains = new BurrowChains();
        private String profile, restored;
    }
    private static final AcrossWarps<Kept> KEPT = new AcrossWarps<>(Kept::new);
    private Kept kept;
    private BurrowChains chains;
    private final BurrowChains.Step[] routeSteps = new BurrowChains.Step[30];
    private ValuePublisher<Long> count, nextStep, nextLength;
    private ValuePublisher<Boolean> nextEnd;
    private Subscription expiry;
    private SpadeGuesser guesser;
    public static final Setting<Boolean> CAST_ADVICE = Setting.toggle(PREFIX + "cast_advice", true).more();
    public static final Setting<Boolean> ALL_CHAINS = Setting.toggle(PREFIX + "all_chains", false).more().onlyIf(CAST_ADVICE);
    public static final Setting<Boolean> SPADE_REMINDER = Setting.toggle(PREFIX + "spade_reminder", true);
    public static final Setting<Long> SPADE_DISTANCE = Setting.wholeNumber(PREFIX + "spade_distance", 90, 0, 300).more()
            .onlyIf(SPADE_REMINDER);
    public static final Setting<Boolean> SPADE_SOUND = Setting.toggle(PREFIX + "spade_sound", false).more().onlyIf(SPADE_REMINDER);
    static final ValueKey<Boolean> SPADE_DUE = ValueKey.of("diana.spade_due", Boolean.class);
    static final Id SPADE_TRIGGER = Id.of("world.diana_spade_due");
    private SpadeReminder reminder;
    static final ValueKey<String> CAST_FROM = ValueKey.of("diana.cast_from", String.class);
    private final SpadeAdvice advice = new SpadeAdvice(HubTerrain::hub);
    private ValuePublisher<String> castFrom;
    static final ValueKey<Boolean> RITUAL = ValueKey.of("mayor.perk.mythological_ritual.active", Boolean.class);
    static final ValueKey<Long> KNOWN = ValueKey.of("diana.burrows_known", Long.class);
    static final ValueKey<Long> START = ValueKey.of("diana.burrows_start", Long.class);
    static final ValueKey<Long> MOB = ValueKey.of("diana.burrows_mob", Long.class);
    static final ValueKey<Long> TREASURE = ValueKey.of("diana.burrows_treasure", Long.class);
    static final ValueKey<String> NEXT = ValueKey.of("diana.burrow_next", String.class);
    static final ValueKey<Long> DISTANCE = ValueKey.of("diana.burrow_next_distance", Long.class);
    static final Id FOUND = Id.of("diana.burrow_found");
    static final Id CLEARED = Id.of("diana.burrow_cleared");

    private BurrowTracker tracker;
    private final Set<String> pending = new HashSet<>();
    private final Set<String> notified = new HashSet<>();
    private FeatureContext context;
    private Settings settings;
    private Values values;
    private Particles particles;
    private PlayerPosition position;
    private Vec3 scanOrigin;
    private InstantSource clock;
    private Subscription watch, timer, widget;
    private BurrowFaces faces;
    private WorldShapes.Handle shapes;
    private List<Shape> drawn = List.of();
    private ValuePublisher<Long> known, start, mob, treasure, distance;
    private ValuePublisher<String> next, arrowRange;
    private SpadeGuesser.Arrow arrow;
    private String hint;
    public static final Setting<String> ROUTE_COST = Setting.choice(PREFIX + "route_cost", "time", "time", "blocks").more();
    public static final Setting<Boolean> LEARN_TRAVEL = Setting.toggle(PREFIX + "learn_travel", true).more();
    public static final Setting<Boolean> ROUTE_AGE = Setting.toggle(PREFIX + "route_age", true).more().onlyIf(ROUTE_COST, "time");
    public static final Setting<Long> ROUTE_AGE_FREE = Setting.wholeNumber(PREFIX + "route_age_free", 60, 0, 600).onlyIf(ROUTE_AGE);
    public static final Setting<Long> ROUTE_AGE_DOUBLE = Setting.wholeNumber(PREFIX + "route_age_double", 180, 30, 1800).onlyIf(ROUTE_AGE);
    public static final Setting<String> ROUTE = Setting.choice(PREFIX + "route", "planned", "planned", "nearest");
    public static final Setting<Boolean> ROUTE_WARPS = Setting.toggle(PREFIX + "route_warps", true);
    public static final Setting<String> ROUTE_WARP_LIST = Setting.text(PREFIX + "route_warp_list", "hub,castle,da,wizard_tower")
            .onlyIf(ROUTE_WARPS);
    public static final Setting<Long> ROUTE_WARP_COST = Setting.wholeNumber(PREFIX + "route_warp_cost", 100, 0, 300);
    public static final Setting<Long> ROUTE_WARP_MIN = Setting.wholeNumber(PREFIX + "route_warp_min", 60, 0, 300);
    public static final Setting<Long> ROUTE_GAIN = Setting.wholeNumber(PREFIX + "route_gain", 10, 0, 50);
    public static final Setting<Long> ROUTE_MIN_GAIN = Setting.wholeNumber(PREFIX + "route_min_gain", 10, 0, 100);
    public static final Setting<Boolean> CHAIN_END_LAST = Setting.toggle(PREFIX + "chain_end_last", true).more();
    public static final Setting<Boolean> IGNORE_HEIGHT = Setting.toggle(PREFIX + "ignore_height", true).more();
    static final ValueKey<Long> ROUTE_STOPS = ValueKey.of("diana.route_stops", Long.class);
    static final ValueKey<Long> ROUTE_LENGTH = ValueKey.of("diana.route_length", Long.class);
    static final ValueKey<String> ROUTE_WARP = ValueKey.of("diana.route_warp", String.class);
    static final ValueKey<Long> ROUTE_SAVING = ValueKey.of("diana.route_saving", Long.class);
    static final Id WARP_SUGGESTED = Id.of("diana.route_warp_suggested");

    static final ValueKey<Long> ROUTE_SECONDS = ValueKey.of("diana.route_seconds", Long.class);
    static final ValueKey<Long> SAVING_SECONDS = ValueKey.of("diana.route_saving_seconds", Long.class);
    static final ValueKey<Long> FLY_SPEED = ValueKey.of("diana.fly_speed", Long.class);
    static final ValueKey<Long> TRAVEL_TRIPS = ValueKey.of("diana.travel_trips", Long.class);
    private ValuePublisher<Long> seconds, savingSeconds, speed, trips;
    private Tracker travel, warps;
    private TravelTimes times;
    private final TripWatch trip = new TripWatch();
    private Subscription sampling, landingWatch;
    private Vec3 suggestedLanding;

    /** The rest of the route's room is for guesses. */
    private static final int MARKED = BurrowRoute.LIMIT - 1 - BurrowChains.MAX_CHAINS;
    private final BurrowRoute route = new BurrowRoute();
    private final boolean[] ends = new boolean[BurrowRoute.LIMIT];
    private final Set<String> suggestions = new HashSet<>();
    private boolean baseline = true;
    private BurrowRoute.Rules rules;
    private List<HubLandings.Landing> landings;
    private List<HubLandings.Landing> warpPoints = List.of();
    private ValuePublisher<Long> stops, length, saving;
    private ValuePublisher<String> warp;
    private String firstWarp;
    /** Whether the card says something the marks in the world do not. */
    private boolean up;
    private int skipped;
    private long since = -1, putAway = -1, lastNotice = -2000;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        particles = context.service(Particles.class);
        position = context.service(PlayerPosition.class);
        clock = context.service(InstantSource.class);
        kept = KEPT.of(values);
        chains = kept.chains;
        tracker = kept.tracker;
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.style(MARK);
        shapes.category(MarkerLook.DIANA);
        faces = new BurrowFaces(context, values);
        drawn = List.of();
        travel = context.service(Trackers.class).tracker(Id.of("diana_travel"));
        warps = context.service(Trackers.class).tracker(WarpSuggest.PROFILE);
        seconds = context.own(values.publish(ROUTE_SECONDS));
        savingSeconds = context.own(values.publish(SAVING_SECONDS));
        speed = context.own(values.publish(FLY_SPEED));
        trips = context.own(values.publish(TRAVEL_TRIPS));
        stops = context.own(values.publish(ROUTE_STOPS));
        length = context.own(values.publish(ROUTE_LENGTH));
        saving = context.own(values.publish(ROUTE_SAVING));
        warp = context.own(values.publish(ROUTE_WARP));
        known = context.own(values.publish(KNOWN));
        start = context.own(values.publish(START));
        mob = context.own(values.publish(MOB));
        treasure = context.own(values.publish(TREASURE));
        next = context.own(values.publish(NEXT));
        arrowRange = context.own(values.publish(ARROW_RANGE));
        distance = context.own(values.publish(DISTANCE));
        guesser = new SpadeGuesser(context, values, particles, position, chains, kept.guesses);
        count = context.own(values.publish(CHAINS_ACTIVE));
        nextStep = context.own(values.publish(CHAIN_NEXT_STEP));
        nextLength = context.own(values.publish(CHAIN_NEXT_LENGTH));
        nextEnd = context.own(values.publish(CHAIN_NEXT_END));
        context.own(chains.onFailure((chain, reason) -> context.service(Triggers.class).fire(CHAIN_FAILED,
                Map.of("reason", reason, "index", chain.index(), "length", chain.length(), "active", chains.active()))));
        context.own(chains.onTargets(this::saveChains));
        castFrom = context.own(values.publish(CAST_FROM));
        reminder = new SpadeReminder(context, this::recommendSpade);
        guesser.onCast(advice::cast);
        guesser.onClear(() -> suggestions.removeIf(key -> key.startsWith(SpadeGuess.ID)));
        context.own(() -> {
            if (settings.get(ENABLED)) leave();
            else forget();
        });
        context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent()) clearSession();
        });
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::identify);
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            // The id comes a moment after landing. What was found until then belongs to this profile.
            id.ifPresentOrElse(this::identify, this::leave);
            loadTimes();
            restoreChains();
        }));
        context.own(values.observe(DianaRare.DISTANCE, distance -> {
            if (distance.orElse(Long.MAX_VALUE) <= 20) abortTrip();
        }));
        // A rare mob or a call for one starts and ends the focus at once, not with the next tick here.
        context.own(values.observe(DianaRare.KIND, ignored -> focus()));
        context.own(values.observe(DianaShare.NEAREST, ignored -> focus()));
        guesser.onSilent(this::silentCasts);
        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), RarePatterns.DUG, match -> {
            if (active()) {
                reminder.mob(match.group("name"));
                position.feet().ifPresent(feet -> chains.mob(feet, clock.millis()));
            }
        }));
        context.own(chat.on(context.featureId(), BurrowPatterns.DEATH, match -> {
            if (active()) {
                Vec3 mob = chains.death(clock.millis());
                Event gone = mob == null ? null : tracker.died(mob, clock.millis());
                if (gone != null) {
                    pending.remove(gone.burrow().id());
                    cleared(gone);
                }
                saveChains();
                reminder.reset();
                refresh();
            }
        }));
        context.own(chat.on(context.featureId(), BurrowPatterns.POOF, match -> {
            if (active()) {
                clearSession();
                saveChains();
            }
        }));
        context.on(ItemUsed.class, use -> {
            if (!active() || !SpadeCheck.spade(use.item())) return;
            reminder.reset();
            if (guessing()) {
                guesser.use(use, tracker.burrows().stream().anyMatch(b -> b.centre().distanceTo(use.eye()) <= CLICK_REACH));
                if (guesser.watching()) refresh();
            }
        });
        context.on(ParticleSent.class, packet -> {
            if (guesser.watching() && guessing() && guesser.sent(packet, tracker, this::guessAlert)) refresh();
        });
        context.on(ParticleSeen.class, this::particle);
        context.own(chat.on(context.featureId(), BurrowPatterns.DUG, match -> {
            if (!active()) return;
            reminder.cancel();
            position.feet().ifPresent(player -> {
                flush(player);
                long now = clock.millis();
                Event event = tracker.dug(player, now);
                Burrow b = event == null ? null : event.burrow();
                Vec3 at = b == null ? player : new Vec3(b.x(), b.y(), b.z());
                boolean more = true, last = false, counted = false;
                if (match.group("index") != null && match.group("length") != null) {
                    int index = (int) match.number("index"), length = (int) match.number("length");
                    travelDig(at, now, index < length);
                    counted(index, length, at, now);
                    counted = true;
                    more = index < length;
                    last = !more;
                } else {
                    chains.resolveMob(at);
                    if (match.group("finish") != null) {
                        last = true;
                        more = false;
                        reminder.finish(0);
                    }
                }
                advice.dug(last);
                guesser.dug(player, b, now, more && guessing() && settings.get(ARROW), counted);
                if (event == null) refresh();
                else change(event, player);
            });
        }));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> {
            leave();
            refresh();
        }));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> refresh()));
        context.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> refresh()));
        context.own(values.observe(RITUAL, ignored -> refresh()));
        for (var setting : List.of(OUTLINE, FILLED, OPEN_FACES, BEAMS, BEAMS_ALL, BEAM_DISTANCE, MARK, NUMBERS, LINE, RARE_FOCUS, ARROW_OTHERS,
                CAST_ADVICE, ALL_CHAINS, MAX_MARKERS, HUD, ALERT, SOUND, COLOR_START, COLOR_MOB, COLOR_TREASURE, COLOR_UNKNOWN, GUESS, ARROW, ARROW_WORDS, GUESS_COLOR,
                CHAIN_STEP, CHAIN_END, COLOR_CHAIN_END, ROUTE, ROUTE_WARPS, ROUTE_WARP_LIST, ROUTE_WARP_COST,
                ROUTE_COST, LEARN_TRAVEL, ROUTE_AGE, ROUTE_AGE_FREE, ROUTE_AGE_DOUBLE,
                ROUTE_WARP_MIN, ROUTE_GAIN, ROUTE_MIN_GAIN, CHAIN_END_LAST, IGNORE_HEIGHT,
                WarpSuggest.LEARNED, WarpSuggest.LANDINGS))
            context.own(settings.onChange(setting, ignored -> configure()));
        context.own(values.observe(WarpSuggest.LOCKS, ignored -> configure()));
        loadTimes();
        restoreChains();
    }

    /** Once per game start and profile. A lobby change keeps the chains in memory. */
    private void restoreChains() {
        if (kept.profile == null || kept.profile.equals(kept.restored)) return;
        kept.restored = kept.profile;
        if (chains.active() > 0) return;
        chains.restore(travel.label("chains").orElse(""), clock.millis());
        if (chains.active() > 0) refresh();
    }

    private void saveChains() {
        if (kept.profile != null) travel.setLabel("chains", chains.encode());
    }

    private void loadTimes() {
        times = TravelTimes.decode(travel.label("times").orElse("")).over(HubTerrain.hub());
        publishTimes();
        configure();
    }

    private void publishTimes() {
        if (times.flights() >= 5) speed.set(Math.round(1 / times.rate()));
        else speed.clear();
        long total = times.trips();
        if (total > 0) trips.set(total);
        else trips.clear();
    }

    private void abortTrip() {
        trip.abort();
        if (sampling != null) sampling.close();
        sampling = null;
    }

    private void travelDig(Vec3 at, long now, boolean more) {
        var done = trip.finish(at, now);
        abortTrip();
        if (!settings.get(LEARN_TRAVEL) || values.get(DianaRare.DISTANCE).orElse(Long.MAX_VALUE) <= 20) return;
        if (done != null) {
            if (done.warpId() == null) times.learnFly(done.seconds(), done.from(), at);
            else times.learnWarp(done.warpId(), done.seconds(), done.landing(), at);
            travel.setLabel("times", times.encode());
            publishTimes();
        }
        if (more) {
            trip.start(at, now);
            sampling = context.scheduler().every(2, this::sample);
        }
    }

    private void sample() {
        long now = clock.millis();
        if (!trip.open(now)) {
            abortTrip();
            return;
        }
        Vec3 feet = position.feet().orElse(null);
        if (feet != null) trip.sample(feet, now, warpPoints);
    }

    private void configure() {
        if (!settings.get(LEARN_TRAVEL)) abortTrip();
        boolean time = settings.get(ROUTE_COST).equals("time");
        rules = new BurrowRoute.Rules(settings.get(IGNORE_HEIGHT), settings.get(ROUTE_WARP_COST),
                settings.get(ROUTE_WARP_MIN), settings.get(ROUTE_GAIN), settings.get(ROUTE_MIN_GAIN),
                settings.get(CHAIN_END_LAST), 30, time ? times : null, settings.get(ROUTE_AGE_FREE).intValue(),
                time && settings.get(ROUTE_AGE) ? settings.get(ROUTE_AGE_DOUBLE).intValue() : 0);
        var book = LandingBook.load(settings, warps);
        book.manual(settings.get(WarpSuggest.LANDINGS));
        // A warp the player types counts too, or it would pass for a very fast flight.
        warpPoints = HubLandings.all(book);
        landings = settings.get(ROUTE_WARPS) ? HubLandings.usable(settings.get(ROUTE_WARP_LIST), book) : List.of();
        refresh();
    }

    private boolean active() {
        return Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("hub")
                && values.get(RITUAL).orElse(true);
    }

    private boolean guessing() { return settings.get(GUESS) && particles.sentAvailable(); }

    private void counted(int index, int length, Vec3 at, long now) {
        if (index < 1 || index > length || length < 2) return;
        var dig = chains.dug(index, length, at, now);
        saveChains();
        Triggers triggers = context.service(Triggers.class);
        triggers.fire(CHAIN_DUG, Map.of("index", index, "length", length, "active", dig.active(), "started", dig.started()));
        if (dig.finished()) {
            triggers.fire(CHAIN_FINISHED, Map.of("length", length, "minutes", dig.minutes(), "active", dig.active()));
            notice("Chain done");
            reminder.finish(length);
        }
    }

    private String recommendSpade() {
        if (!active() || values.get(CAST_FROM).isPresent()) return null;
        Vec3 player = position.feet().orElse(null);
        if (player == null) return null;
        // Refresh once at the deadline so disproven guesses and expired markers no longer count.
        refresh();
        if (values.get(CAST_FROM).isPresent() || guesser.hint(clock.millis())) return null;
        if (chains.active() > 0 && values.get(NEXT).isPresent()) return null;
        long range = settings.get(SPADE_DISTANCE);
        var marked = tracker.burrows();
        for (Burrow b : marked) if (b.centre().distanceTo(player) <= range) return null;
        if (guesser.within(player, range)) return null;
        if (settings.get(CAST_ADVICE)) {
            String place = advice.place(player, marked.stream().map(Burrow::centre).toList(), landings);
            if (place != null && !place.equals(SpadeAdvice.HERE)) return "cast from " + placeName(place);
        }
        return "use your spade";
    }

    private void identify(String id) {
        // Alpha copies the profile with its id, but not its burrows.
        String key = (values.get(SkyblockValues.ALPHA).orElse(false) ? "alpha-" : "") + id;
        if (kept.profile != null && !kept.profile.equals(key)) clearSession();
        kept.profile = key;
    }

    private void clearSession() {
        forget();
        refresh();
    }

    private void forget() {
        leave();
        chains.clear();
        tracker.reset();
        guesser.reset();
    }

    private void guessAlert(long blocks) {
        notice((guesser.arrow() ? "Arrow guess " : "Spade guess ") + blocks + " m");
    }

    private void notice(String message) {
        long now = clock.millis();
        if (!settings.get(ALERT) || now - lastNotice < 2000) return;
        lastNotice = now;
        Alerts alerts = context.service(Alerts.class);
        alerts.asked(message, 2);
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
    }

    /** Ends everything that runs. Burrows, guesses and chains stay for the next lobby. */
    private void leave() {
        reminder.reset();
        faces.clear();
        abortTrip();
        chains.forgetLobby();
        advice.reset();
        castFrom.clear();
        Arrays.fill(routeSteps, null);
        if (expiry != null) expiry.close();
        expiry = null;
        guesser.leave();
        if (watch != null) watch.close();
        if (timer != null) timer.close();
        if (widget != null) widget.close();
        watch = timer = widget = null;
        hint = null;
        stopLandingWatch();
        route.reset();
        baseline = true;
        suggestions.clear();
        scanOrigin = null;
        since = putAway = -1;
        lastNotice = -2000;
        tracker.leave();
        pending.clear();
        notified.clear();
    }

    /**
     * Without the spade in hand only your own way changes anything. So three blocks, for which the route
     * holds anyway, or a second pass between looks.
     */
    private void pulse() {
        boolean quiet = since < 0 && watch == null && !guesser.watching() && scanOrigin != null;
        if (quiet && ++skipped < 5) {
            Vec3 feet = position.feet().orElse(null);
            if (feet != null && feet.distanceTo(scanOrigin) < 3) return;
        }
        refresh();
    }

    private void refresh() {
        skipped = 0;
        if (!active()) {
            // Without the perk there are no burrows. On another island they wait.
            if (values.get(RITUAL).orElse(true)) leave();
            else forget();
            count.clear();
            publishStep(null);
            known.clear();
            start.clear();
            mob.clear();
            treasure.clear();
            next.clear();
            distance.clear();
            arrow = null;
            arrowRange.clear();
            clearRoute();
            draw(List.of(), null);
            return;
        }
        long now = clock.millis();
        boolean held = values.get(SkyblockValues.HELD_ITEM).filter(SpadeCheck::spade).isPresent();
        if (held && since < 0) since = now;
        if (!held && since >= 0) {
            since = -1;
            putAway = now;
        }
        boolean grace = putAway >= 0 && now - putAway < 3000;
        boolean available = particles.available();
        if (available && (held || grace)) {
            if (watch == null) watch = particles.watch(BurrowParticles.ALL);
        } else if (watch != null) {
            watch.close();
            watch = null;
        }
        Vec3 player = position.feet().orElse(null);
        scanOrigin = player;
        if (player != null) {
            flush(player);
            for (Event event : tracker.expire(player, available ? since : -1, now)) cleared(event);
        }
        List<Burrow> all = tracker.burrows();
        if (all.size() > MARKED) all = all.subList(all.size() - MARKED, all.size());
        chains.expire(now); // before the guesses, which end with their chain
        if (!settings.get(ARROW)) guesser.disableArrow();
        boolean allChains = settings.get(CAST_ADVICE) && settings.get(ALL_CHAINS);
        guesser.collect(allChains);
        boolean collecting = allChains && advice.collects();
        if (guessing()) guesser.refresh(all, player, since, now);
        else guesser.reset();
        List<Burrow> guesses = guesser.stops();
        boolean failed = guesser.hint(now);
        // Never before the cast in the air has had its answer.
        int open = all.size() + (collecting ? guesses.size() : 0);
        String place = !held || player == null || !settings.get(CAST_ADVICE) || !guessing()
                || guesser.watching() || open >= BurrowChains.MAX_CHAINS
                || !collecting && !advice.useful(all.isEmpty() && guesses.isEmpty()) ? null
                : advice.place(player, (collecting ? Stream.concat(all.stream(), guesses.stream()) : all.stream())
                        .map(Burrow::centre).toList(), landings);
        if (place == null) castFrom.clear();
        else castFrom.set(place);
        arrow = player == null ? null : guesser.arrowAt(player, now);
        if (arrow == null) arrowRange.clear();
        else arrowRange.set(arrow.band().value);
        boolean needed = failed || arrow != null || watch != null || !all.isEmpty() || !guesses.isEmpty() || guesser.watching();
        if (needed && timer == null) timer = context.scheduler().every(4, this::pulse);
        if (!needed && timer != null) {
            timer.close();
            timer = null;
        }
        long starts = 0, mobs = 0, treasures = 0;
        for (var b : all) {
            switch (b.kind()) {
                case START -> starts++;
                case MOB -> mobs++;
                case TREASURE -> treasures++;
                case UNKNOWN -> { }
            }
        }
        known.set((long) all.size());
        start.set(starts);
        mob.set(mobs);
        treasure.set(treasures);
        if (!guesses.isEmpty()) {
            var both = new ArrayList<Burrow>(all.size() + guesses.size());
            both.addAll(all);
            both.addAll(guesses);
            all = both;
        }
        chains.prune(all, now);
        if (chains.active() == 0) count.clear();
        else count.set((long) chains.active());
        if (expiry != null) expiry.close();
        expiry = null;
        if (!needed && chains.active() > 0)
            expiry = context.scheduler().after((int) Math.max(1, (chains.nextExpiry() - now + 49) / 50), this::refresh);
        List<Burrow> stops = all;
        List<Burrow> order = List.of();
        if (player == null || all.isEmpty()) {
            route.reset();
            clearRoute();
        } else {
            for (int i = 0; i < all.size(); i++) {
                var step = chains.stepAt(all.get(i), stops);
                ends[i] = step != null && step.end();
            }
            var plan = route.plan(all, ends, guesser.radius(), player, landings, rules,
                    settings.get(ROUTE).equals("nearest"), now);
            publishRoute(plan, player);
            order = plan.order();
            int max = settings.get(MAX_MARKERS).intValue();
            if (order.size() > max) order = order.subList(0, max);
        }
        Arrays.fill(routeSteps, null);
        for (int i = 0; i < order.size(); i++) routeSteps[i] = chains.stepAt(order.get(i), stops);
        publishStep(routeSteps[0]);
        if (order.isEmpty()) {
            next.clear();
            distance.clear();
        } else {
            Burrow first = order.getFirst();
            next.set(first.kind().value);
            distance.set(Math.round(first.centre().distanceTo(player)));
        }
        if (held && settings.get(OPEN_FACES) && !all.isEmpty() && !rare()) {
            var markers = order;
            faces.refresh(all, player, guesser.radius(), b -> {
                var step = chains.stepAt(b, stops);
                return colour(b.kind(), step != null && step.end());
            }, () -> draw(markers, player));
        } else faces.clear();
        draw(order, player);
        // The marks in the world carry number, kind, step and distance. The card is up when they cannot tell what to do.
        boolean speaks = !MarkStyle.named(settings.get(MARK)) || failed || !available || (order.isEmpty() || collecting) && values.get(CAST_FROM).isPresent();
        updateWidget(settings.get(HUD) && (failed || held || !all.isEmpty() || (grace && chains.active() == 0)), speaks,
                failed ? "Use the spade" : !available ? "Spade particles cannot be read" : !held && all.isEmpty() ? "Hold the spade to scan" : "");
    }

    private void stopLandingWatch() {
        if (landingWatch != null) landingWatch.close();
        landingWatch = null;
    }

    // Withdraw the command value on the first tick at the landing, between normal route refreshes.
    private void checkLanding() {
        Vec3 feet = position.feet().orElse(null);
        if (feet == null || feet.distanceTo(suggestedLanding) <= 3) refresh();
    }

    private void clearRoute() {
        stopLandingWatch();
        stops.clear();
        length.clear();
        seconds.clear();
        savingSeconds.clear();
        warp.clear();
        saving.clear();
        firstWarp = null;
    }

    private void publishRoute(BurrowRoute.Plan plan, Vec3 player) {
        if (plan.order().size() < 2) {
            clearRoute();
            return;
        }
        stops.set((long) plan.order().size());
        length.set(Math.round(rules.blocks(plan.length(), plan.order().size())));
        if (rules.costs() != null) seconds.set(Math.round(plan.length()));
        else seconds.clear();
        firstWarp = plan.firstWarp();
        boolean silent = baseline;
        baseline = false;
        if (firstWarp == null) {
            stopLandingWatch();
            warp.clear();
            saving.clear();
            savingSeconds.clear();
            return;
        }
        Burrow first = plan.order().getFirst();
        double fly = WarpPlanner.distance(player, first.centre(), rules.ignoreHeight());
        double saved = fly + guesser.radius(first)
                - rules.blocks(plan.firstLegCost(), 1);
        long gain = Math.round(saved);
        if (rules.costs() != null) savingSeconds.set(Math.round(saved * rules.rate()));
        else savingSeconds.clear();
        for (int i = 0; i < landings.size(); i++) {
            if (landings.get(i).id().equals(firstWarp)) suggestedLanding = landings.get(i).point();
        }
        if (landingWatch == null) landingWatch = context.scheduler().every(1, this::checkLanding);
        warp.set(firstWarp);
        saving.set(gain);
        if (suggestions.add(first.id() + "/" + firstWarp) && !silent) {
            context.service(Triggers.class).fire(WARP_SUGGESTED, Map.of("warp", firstWarp, "kind", first.kind().value,
                    "saving", gain, "distance", Math.round(first.centre().distanceTo(player))));
        }
    }

    private void publishStep(BurrowChains.Step step) {
        if (step == null) {
            nextStep.clear();
            nextLength.clear();
            nextEnd.clear();
        } else {
            nextStep.set((long) step.step());
            nextLength.set((long) step.length());
            nextEnd.set(step.end());
        }
    }

    private void particle(ParticleSeen event) {
        if (watch == null || !BurrowParticles.ALL.contains(event.type())) return;
        // Sample feet on refresh. The platform allocates a position for every feet() call.
        if (scanOrigin == null || guesser.excludes(event)) return;
        change(tracker.particle(event.type(), event.position(), scanOrigin, event.atMillis()), scanOrigin);
    }

    private void change(Event event, Vec3 player) {
        if (event == null) return;
        Burrow b = event.burrow();
        // Let the rest of this puff supply a kind before announcing a plain burrow.
        if (b.kind() == BurrowKind.UNKNOWN && event.reason() == null) {
            if (guesser.near(b)) refresh();
            pending.add(b.id());
            return;
        }
        if (event.reason() != null) {
            if (pending.remove(b.id())) found(b, player, false);
            cleared(event);
        } else if (event.from() == null || event.from() == BurrowKind.UNKNOWN) {
            found(b, player, !pending.remove(b.id()) && event.from() != null);
        }
        refresh();
    }

    private void flush(Vec3 player) {
        if (pending.isEmpty()) return;
        for (var b : tracker.burrows()) if (pending.remove(b.id())) found(b, player, false);
    }

    private static Map<String, Object> fields(Burrow b) {
        return new HashMap<>(Map.of("kind", b.kind().value, "x", b.x(), "y", b.y(), "z", b.z()));
    }

    private void found(Burrow b, Vec3 player, boolean upgraded) {
        var fields = fields(b);
        fields.put("distance", Math.round(b.centre().distanceTo(player)));
        var step = chains.stepAt(b);
        if (step != null) fields.put("step", step.step());
        if (upgraded) fields.put("from", "unknown");
        context.service(Triggers.class).fire(FOUND, fields);
        long now = clock.millis();
        if (settings.get(ALERT) && now - lastNotice >= 2000 && notified.add(b.id())) {
            lastNotice = now;
            Alerts alerts = context.service(Alerts.class);
            alerts.asked(b.kind() == BurrowKind.UNKNOWN ? "Burrow found" : b.kind().word + " burrow found", 2);
            if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
        }
    }

    private void cleared(Event event) {
        notified.remove(event.burrow().id());
        if (!suggestions.isEmpty()) {
            String prefix = event.burrow().id() + "/";
            suggestions.removeIf(key -> key.startsWith(prefix));
        }
        var fields = fields(event.burrow());
        fields.put("reason", event.reason());
        context.service(Triggers.class).fire(CLEARED, fields);
    }

    private void focus() {
        if (settings.get(RARE_FOCUS)) refresh();
    }

    /** Whether a rare mob is about, near or called by somebody, and burrows have to wait for it. */
    private boolean rare() {
        return settings.get(RARE_FOCUS) && (values.get(DianaRare.KIND).isPresent() || values.get(DianaShare.NEAREST).isPresent());
    }

    /** The spade leaves no trail at Hypixel's low particle setting, which looks like a broken guess. */
    private void silentCasts() {
        boolean[] told = PARTICLES_TOLD.of(values);
        if (told[0] || !settings.get(PARTICLE_HINT)) return;
        told[0] = true;
        context.service(Alerts.class).line("No spade particles · try /pq extreme", 5);
    }

    private void draw(List<Burrow> order, Vec3 player) {
        if (rare()) order = List.of();
        List<Shape> output = new ArrayList<>(3 * order.size() + 1);
        boolean walls = MarkStyle.throughWalls(settings.get(MARK));
        int number = 0;
        for (Burrow b : order) {
            number++;
            var step = routeSteps[number - 1];
            int colour = colour(b.kind(), step != null && step.end());
            Vec3 top = b.centre();
            boolean guess = b.kind() == BurrowKind.GUESS;
            int radius = guesser.radius(b);
            if (settings.get(OUTLINE)) {
                Box box = radius > 0 ? Box.around(top, 2 * radius, 0) : Box.block(b.x(), b.y(), b.z());
                output.add(new Shape.Outline(guess ? box : box.grow(.02), colour,
                        !guess && settings.get(FILLED) && !faces.covered(b), walls));
            }
            if (settings.get(BEAMS) && (number == 1 || settings.get(BEAMS_ALL)) && top.distanceTo(player) > settings.get(BEAM_DISTANCE))
                output.add(new Shape.Beam(top, colour));
            if (MarkStyle.named(settings.get(MARK))) {
                String label = (settings.get(NUMBERS) ? number + " · " : "") + b.kind().word;
                if (guess) label += guesser.suffix(b);
                if (step != null && settings.get(CHAIN_STEP)) label += " · " + step.step() + "/" + step.length();
                if (radius > 0) label += " · within " + radius + " m";
                if (faces.stepAside(b)) label += " · step aside";
                output.add(new Shape.Label(top.add(0, 1.5, 0), label, colour, walls, true));
            }
            if (number == 1 && settings.get(LINE))
                output.add(new Shape.Guide(top, false, colour, walls));
            if (guess && settings.get(OUTLINE) && settings.get(ARROW_OTHERS))
                for (var other : guesser.others(b)) output.add(new Shape.Outline(
                        Box.block(other.x(), other.y(), other.z()).grow(.02), OTHER_COLOUR, false, false));
        }
        if (arrow != null && settings.get(ARROW_WORDS) && !rare())
            output.add(new Shape.Label(arrow.top(), arrow.band().words, colour(BurrowKind.GUESS, false), false, false));
        if (!drawn.equals(output)) {
            drawn = List.copyOf(output);
            shapes.set(drawn);
        }
    }

    private int colour(BurrowKind kind, boolean end) {
        var key = end && settings.get(CHAIN_END) ? COLOR_CHAIN_END : switch (kind) {
            case START -> COLOR_START;
            case MOB -> COLOR_MOB;
            case TREASURE -> COLOR_TREASURE;
            case UNKNOWN -> COLOR_UNKNOWN;
            case GUESS -> GUESS_COLOR;
        };
        return ColorCode.of(settings.get(key), key);
    }

    private void updateWidget(boolean visible, boolean speaks, String message) {
        if (visible == (widget != null) && message.equals(hint) && speaks == up) return;
        if (widget != null) widget.close();
        up = speaks;
        hint = message;
        widget = visible ? context.service(Hud.class).add(HudWidget.builder("world.diana_burrows")
                .name("Diana's burrows").happening(reader -> speaks).content(this::card)
                .preview(KNOWN, 2L).preview(START, 1L).preview(MOB, 0L).preview(TREASURE, 1L)
                .preview(NEXT, "treasure").preview(DISTANCE, 12L).build()) : null;
    }

    /** The place alone: the command is on the key for suggested warps (Marc, 2026-12-28). */
    private static String placeName(String warp) {
        return WarpList.BUNDLED.resolve(warp).map(WarpList.Warp::name).orElse(warp);
    }

    private Element card(ValueReader reader) {
        var rows = new ArrayList<Element>();
        long blocks = reader.get(DISTANCE).orElse(Long.MAX_VALUE);
        Tone tone = blocks <= 4 ? Tone.SUCCESS : Tone.NEUTRAL;
        reader.get(NEXT).ifPresent(value -> {
            String suffix = settings.get(CHAIN_STEP) && reader.get(CHAIN_NEXT_STEP).isPresent()
                    ? " " + reader.get(CHAIN_NEXT_STEP).orElseThrow() + "/" + reader.get(CHAIN_NEXT_LENGTH).orElseThrow() : "";
            for (var kind : BurrowKind.values())
                if (kind.value.equals(value)) rows.add(Ui.row(kind.word + suffix, blocks + " m", tone));
        });
        reader.get(ROUTE_STOPS).ifPresent(n -> rows.add(Ui.row("Route",
                n + " stops · " + reader.get(ROUTE_SECONDS).map(TimeText::clock)
                        .orElseGet(() -> reader.get(ROUTE_LENGTH).orElse(0L) + " m"))));
        long starts = reader.get(START).orElse(0L);
        long mobs = reader.get(MOB).orElse(0L);
        long treasures = reader.get(TREASURE).orElse(0L);
        long unknown = reader.get(KNOWN).orElse(0L) - starts - mobs - treasures;
        var counts = new StringJoiner(" · ");
        if (starts > 0) counts.add(starts + " Start");
        if (mobs > 0) counts.add(mobs + " Mob");
        if (treasures > 0) counts.add(treasures + " Treasure");
        if (unknown > 0) counts.add(unknown + " Burrow");
        if (counts.length() > 0) rows.add(Ui.row("Found", counts.toString()));
        reader.get(CHAINS_ACTIVE).ifPresent(n -> rows.add(Ui.row("Chains", n + "/" + BurrowChains.MAX_CHAINS)));
        reader.get(CAST_FROM).ifPresent(place -> rows.add(Ui.row("New burrow",
                place.equals(SpadeAdvice.HERE) ? "Cast here" : "Cast from " + placeName(place), Tone.SUCCESS)));
        if (!hint.isEmpty()) rows.add(Ui.hint(hint));
        return rows.isEmpty() ? Element.EMPTY : Ui.card("Burrows", rows.toArray(Element[]::new));
    }
}
