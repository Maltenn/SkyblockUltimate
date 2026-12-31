package io.github.maltenn.skyblockultimate.features.world.fairy;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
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
import io.github.maltenn.skyblockultimate.features.world.fairy.FairySoulData.Pos;
import java.time.InstantSource;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

@RegisterFeature(id = "world.fairy_souls")
public final class FairySouls implements Feature {
    private static final String PREFIX = "world.fairy_souls.";
    public static final Setting<Boolean> HUNTING_ONLY = Setting.toggle(PREFIX + "hunting_only", true);
    public static final Setting<Boolean> MARKERS = Setting.toggle(PREFIX + "markers", true);
    public static final Setting<Boolean> ROUTE = Setting.toggle(PREFIX + "route", true);
    public static final Setting<Long> ROUTE_LENGTH = Setting.wholeNumber(PREFIX + "route_length", 1, 1, 10).onlyIf(ROUTE);
    public static final Setting<Long> MAX_MARKERS = Setting.wholeNumber(PREFIX + "max_markers", 3, 1, 40).onlyIf(MARKERS);
    public static final Setting<String> MARK = MarkStyle.place(PREFIX + "mark", MarkStyle.WALLS).onlyIf(MARKERS);
    public static final Setting<Long> THROUGH_WALLS_RANGE = Setting.wholeNumber(PREFIX + "through_walls_range", 48, 0, 200).onlyIf(MARK, MarkStyle.WALLS, MarkStyle.BOTH);
    public static final Setting<Boolean> SHOW_FOUND = Setting.toggle(PREFIX + "show_found", false);
    public static final Setting<Boolean> GUIDE_MARKS = Setting.toggle(PREFIX + "guide_marks", true);
    public static final Setting<Boolean> FIND_LINE = Setting.toggle(PREFIX + "find_line", false);
    public static final Setting<String> IMPORT = Setting.text(PREFIX + "import", "");
    public static final Setting<Boolean> FOUND_HERE = Setting.toggle(PREFIX + "found_here", false);
    public static final Setting<Boolean> RESET = Setting.toggle(PREFIX + "reset", false);

    static final ValueKey<Long> FOUND = ValueKey.of("world.fairy_souls_island_found", Long.class);
    static final ValueKey<Long> TOTAL = ValueKey.of("world.fairy_souls_island_total", Long.class);
    static final ValueKey<Long> MISSING = ValueKey.of("world.fairy_souls_island_missing", Long.class);
    /** The missing ones on this island, "x,y,z" with a space between two. Empty once all are found. */
    static final ValueKey<String> LEFT = ValueKey.of("world.fairy_souls_left", String.class);
    static final ValueKey<Long> OVERALL = ValueKey.of("world.fairy_souls_found", Long.class);
    static final ValueKey<Double> DISTANCE = ValueKey.of("world.fairy_souls_next_distance", Double.class);
    static final ValueKey<String> NEXT = ValueKey.of("world.fairy_souls_next", String.class);
    static final ValueKey<String> STATUS = ValueKey.of("world.fairy_souls_status", String.class);
    static final Id FIND = Id.of("world.fairy_soul_found");
    static final Id COMPLETE = Id.of("world.fairy_souls_island_complete");
    /** Of the foraging module: a search on the Safari is over in minutes, so the hunt waits for it. */
    static final ValueKey<Boolean> HIDEYHO = ValueKey.of("foraging.hideyho_searching", Boolean.class);
    private static final String LABEL = "fairy_souls";
    /** A soul hunt goes over many islands, and every warp restarts the feature. */
    private static final Kept<SoulHunt> HUNT = new Kept<>(SoulHunt::new);

