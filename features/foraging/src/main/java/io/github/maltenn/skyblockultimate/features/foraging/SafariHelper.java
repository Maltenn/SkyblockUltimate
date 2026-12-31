package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.command.FeatureKeyPressed;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.foraging.SafariSight.Tag;
import java.time.InstantSource;
import java.util.*;
import java.util.stream.Collectors;

@RegisterFeature(id = "foraging.safari", islands = {"safari"})
public final class SafariHelper implements Feature {
    private static final String PREFIX = "foraging.safari.";
    private static final int GOLD = 0xFFFFCF50;
    private static final int NEW = 0xFF9ECE6A;
    private static final int HIDE = 0xFF75CFFF;
    private static final int DONE = 0xFF9AA0AA;
    /** Here the player is on the way already. */
    private static final double AT_ENTRANCE = 8;
    /** A body this close to a tag of its kind is the tagged one. */
    private static final double SAME = 3;
    /** A way ends up to this far from its place. */
    private static final double ENDS = 9;

    public static final Setting<String> MARK = Setting.choice(PREFIX + "mark", "uncaught", "uncaught", "all", "off");
    public static final Setting<Long> RANGE = Setting.wholeNumber(PREFIX + "range", 24, 8, 48);
    public static final Setting<Long> MAX_MARKS = Setting.wholeNumber(PREFIX + "max_marks", 8, 0, 20).onlyIfNot(MARK, "off");
    public static final Setting<Boolean> SPARKLING = Setting.toggle(PREFIX + "sparkling", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false).more();
    public static final Setting<Boolean> HIDEYHO = Setting.toggle(PREFIX + "hideyho", true);
    public static final Setting<Long> SPOT_MARKERS = Setting.wholeNumber(PREFIX + "spot_markers", 5, 0, 10).onlyIf(HIDEYHO);
    public static final Setting<String> SPOT_MARK = MarkStyle.place(PREFIX + "spot_mark", MarkStyle.WALLS).onlyIf(HIDEYHO).more();
    /** Critters, nests and walls to break. */
    public static final Setting<String> THING_MARK = MarkStyle.seen(PREFIX + "thing_mark", MarkStyle.OUTLINE);
    public static final Setting<Long> SEARCH_MINUTES = Setting.wholeNumber(PREFIX + "search_minutes", 5, 1, 15).onlyIf(HIDEYHO);
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> CHECKLIST = Setting.toggle(PREFIX + "checklist", true);
    /** Names of the four biomes over the ways out of the centre. */
    public static final Setting<Boolean> SIGNS = Setting.toggle(PREFIX + "signs", true).more();
    public static final Setting<Boolean> UNTAGGED = Setting.toggle(PREFIX + "untagged", true);
    public static final Setting<Boolean> NESTS = Setting.toggle(PREFIX + "nests", true);
    /** What is left to do in the biome, walls, and the word over the Doomspiral. */
    public static final Setting<Boolean> ENCOUNTERS = Setting.toggle(PREFIX + "encounters", true);
    public static final Setting<Boolean> SCRAPPY_FOOD = Setting.toggle(PREFIX + "scrappy_food", true).more();
    public static final Setting<Boolean> TRADES = Setting.toggle(PREFIX + "trades", true);
    public static final Setting<Boolean> TICKET = Setting.toggle(PREFIX + "ticket", true).more();
    static final Setting<String> SPOTS_DATA = Setting.text(PREFIX + "spots_data", "");

    public static final ValueKey<Long> CAPTURED = ValueKey.of("foraging.safari_captured", Long.class);
    public static final ValueKey<Long> CAPTURES_RUN = ValueKey.of("foraging.safari_captures_run", Long.class);
    public static final ValueKey<Long> KINDS_RUN = ValueKey.of("foraging.safari_kinds_run", Long.class);
    public static final ValueKey<String> NEAREST_NEW = ValueKey.of("foraging.safari_nearest_new", String.class);
    public static final ValueKey<Double> NEAREST_NEW_DISTANCE = ValueKey.of("foraging.safari_nearest_new_distance", Double.class);
    public static final ValueKey<String> SPARKLING_NAME = ValueKey.of("foraging.safari_sparkling", String.class);
    public static final ValueKey<Boolean> HIDEYHO_SEARCHING = ValueKey.of("foraging.hideyho_searching", Boolean.class);
    public static final ValueKey<Long> HIDEYHO_SECONDS = ValueKey.of("foraging.hideyho_seconds", Long.class);
    public static final ValueKey<Long> HIDEYHO_PLACES_LEFT = ValueKey.of("foraging.hideyho_places_left", Long.class);
    public static final ValueKey<Long> HIDEYHO_PLACES_KNOWN = ValueKey.of("foraging.hideyho_places_known", Long.class);
    public static final ValueKey<Double> HIDEYHO_DISTANCE = ValueKey.of("foraging.hideyho_distance", Double.class);

