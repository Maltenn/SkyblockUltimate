package io.github.maltenn.skyblockultimate.features.world.relic;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Activity;
import io.github.maltenn.skyblockultimate.api.skyblock.Doing;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.GuideLines;
import io.github.maltenn.skyblockultimate.api.world.MarkStyle;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.features.world.GuideLine;
import io.github.maltenn.skyblockultimate.features.world.collect.Lead;
import io.github.maltenn.skyblockultimate.features.world.collect.LeadLine;
import io.github.maltenn.skyblockultimate.features.world.relic.RelicCatalog.Relic;
import io.github.maltenn.skyblockultimate.features.world.relic.RelicMarks.Mark;
import java.time.Duration;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

/**
 * The relics of the Spider's Den, ticked off per profile as the game confirms each one. Someone who never clicked a
 * relic only sees a small mark when one is near and in sight; the card and the way to the next come with a click
 * and leave half an hour after the last one, since most visits to the Den are for something else.
 */
@RegisterFeature(id = "world.relics", islands = {"combat_1", "spiders_den"})
public final class Relics implements Feature {
    private static final String PREFIX = "world.relics.";
    public static final Setting<Boolean> MARKERS = Setting.toggle(PREFIX + "markers", true);
    public static final Setting<Long> MAX_MARKERS = Setting.wholeNumber(PREFIX + "max_markers", 3, 1, 28);
    public static final Setting<Boolean> BEAM = Setting.toggle(PREFIX + "beam", true);
    public static final Setting<String> MARK = MarkStyle.place(PREFIX + "mark", MarkStyle.WALLS);
    public static final Setting<Boolean> SHOW_FOUND = Setting.toggle(PREFIX + "show_found", false);
    public static final Setting<Boolean> FIND_LINE = Setting.toggle(PREFIX + "find_line", false);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false);

    static final ValueKey<Long> FOUND = ValueKey.of("world.relics_found", Long.class);
    static final ValueKey<Long> TOTAL = ValueKey.of("world.relics_total", Long.class);
    static final ValueKey<Long> LEFT = ValueKey.of("world.relics_left", Long.class);
    static final ValueKey<Long> UNKNOWN = ValueKey.of("world.relics_unknown", Long.class);
    static final ValueKey<Boolean> DONE = ValueKey.of("world.relics_done", Boolean.class);
    static final ValueKey<Double> DISTANCE = ValueKey.of("world.relic_nearest_distance", Double.class);
    static final Id RELIC_FOUND = Id.of("world.relic_found");
    static final Id ALL_FOUND = Id.of("world.relics_all_found");
    static final Id TRACKER = Id.of("world_relics");
    /** How far marks shine through walls, and how close one has to be before the first click. */
    static final int NEAR = 48;
    static final int PASSING_BY = 24;
    static final long GUIDES = Duration.ofMinutes(30).toMillis();
    /** Until when this profile is looking for relics. */
    private static final Kept<AtomicLong> UNTIL = new Kept<>(AtomicLong::new);

    private FeatureContext context;
    private Settings settings;
    private Tracker tracker;
    private Alerts alerts;
    private PlayerPosition position;
    private String island;
    private RelicMarks marks;
    private Lead<Relic> lead;
    private LeadLine line;
    private GuideLines.Line ground;
    private RelicBook book;
    private Subscription timer;
    private Vec3 previous;
    private Values values;
    private InstantSource clock;
    private AtomicLong until;
    private Doing doing;
    private boolean guiding;
    private ValuePublisher<Long> found, total, left, unknown;
    private ValuePublisher<Boolean> done;
    private ValuePublisher<Double> distance;
    private ValuePublisher<RelicCard> card;

    @Override
    public void activate(FeatureContext context) {
        if (RelicCatalog.BUNDLED.isEmpty()) return;
        this.context = context;
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(TRACKER);
        alerts = context.service(Alerts.class);
        position = context.service(PlayerPosition.class);
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        doing = context.service(Doing.class);
        UNTIL.open(context);
        // Waypoints are kept under the live name of the island.
        island = values.get(SkyblockValues.ISLAND).orElse("combat_1");
        marks = context.own(new RelicMarks(context));
        lead = new Lead<>(context.service(WalkedPaths.class), settings, Relic::center, Relic::distance, false);
        line = new LeadLine(context);
        ground = context.own(context.service(GuideLines.class).join(context.featureId(),
                GuideLines.Rank.STARTED, () -> refresh(true)));
        found = context.own(values.publish(FOUND));
        total = context.own(values.publish(TOTAL));
        left = context.own(values.publish(LEFT));
        unknown = context.own(values.publish(UNKNOWN));
        done = context.own(values.publish(DONE));
        distance = context.own(values.publish(DISTANCE));
        card = context.own(values.publish(RelicCard.CARD));
        context.own(context.service(Hud.class).add(RelicCard.widget()));
        context.own(this::stop);
        load();
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> load()));
        for (var setting : List.of(MARKERS, MAX_MARKERS, BEAM, SHOW_FOUND))
            context.own(settings.onChange(setting, ignored -> refresh(true)));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), RelicPatterns.FOUND, m -> find(m.number("found"), m.number("total"))));
        context.own(chat.on(context.featureId(), RelicPatterns.ALREADY, m -> confirm(false)));
        context.own(chat.on(context.featureId(), RelicPatterns.ALL_FOUND, m -> confirm(true)));
        context.own(context.service(ModCommands.class).add(context.featureId(), "relics", new ModCommands.Command() {
            @Override public String run(String input) { return command(input); }
            @Override public List<String> suggest(String typed) { return List.of("all", "none"); }
        }));
        context.own(doing.onChange(this::picked));
        picked();
    }

    private void load() {
        until = UNTIL.of(values);
        lead.clear();
        book = RelicBook.restore(RelicCatalog.BUNDLED, tracker.label("found").orElse(""), tracker.label("count").orElse(""));
        refresh(true);
    }

    /** @param clear the player asked, or it is not the first: one relic may be picked up on the way to something else */
    private void look(boolean clear) {
        boolean again = clock.millis() < until.get();
        until.set(clock.millis() + GUIDES);
        doing.did(Activity.SOULS, clear || again ? Doing.SURE : Doing.LIKELY);
        save();
    }

    private boolean asked() {
        return doing.picked().filter(Activity.SOULS::equals).isPresent();
    }

    private void picked() {
        if (asked() && clock.millis() >= until.get()) look(true);
    }

    private void save() {
        label("found", book.places());
        label("count", book.count());
        refresh(true);
    }

    private void label(String key, String value) {
        if (tracker.label(key).orElse("").equals(value)) return;
        if (value.isEmpty()) tracker.removeLabel(key);
        else tracker.setLabel(key, value);
    }

    private void find(long gameFound, long gameTotal) {
        boolean before = book.done();
        Optional<Relic> hit = book.find(position.feet(), gameFound, gameTotal);
        look(false);
        Map<String, Object> fields = new HashMap<>(Map.of("index", hit.map(r -> (long) r.index()).orElse(0L),
                "found", (long) book.found(), "total", (long) book.total(), "left", (long) book.left()));
        hit.ifPresent(r -> {
            fields.put("x", (long) r.x());
            fields.put("y", (long) r.y());
            fields.put("z", (long) r.z());
        });
        context.service(Triggers.class).fire(RELIC_FOUND, Map.copyOf(fields));
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
        if (!complete(before) && settings.get(FIND_LINE)) alerts.asked("Relic " + book.found() + "/" + book.total(), 3);
    }

    /** The game says we have this relic, or all of them. That is no news, it only corrects the list. */
    private void confirm(boolean all) {
        boolean before = book.done();
        if (all) book.all();
        else book.tick(position.feet());
        look(false);
        complete(before);
    }

    private boolean complete(boolean before) {
        if (before || !book.done()) return false;
        context.service(Triggers.class).fire(ALL_FOUND, Map.of("total", (long) book.total()));
        if (settings.get(FIND_LINE)) alerts.asked("All relics found", 3);
        return true;
    }

    private String command(String input) {
        switch (input.toLowerCase(Locale.ROOT)) {
            case "" -> { }
            case "all" -> book.all();
            case "none" -> book.none();
            default -> throw new IllegalArgumentException("/sbu relics all ticks off every relic, /sbu relics none starts over");
        }
        // What is typed is newer than what was picked before.
        if (doing.picked().isPresent() && !asked()) doing.pick(Optional.empty());
        look(true);
        return book.found() + " of " + book.total() + " relics found";
    }

    private void refresh(boolean force) {
        if (force) {
            found.set((long) book.found());
            total.set((long) book.total());
            left.set((long) book.left());
            unknown.set((long) book.unknown());
            done.set(book.done());
            if (book.done()) stop();
            else if (timer == null) {
                var looks = context.scheduler().every(20, () -> refresh(false));
                var steps = context.scheduler().every(10, this::step);
                timer = () -> {
                    looks.close();
                    steps.close();
                };
            }
        }
        boolean guided = guiding;
        guiding = (book.started() || asked()) && !book.done() && clock.millis() < until.get();
        Vec3 feet = book.done() ? null : position.feet().orElse(null);
        if (!force && guided == guiding && Objects.equals(feet, previous)) return;
        previous = feet;
        List<Relic> ahead = List.of();
        if (feet == null) lead.rest();
        else {
            var missing = book.missing(feet, Integer.MAX_VALUE);
            // Another guide leads: the marks stay, our line waits.
            if (draws() && ground.waits()) lead.pause(feet, missing);
            else lead.choose(feet, missing, true);
            ahead = lead.marked(missing, settings.get(MAX_MARKERS).intValue());
        }
        follow();
        Double away = ahead.isEmpty() ? null : ahead.getFirst().distance(feet);
        if (away == null) distance.clear();
        else distance.set(Math.round(away * 10) / 10.0);
        if (guiding)
            card.set(new RelicCard(book.found(), book.total(), book.unknown(), away == null ? null : Math.round(away)));
        else card.clear();
        marks.show(island, settings.get(MARKERS) ? marks(feet, ahead) : List.of());
    }

    /** Also while the player stands still: ways load in the background. */
    private void follow() {
        Vec3 feet = draws() ? position.feet().orElse(null) : null;
        var way = lead.follow(feet, feet != null);
        if (feet == null) ground.rest();
        else ground.lead(!way.isEmpty() || ground.leads() && lead.there(feet));
        line.show(way, RelicMarks.COLOR);
    }

    private boolean draws() { return guiding && settings.get(MARKERS); }

    private void step() {
        follow();
        if (lead.news()) refresh(true);
    }

    private List<Mark> marks(Vec3 feet, List<Relic> ahead) {
        List<Mark> next = new ArrayList<>();
        for (Relic relic : ahead) {
            double away = relic.distance(feet);
            if (guiding || away <= PASSING_BY)
                next.add(new Mark(relic, false, guiding, away <= NEAR, guiding && next.isEmpty() && settings.get(BEAM)));
        }
        if (settings.get(SHOW_FOUND)) book.known().forEach(r -> next.add(new Mark(r, true, false, false, false)));
        return next;
    }

    private void stop() {
        if (timer != null) timer.close();
        timer = null;
    }
}