    private final CompletableFuture<FairySoulData> loading;
    private final ArrayDeque<SoulMatcher> clicks = new ArrayDeque<>();
    private FeatureContext context;
    private Settings settings;
    private Values values;
    private InstantSource clock;
    private Tracker tracker;
    private FairySoulShapes shapes;
    private FairySoulData data;
    private String island;
    private String profile;
    private List<Pos> points;
    private SoulBook book;
    private List<Pos> route = List.of();
    /** The round the route follows. */
    private List<Pos> round = List.of();
    /** Where the line leads. A place the player went to and left without a find comes last. */
    private Lead<Pos> lead;
    /** While the player hunts, and for a line that is there on every visit because they want it so. */
    private GuideLines.Line hunting, always;
    private Vec3 origin;
    private Vec3 previousFeet;
    private Subscription chat, timer;
    private SoulHunt hunt;
    private Doing doing;
    private boolean active, draws, hunts;
    private FairySoulCard shown;
    /** The line about Tia in the guide and on the level task, or none. */
    private TooltipLine ready;
    private ValuePublisher<Long> found, total, missing, overall;
    private ValuePublisher<String> next, status, places;
    private ValuePublisher<Double> distance;
    private ValuePublisher<FairySoulCard> card;

    public FairySouls() { this(FairySoulData.bundled()); }
    FairySouls(CompletableFuture<FairySoulData> loading) { this.loading = loading; }