    public static final ValueKey<String> BIOME = ValueKey.of("foraging.safari_biome", String.class);
    public static final ValueKey<Long> BIOME_LEFT = ValueKey.of("foraging.safari_biome_left", Long.class);

    private ValuePublisher<String> biomeName;
    private ValuePublisher<Long> biomeLeft;
    private SafariCritter.Biome biome;
    /** At the crossing where visits begin. */
    private boolean centre;
    private String area = "";
    private SafariCard.Area left;
    private ValuePublisher<Long> captured;
    private ValuePublisher<Long> capturesRun;
    private ValuePublisher<Long> kindsRun;
    private ValuePublisher<String> nearestNew;
    private ValuePublisher<Double> nearestNewDistance;
    private ValuePublisher<String> sparkling;
    private ValuePublisher<Boolean> searching;
    private ValuePublisher<Long> seconds;
    private ValuePublisher<Long> placesLeft;
    private ValuePublisher<Long> placesKnown;
    private ValuePublisher<Double> distance;
    private ValuePublisher<SafariCard> card;
    private Settings settings;
    private InstantSource clock;
    private Tracker tracker;
    private Alerts alerts;
    private Triggers triggers;
    private Mobs mobs;
    private PlayerPosition player;
    private Values values;
    private WorldShapes.Handle words, things, places, path;
    /** The walking round over the places left. Where no known way leads to any, their own order stays. */
    private RoundLead<Vec3> lead;
    private GuideLines.Line ground;
    private WalkedPaths.Route way = WalkedPaths.Route.NONE;
    /** The place marked first, the one the line leads to. */
    private Vec3 next;
    private final SafariSpots spots = new SafariSpots();
    private final Set<Integer> announced = new HashSet<>();
    private SafariRun run = new SafariRun();
    private SafariBodies bodies;
    private List<SafariBodies.Body> drawnBodies = List.of();
    private SafariNests nests;
    private SafariScene scene;
    /** The game's own biome at the last look. */
    private String gameBiome = "";
    /** The biome bodies are told apart by: the game's own, the area's, or that of a critter seen since the area changed. */
    private SafariCritter.Biome sure;
    private SafariSight sight = new SafariSight();
    private SafariSearch search;
    private Vec3 previous, drawnAt;
    private Long sidebar;
    private String server;
    private String profileId;
    private String rareRow, newRow;
    private Double liveDistance;
    private long displayedSecond;