    @Override public void activate(FeatureContext context) {
        this.context = context;
        values = context.service(Values.class);
        hunt = HUNT.open(context);
        island = Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
        status = context.own(values.publish(STATUS));
        clock = context.service(InstantSource.class);
        context.own(this::stop);
        context.own(values.observe(SkyblockValues.ISLAND, mode -> {
            stop();
            island = Islands.id(mode.orElse(""));
            if (book != null) enter();
            else if (data == null) listen();
        }));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            boolean firstId = profile == null && id.isPresent();
            if (!firstId) clicks.clear();
            if (book != null) {
                var provisional = book;
                loadProfile();
                if (firstId) {
                    book.adopt(provisional);
                    save();
                }
                origin = null;
                lead.clear();
                shapes.clear();
                refresh(true);
            } else profile = id.orElse(null);
        }));
        context.on(ProfileChanged.class, change -> {
            if (change.previous().isPresent() && profile == null) {
                clicks.clear();
                if (book != null) {
                    book = new SoulBook();
                    tellTia();
                    HUNT.forget(values);
                    hunt = HUNT.of(values);
                    origin = null;
                    lead.clear();
                    refresh(true);
                }
            }
        });
        if (!loading.isDone()) listen();
        awaitData();
    }

    private void listen() {
        if (chat != null || island.equals("dungeon") || island.equals("kuudras_hollow")) return;
        var patterns = context.service(ChatPatterns.class);
        var fresh = patterns.on(context.featureId(), FairySoulPatterns.NEW, ignored -> click(true));
        var duplicate = patterns.on(context.featureId(), FairySoulPatterns.ALREADY, ignored -> click(false));
        chat = () -> {
            fresh.close();
            duplicate.close();
        };
    }

    private void stop() {
        clicks.clear();
        if (chat != null) chat.close();
        if (timer != null) timer.close();
        chat = timer = null;
    }

    private void enter() {
        points = data.on(island);
        lead.clear();
        origin = null;
        shapes.clear();
        if (points.isEmpty()) {
            stop();
            rest();
            found.clear();
            total.clear();
            missing.clear();
            overall.clear();
            places.clear();
            next.clear();
            distance.clear();
            card.clear();
            return;
        }
        listen();
        refresh(true);
        resolve();
        var looks = context.scheduler().every(20, () -> refresh(false));
        var steps = context.scheduler().every(10, this::follow);
        timer = () -> {
            looks.close();
            steps.close();
        };
    }

    private void awaitData() {
        if (!loading.isDone()) {
            context.scheduler().after(1, this::awaitData);
            return;
        }
        data = loading.join();
        points = data.on(island);
        status.set(data.islands().isEmpty() ? "No soul data" : "NEU " + data.revision() + ", skipped " + data.skipped());
        if (data.islands().isEmpty()) {
            stop();
            return;
        }
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(Id.of("world_fairy_souls"));
        doing = context.service(Doing.class);
        shapes = context.own(new FairySoulShapes(context));
        lead = new Lead<>(context.service(WalkedPaths.class), settings, Pos::center, (p, at) -> Math.sqrt(p.squared(at)), true);
        var lines = context.service(GuideLines.class);
        hunting = context.own(lines.join(context.featureId(), GuideLines.Rank.STARTED, () -> refresh(true)));
        always = context.own(lines.join(context.featureId(), GuideLines.Rank.COLLECTIBLE, () -> refresh(true)));
        found = context.own(values.publish(FOUND));
        total = context.own(values.publish(TOTAL));
        missing = context.own(values.publish(MISSING));
        overall = context.own(values.publish(OVERALL));
        next = context.own(values.publish(NEXT));
        places = context.own(values.publish(LEFT));
        distance = context.own(values.publish(DISTANCE));
        card = context.own(values.publish(FairySoulCard.CARD));
        context.own(context.service(Hud.class).add(FairySoulCard.widget()));
        context.on(TabWidgetChanged.class, change -> change.widget().ifPresent(this::tab));
        context.own(values.observe(HIDEYHO, ignored -> refresh(false)));
        // Every change: live the first items of a menu can arrive a tick before the rest (recording 2026-12-14:
        // ten islands of the guide, then all eighteen).
        context.on(MenuChanged.class, change -> change.menu().ifPresent(this::guide));
        var overlays = context.service(SlotOverlays.class);
        context.own(overlays.addMenuSlots(context.featureId(), (item, menu) -> settings.get(GUIDE_MARKS)
                ? GuideMenuRead.missing(item, menu) : Optional.empty()));
        context.own(context.service(Tooltips.class).addMenu(context.featureId(), (menu, item) -> {
            // She stands in the Hub. The task's own lore ends with the way to her.
            boolean guide = menu.type().equals("fairy_souls") && item.name().equals("Hub");
            boolean task = menu.type().equals("xp_tasks") && item.name().equals("Fairy Souls");
            return ready == null || !guide && !task ? List.of()
                    : List.of(new Tooltips.MenuLine(guide ? 0 : item.lore().size() - 1, ready));
        }));
        // Her exchange pays SkyBlock XP, which the action bar names.
        context.on(SkyblockXpGained.class, gain -> {
            if (!gain.reason().equals("Fairy Souls")) return;
            book.handedMore(gain.gained() / 10 * 5);
            changed();
        });
        for (var setting : List.of(HUNTING_ONLY, MARKERS, ROUTE, ROUTE_LENGTH, MAX_MARKERS,
                THROUGH_WALLS_RANGE, SHOW_FOUND))
            context.own(settings.onChange(setting, ignored -> refresh(true)));
        context.own(settings.onChange(IMPORT, this::applyImport));
        context.own(settings.onChange(FOUND_HERE, enabled -> { if (enabled) action(FOUND_HERE); }));
        context.own(settings.onChange(RESET, enabled -> { if (enabled) action(RESET); }));
        loadProfile();
        enter();
        context.service(SkyblockState.class).tabList().widgets().forEach(this::tab);
        context.service(SkyblockState.class).menu().ifPresent(this::guide);
        context.own(doing.onChange(this::picked));
        picked();
    }

    private void loadProfile() {
        profile = values.get(SkyblockValues.PROFILE_ID).orElse(null);
        book = profile == null ? new SoulBook() : SoulBook.decode(tracker.label(LABEL).orElse(""), data);
        hunt = HUNT.of(values);
        tellTia();
        applyImport(settings.get(IMPORT));
    }

    private void save() {
        if (profile != null) tracker.setLabel(LABEL, book.encode());
        tellTia();
    }

    private void tellTia() {
        var tia = book.tia();
        ready = tia.ready()
                ? new TooltipLine(tia.souls() + " ready for Tia: " + tia.gain(), TooltipLine.GREEN) : null;
    }

    private void action(Setting<Boolean> setting) {
        settings.reset(setting);
        if (points.isEmpty()) return;
        clicks.clear();
        if (setting == RESET) book.reset(island);
        else book.known(island).addAll(points);
        changed();
    }

    private void applyImport(String text) {
        if (profile == null || text.isBlank()) return;
        settings.reset(IMPORT);
        if (book.importProfile(text, profile, data)) {
            status.set("Imported Fairy Souls for this profile");
            context.service(Alerts.class).chat("Fairy Souls imported for this profile");
            note(true);
            changed();
        } else {
            status.set("No matching Fairy Souls for this profile");
            context.service(Alerts.class).chat("No Fairy Souls of this profile in that text. Paste all of found_fairy_souls.json");
        }
    }

    /**
     * The tab line under "Area:" counts the island the player is on (live recording 2026-12-17: 80/81 in the Hub,
     * 12/12 in The End, 19/19 in the Spider's Den), not all of SkyBlock. A list still left from another island is skipped.
     */
    private void tab(TabWidget widget) {
        if (points.isEmpty() || !widget.name().equals("Area")
                || !widget.headerValue().equals(GuideMenuRead.name(island))) return;
        for (String line : widget.lines()) {
            var match = FairySoulPatterns.ISLAND.compiled().matcher(line.strip());
            if (!match.matches() || match.group("found").length() > 4 || match.group("total").length() > 4) continue;
            if (!book.here(island, Integer.parseInt(match.group("found")), Integer.parseInt(match.group("total")),
                    clock.millis(), data)) return;
            save();
            refresh(true);
            return;
        }
    }

    private void guide(Menu menu) {
        GuideMenuRead.handed(menu).ifPresent(souls -> {
            book.handed(souls);
            changed();
        });
        if (!menu.type().equals("fairy_souls") || menu.items().isEmpty()) return;
        var reading = GuideMenuRead.read(menu);
        long now = clock.millis();
        note(true);
        reading.counts().forEach((id, count) -> book.report(id, count, now, data));
        reading.other().ifPresent(book::other);
        status.set("NEU " + data.revision() + ", skipped rows " + data.skipped() + ", guide " + reading.skipped());
        changed();
    }

    private void note(boolean guide) {
        hunt.note(clock.millis(), guide);
        if (hunt.draws(clock.millis())) doing.did(Activity.SOULS, Doing.SURE);
    }

    /** The player says that they look for souls: that is as good as opening the guide. */
    private void picked() {
        if (hunt == null || doing.picked().filter(Activity.SOULS::equals).isEmpty() || hunt.draws(clock.millis())) return;
        hunt.note(clock.millis(), true);
        refresh(true);
    }

    private void changed() {
        save();
        origin = null;
        refresh(true);
    }

    private void click(boolean fresh) {
        if (data != null && points.isEmpty()) return;
        context.service(PlayerPosition.class).feet().ifPresent(feet -> {
            clicks.add(new SoulMatcher(feet, fresh, clock.millis()));
            if (book != null) resolve();
        });
    }

    private void resolve() {
        if (clicks.isEmpty()) return;
        long now = clock.millis();
        clicks.removeIf(click -> {
            if (!click.expired(now)) click.resolve(points, book.known(island), now)
                    .ifPresentOrElse(hit -> find(hit, click.fresh()), () -> findUnlisted(click.fresh()));
            return true;
        });
    }

    /** A soul far from every place on our list: the island's count still goes up, no place is marked. */
    private void findUnlisted(boolean fresh) {
        if (!fresh || !book.markUnlisted(island, data)) return;
        note(false);
        changed();
    }

    private void find(Pos point, boolean fresh) {
        int max = book.total(island, data);
        boolean wasComplete = book.found(island) >= max;
        book.mark(island, point, fresh);
        note(false);
        changed();
        long count = book.found(island);
        var triggers = context.service(Triggers.class);
        triggers.fire(FIND, Map.of("island", island, "found", count, "total", (long) max, "new", fresh));
        if (!fresh) return;
        boolean completed = !wasComplete && count >= max;
        if (completed) triggers.fire(COMPLETE, Map.of("island", island, "total", (long) max));
        if (settings.get(FIND_LINE)) context.service(Alerts.class).asked(completed
                ? "All Fairy Souls on " + GuideMenuRead.name(island) : "Fairy Soul " + count + "/" + max, 3);
    }

    /** Also while the player stands still: ways load in the background. */
    private void follow() {
        if (!draws || route.isEmpty() || !settings.get(ROUTE)) return;
        context.service(PlayerPosition.class).feet().ifPresent(feet -> {
            var before = lead.way();
            var way = lead.follow(feet, true);
            if (way != before) shapes.line(feet, route, way, false);
        });
        if (lead.news()) refresh(true);
    }

    private void rest() {
        hunting.rest();
        always.rest();
    }

    private List<Pos> missing(Set<Pos> known) {
        var out = new ArrayList<Pos>(points.size());
        for (Pos p : points) if (!known.contains(p)) out.add(p);
        return out;
    }

    /** Up to a hundred places with every find: one text, not one per place. */
    private static String keys(List<Pos> places) {
        var text = new StringBuilder(places.size() * 14);
        for (var pos : places) {
            if (!text.isEmpty()) text.append(' ');
            text.append(pos.x()).append(',').append(pos.y()).append(',').append(pos.z());
        }
        return text.toString();
    }

    private void refresh(boolean force) {
        if (points.isEmpty()) return;
        long now = clock.millis();
        boolean wasActive = active, drew = draws, hunted = hunts;
        active = hunt.active(now);
        hunts = hunt.draws(now);
        draws = (!settings.get(HUNTING_ONLY) || hunts) && !values.get(HIDEYHO).orElse(false);
        force |= active != wasActive || draws != drew || hunts != hunted;
        // Nobody looks for souls: nothing to measure.
        Vec3 feet = active || draws ? context.service(PlayerPosition.class).feet().orElse(null) : null;
        if (!force && Objects.equals(previousFeet, feet)) return;
        previousFeet = feet;
        int done = book.found(island), max = book.total(island, data);
        int left = Math.max(0, max - done);
        found.set((long) done);
        total.set((long) max);
        missing.set((long) left);
        overall.set(book.overall());
        var known = book.known(island);
        // Every find refreshes by force.
        if (force) places.set(left == 0 ? "" : keys(missing(known)));
        // Another guide leads: the marks stay, our line waits.
        boolean line = draws && settings.get(ROUTE);
        // When a hunt ends, a guide that goes before our line without one takes it here, before we look.
        if (!hunts) hunting.rest();
        var ground = hunts ? hunting : always;
        boolean waits = line && ground.waits();
        if (feet == null) {
            shapes.clear();
            origin = null;
            route = List.of();
            lead.rest();
            rest();
        } else {
            boolean moved = origin == null || origin.distanceTo(feet) >= 24;
            List<Pos> ahead = left == 0 ? List.of() : missing(known);
            Pos target = waits ? lead.pause(feet, ahead) : lead.choose(feet, ahead, moved);
            if (waits) {
                origin = null;
                route = target == null ? List.of() : List.of(target);
            } else if (origin == null || moved && !lead.held() || round != lead.round()
                    || !Objects.equals(target, route.isEmpty() ? null : route.getFirst())) {
                origin = feet;
                round = lead.round();
                route = SoulRoute.plan(feet, target, round, lead.ahead(ahead));
            }
            // Without a known way the line is straight, so there is one as long as a soul is missing.
            if (!line || route.isEmpty()) rest();
            else ground.lead(true);
            if (!draws) {
                lead.follow(feet, false);
                shapes.clear();
            } else {
                var way = lead.follow(feet, settings.get(ROUTE));
                shapes.marks(values.get(SkyblockValues.ISLAND).orElse(island), feet,
                        left == 0 && !settings.get(SHOW_FOUND) ? List.of() : points, known, lead.held() ? target : null, force);
                shapes.line(feet, waits ? List.of() : route, way, force);
            }
        }
        Long meters = null;
        if (route.isEmpty()) {
            distance.clear();
            next.clear();
        } else {
            Pos target = route.getFirst();
            double blocks = Math.sqrt(target.squared(feet));
            distance.set(blocks);
            next.set(target.key().replace(",", ", "));
            if (draws && settings.get(ROUTE)) meters = Math.round(blocks);
        }
        // On a finished island too, while the player collects: what waits for Tia is all there is to do.
        if (active && (left > 0 || book.tia().ready())) {
            // Whatever changes the book refreshes by force.
            shown = force || shown == null ? FairySoulCard.snapshot(island, book, data, meters) : shown.at(meters);
            card.set(shown);
        } else {
            shown = null;
            card.clear();
        }
    }
}