    @Override
    public void activate(FeatureContext context) {
        ShardCatches.SHARED.join(context);
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(Id.of("foraging_safari"));
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        mobs = context.service(Mobs.class);
        player = context.service(PlayerPosition.class);
        context.own(mobs.need());
        bodies = new SafariBodies(mobs);
        context.own(bodies::release);
        context.on(BlockUsed.class, used -> {
            if (nests.search(used)) redraw();
        });
        words = context.own(context.service(WorldShapes.class).add(List.of()));
        things = context.own(context.service(WorldShapes.class).add(List.of()));
        things.style(THING_MARK);
        places = context.own(context.service(WorldShapes.class).add(List.of()));
        places.style(SPOT_MARK);
        path = context.own(context.service(WorldShapes.class).add(List.of()));
        path.category(MarkerLook.ROUTE);
        // Places are checked off by SafariSearch.
        lead = new RoundLead<>(context.service(WalkedPaths.class), place -> place, place -> place, 0);
        ground = context.own(context.service(GuideLines.class).join(context.featureId(),
                GuideLines.Rank.SEARCH, this::redraw));
        nests = new SafariNests(context, this::redraw);
        scene = new SafariScene(context, this::redraw);
        values = context.service(Values.class);
        captured = context.own(values.publish(CAPTURED));
        capturesRun = context.own(values.publish(CAPTURES_RUN));
        kindsRun = context.own(values.publish(KINDS_RUN));
        nearestNew = context.own(values.publish(NEAREST_NEW));
        nearestNewDistance = context.own(values.publish(NEAREST_NEW_DISTANCE));
        sparkling = context.own(values.publish(SPARKLING_NAME));
        searching = context.own(values.publish(HIDEYHO_SEARCHING));
        seconds = context.own(values.publish(HIDEYHO_SECONDS));
        placesLeft = context.own(values.publish(HIDEYHO_PLACES_LEFT));
        placesKnown = context.own(values.publish(HIDEYHO_PLACES_KNOWN));
        distance = context.own(values.publish(HIDEYHO_DISTANCE));
        biomeName = context.own(values.publish(BIOME));
        biomeLeft = context.own(values.publish(BIOME_LEFT));
        card = context.own(values.publish(SafariCard.KEY));
        context.own(context.service(Hud.class).add(SafariCard.widget()));
        spots.decode(settings.get(SPOTS_DATA));
        server = values.get(SkyblockValues.SERVER).orElse(null);
        context.own(values.observe(SkyblockValues.SERVER, id -> id.ifPresent(next -> {
            if (server != null && !server.equals(next)) reset();
            server = next;
        })));
        context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent()) reset();
        });
        profileId = values.get(SkyblockValues.PROFILE_ID).orElse(null);
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            // First identification can arrive after the first catch. A name switch also clears the ID.
            if (profileId != null && id.isPresent() && !profileId.equals(id.get())) reset();
            profileId = id.orElse(null);
        }));
        area = values.get(SkyblockValues.AREA).orElse("");
        context.own(values.observe(SkyblockValues.AREA, name -> {
            area = name.orElse("");
            sure = null;
            redraw();
        }));
        context.on(SidebarChanged.class, event -> sidebar(event.sidebar()));
        context.on(FeatureKeyPressed.class, key -> {
            if (!key.feature().equals(context.featureId()) || search == null || next == null || ground.waits()) return;
            search.check(next);
            redraw();
        });
        context.on(MobsUpdated.class, ignored -> {
            // A server transfer clears the mob snapshot even when the island stays Safari.
            if (mobs.player().isEmpty()) {
                server = null;
                reset();
                return;
            }
            boolean changed = sight.update(mobs.nameTags(), clock.millis())
                    | !untagged().equals(drawnBodies);
            Vec3 here = feet();
            if (changed || (here == null ? drawnAt != null : drawnAt == null || here.distanceTo(drawnAt) >= 1)) redraw();
        });
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), SafariPatterns.FIRST_FOUND, ignored -> learn()));
        context.own(chat.on(context.featureId(), SafariPatterns.HIDING, ignored -> hide()));
        context.own(chat.on(context.featureId(), SafariPatterns.FOUND, ignored -> found()));
        context.own(triggers.listen(Id.of("foraging.shard_gained"), this::gain));
        for (var option : List.of(MARK, RANGE, MAX_MARKS, SPARKLING, SOUND, HIDEYHO, SPOT_MARKERS,
                SPOT_MARK, SEARCH_MINUTES, HUD, CHECKLIST, UNTAGGED, NESTS, SIGNS,
                ENCOUNTERS, SCRAPPY_FOOD, TRADES, TICKET)) {
            context.own(settings.onChange(option, ignored -> {
                if (!settings.get(HIDEYHO)) {
                    search = null;
                    previous = null;
                }
                tick();
                redraw();
            }));
        }
        context.own(() -> end("left"));
        context.scheduler().every(5, this::tick);
        sidebar(context.service(SkyblockState.class).sidebar());
        redraw();
    }

    private Vec3 feet() { return player.feet().or(mobs::player).orElse(null); }

    private void reset() {
        end("left");
        previous = null;
        run = new SafariRun();
        sight = new SafariSight();
        announced.clear();
        biome = sure = null;
        bodies.release();
        nests.reset();
        scene.reset();
        sidebar = null;
        captured.clear();
        redraw();
    }

    private void sidebar(Sidebar current) {
        sidebar = SafariRun.sidebar(current.lines());
        publish(captured, sidebar);
        refresh();
    }

    private void gain(Map<String, Object> fields) {
        if (!(fields.get("name") instanceof String raw) || raw.isBlank()) return;
        String name = raw.strip();
        boolean special = name.equalsIgnoreCase("Hideyho");
        if ("capture".equals(fields.get("source")) || "loot_share".equals(fields.get("source"))) {
            scene.caught(name);
            if (scene.look(sure, run, mounds())) redraw();
        }
        if ("capture".equals(fields.get("source"))) {
            tracker.add("captures", 1);
            boolean first = run.capture(name);
            if (special && search != null) found();
            else if (first) redraw();
            else {
                capturesRun.set(run.captures());
                refresh();
            }
            if (first) triggers.fire(Id.of("foraging.safari_new_kind"), Map.of("name", name));
        } else if (special && search != null && "loot_share".equals(fields.get("source"))) {
            end("shared");
            redraw();
        }
    }

    private void learn() {
        Vec3 here = feet();
        if (!settings.get(HIDEYHO) || here == null) return;
        long now = clock.millis();
        sight.expire(now);
        previous = sight.nearest(here).stream().filter(Tag::hideyho).map(Tag::position)
                .filter(p -> p.distanceTo(here) <= 12).findFirst().orElse(here);
        spots.learn(previous, now);
        settings.set(SPOTS_DATA, spots.encode());
        placesKnown.set(spots.size());
    }

    private void hide() {
        if (!settings.get(HIDEYHO)) return;
        search = new SafariSearch(clock.millis(), spots, previous);
        previous = null;
        redraw();
        triggers.fire(Id.of("foraging.hideyho_hiding"), Map.of("places_known", spots.size()));
    }

    private void found() {
        if (search == null) return;
        learn();
        end("found");
        redraw();
    }

    private void end(String reason) {
        if (search == null) return;
        var result = search.finish(clock.millis(), reason);
        search = null;
        triggers.fire(Id.of("foraging.hideyho_found"), Map.of("seconds", result.seconds(),
                "places_checked", result.checked(), "reason", result.reason()));
    }

    private void tick() {
        long now = clock.millis();
        scene.ticket(biome != null || run.captures() > 0 || sidebar != null && sidebar > 0);
        if (search != null && search.seconds(now) >= settings.get(SEARCH_MINUTES) * 60) {
            end("timeout");
            redraw();
        } else if (sight.expire(now) || turned() || nests.changed() || nests.leads()
                || scene.look(sure, run, mounds())
                || !player.biome().orElse("").equals(gameBiome)) redraw();
        else if (search != null && displayedSecond != search.seconds(now)) refresh();
    }

    /**
     * Follows the way, also for a player who stands still: ways load in the background.
     *
     * @return whether another place is next
     */
    private boolean turned() {
        Vec3 here = search == null || next == null ? null : feet();
        if (here == null) return false;
        var remaining = search.remaining();
        if (ground.waits()) return !remaining.contains(next);
        Vec3 target = lead.next(here, remaining);
        if (target != null && target.distanceTo(here) <= ENDS && lead.follow(here).isEmpty()) {
            // Led as near as it gets. He is not in sight, or no place would be marked.
            search.check(target);
            return true;
        }
        if (!(target == null ? remaining.getFirst() : target).equals(next)) return true;
        line(here);
        return false;
    }

    /** From here to the place marked first. The line stays ours for the whole search, also while he is in sight. */
    private void line(Vec3 here) {
        var route = here == null || next == null ? WalkedPaths.Route.NONE : lead.follow(here);
        if (search == null) ground.rest();
        else ground.lead(!route.isEmpty() || ground.leads());
        if (route == way) return;
        way = route;
        path.set(ParkQuests.line(route, HIDE));
    }

    /** The places left, in walking order as far as known ways lead to them, else as the search has them. */
    private List<Vec3> inOrder(List<Vec3> remaining, Vec3 before) {
        if (ground.waits()) {
            lead.pause(drawnAt, remaining);
            if (before == null || !remaining.contains(before)) return remaining;
            // The place marked first stays until it is checked.
            var kept = new LinkedHashSet<Vec3>();
            kept.add(before);
            kept.addAll(remaining);
            return List.copyOf(kept);
        }
        if (remaining.isEmpty() || lead.next(drawnAt, remaining) == null) return remaining;
        var order = new LinkedHashSet<>(lead.round());
        order.addAll(remaining);
        return List.copyOf(order);
    }

    private void redraw() {
        sight.expire(clock.millis());
        drawnAt = feet();
        var tagged = drawnAt == null ? List.<Tag>of() : sight.nearest(drawnAt);
        checklist(tagged);
        String mode = settings.get(MARK);
        bodies.watch(settings.get(UNTAGGED) || settings.get(ENCOUNTERS) || settings.get(SCRAPPY_FOOD) ? sure : null);
        nests.look(sure == SafariCritter.Biome.FOREST && settings.get(NESTS) && !mode.equals("off")
                && (!run.caught("Honeybug") || mode.equals("all")));
        drawnBodies = untagged();
        scene.look(sure, run, mounds());
        var notes = new ArrayList<>(scene.notes());
        var visible = drawnBodies.isEmpty() || drawnAt == null ? tagged : withBodies(tagged);
        var marks = new ArrayList<Shape>();
        var said = new ArrayList<Shape>();
        var spotMarks = new ArrayList<Shape>();
        int ordinary = 0;
        Tag nearest = null, rare = null;
        liveDistance = null;
        for (var tag : visible) {
            double d = tag.position().distanceTo(drawnAt);
            boolean fresh = !run.caught(tag.name());
            boolean special = tag.sparkling() && settings.get(SPARKLING);
            boolean target = search != null && tag.hideyho();
            if (target && liveDistance == null) liveDistance = d;
            // A body can stand behind a wall. Its mark stops there, but words on the card would not.
            if (fresh && nearest == null && d <= settings.get(RANGE) && tagged.contains(tag)) nearest = tag;
            if (special) {
                if (rare == null) rare = tag;
                announce(tag);
            } else if (!target) {
                if (d > settings.get(RANGE) || mode.equals("off") || (!fresh && !mode.equals("all"))
                        || ordinary >= settings.get(MAX_MARKS)) continue;
                ordinary++;
            }
            int color = special ? GOLD : target ? HIDE : NEW;
            marks.add(new Shape.Outline(Box.around(tag.position().add(0, -1, 0), .8, 1), color, false, false));
            // A name tag says the name itself; only a body without one needs it here.
            boolean named = tagged.contains(tag);
            var note = notes.stream().filter(n -> n.critter().equals(tag.name()) && beside(n.position(), tag.position()))
                    .findFirst().orElse(null);
            notes.remove(note);
            Vec3 top = named ? tag.position().add(0, 1, 0) : tag.position();
            if (note != null) said.add(new Shape.Label(top, note.text(), note.color(), false, true));
            else marks.add(new Shape.Label(top, named ? "" : tag.label(), color, false, true));
        }
        for (var note : notes) said.add(new Shape.Label(note.position(), note.text(), note.color(), false, false));
        if (!mode.equals("off")) scene.draw(drawnAt, settings.get(RANGE), marks);
        nests.draw(drawnAt, search != null, marks);
        signs(said);
        Vec3 before = next;
        next = null;
        if (search == null) lead.rest();
        else if (drawnAt != null) {
            var open = search.visit(drawnAt, visible);
            var remaining = liveDistance == null && settings.get(SPOT_MARKERS) > 0 ? inOrder(open, before) : List.<Vec3>of();
            if (!remaining.isEmpty()) next = remaining.getFirst();
            remaining.stream().limit(settings.get(SPOT_MARKERS)).forEach(p -> {
                boolean first = p == remaining.getFirst();
                spotMarks.add(new Shape.Outline(Box.around(p, 1, 1), HIDE, false, true));
                if (first && MarkStyle.throughWalls(settings.get(SPOT_MARK))) spotMarks.add(new Shape.Beam(p, HIDE));
                spotMarks.add(new Shape.Label(p.add(0, 1, 0), first ? "Next Hideyho spot" : "Hideyho spot", HIDE, true, true));
            });
        }
        words.set(said);
        things.set(marks);
        places.set(spotMarks);
        line(drawnAt);
        publish(nearestNew, nearest == null ? null : nearest.name());
        publish(nearestNewDistance, nearest == null ? null : nearest.position().distanceTo(drawnAt));
        publish(sparkling, rare == null ? null : rare.name());
        publish(distance, liveDistance);
        capturesRun.set(run.captures());
        kindsRun.set(run.kinds());
        placesKnown.set(spots.size());
        searching.set(search != null);
        publish(placesLeft, search == null ? null : search.left());
        rareRow = describe(rare);
        newRow = nearest == rare || (nearest != null && nearest.hideyho() && search != null) ? null : describe(nearest);
        refresh();
    }

    /** Critters without a tag to mark. */
    private List<SafariBodies.Body> untagged() { return settings.get(UNTAGGED) ? bodies.visible() : List.of(); }

    /** Mounds the game draws, seen or not. */
    private List<Vec3> mounds() {
        return sure != SafariCritter.Biome.CAVERN || !settings.get(ENCOUNTERS) ? List.of()
                : bodies.visible().stream().map(SafariBodies.Body::position).toList();
    }

    private static boolean beside(Vec3 one, Vec3 other) {
        return Math.hypot(one.x() - other.x(), one.z() - other.z()) <= 1;
    }

    /** Tags first, then the critters drawn without one. */
    private List<Tag> withBodies(List<Tag> tagged) {
        var all = new ArrayList<>(tagged);
        for (var body : drawnBodies) {
            Vec3 at = body.position().add(0, 1, 0);
            if (tagged.stream().noneMatch(tag -> tag.name().equalsIgnoreCase(body.name())
                    && tag.position().distanceTo(at) <= SAME)) all.add(new Tag(body.id(), body.name(), false, at, body.label()));
        }
        all.sort(java.util.Comparator.comparingDouble(tag -> tag.position().distanceTo(drawnAt)));
        return all;
    }

    /** The game's own biome, or else the one the sidebar names, or else the one the nearest critters live in. */
    private void checklist(List<Tag> visible) {
        gameBiome = player.biome().orElse("");
        centre = gameBiome.equals(SafariCritter.Biome.CENTRE);
        if (centre) biome = sure = null;
        else sure = SafariCritter.Biome.ofGame(gameBiome).or(() -> SafariCritter.Biome.in(area)).or(() -> visible.stream()
                .filter(tag -> tag.position().distanceTo(drawnAt) <= 32)
                .flatMap(tag -> SafariCritter.of(tag.name()).stream()).map(SafariCritter::biome).findFirst())
                .orElse(sure);
        if (sure != null) biome = sure;
        left = null;
        if (biome == null) {
            biomeName.clear();
            biomeLeft.clear();
            // Nothing is caught when a visit begins: then the card has no news.
            if (centre && run.kinds() > 0 && settings.get(CHECKLIST)) left = SafariCard.Area.everywhere(this::left);
            return;
        }
        var missing = SafariCritter.of(biome).stream().filter(critter -> !run.caught(critter.name())).toList();
        biomeName.set(biome.display);
        biomeLeft.set((long) missing.size());
        if (missing.isEmpty() || !settings.get(CHECKLIST)) return;
        // The rarest are worth the walk, so they come first.
        String names = missing.reversed().stream().limit(3).map(SafariCritter::name).collect(Collectors.joining(", "));
        left = new SafariCard.Area(biome.display, missing.size() + " left · " + names);
    }

    /** Kinds of this biome not caught in this run. */
    private long left(SafariCritter.Biome biome) {
        return SafariCritter.of(biome).stream().filter(critter -> !run.caught(critter.name())).count();
    }

    /** Which way leads where, and whether it is still worth going. */
    private void signs(List<Shape> marks) {
        if (!centre || drawnAt == null || !settings.get(SIGNS)) return;
        for (var way : SafariCritter.Biome.values()) {
            if (way.entrance.distanceTo(drawnAt) < AT_ENTRANCE) continue;
            long left = left(way);
            marks.add(new Shape.Label(way.entrance.add(0, 2, 0), way.display + (left == 0 ? " · all caught"
                    : run.kinds() == 0 ? "" : " · " + left + " left"), left == 0 ? DONE : NEW, true, true));
        }
    }

    private void announce(Tag tag) {
        if (!announced.add(tag.id())) return;
        alerts.urgent("Sparkling " + tag.name() + " nearby", 4);
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
        triggers.fire(Id.of("foraging.safari_sparkling"), Map.of("name", tag.name()));
    }

    private String describe(Tag tag) {
        return tag == null ? null : tag.label() + " · " + SafariCard.metres(tag.position().distanceTo(drawnAt));
    }

    private static <T> void publish(ValuePublisher<T> publisher, T value) {
        if (value == null) publisher.clear();
        else publisher.set(value);
    }

    private void refresh() {
        String status = null;
        if (search == null) seconds.clear();
        else {
            displayedSecond = search.seconds(clock.millis());
            seconds.set(displayedSecond);
            status = liveDistance == null ? SafariCard.hiding(displayedSecond, search.left())
                    : "in sight · " + SafariCard.metres(liveDistance);
        }
        if (!settings.get(HUD) || (status == null && rareRow == null && newRow == null && left == null
                && scene.todo() == null && scene.trade() == null)) card.clear();
        else card.set(new SafariCard(sidebar == null ? run.captures() : sidebar, run.kinds(), status, rareRow, newRow, left,
                scene.todo(), scene.trade()));
    }
}
