package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.AreaChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.HollowsPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.NucleusPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextInputs;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.mining.HollowsBook.Evidence;
import io.github.maltenn.skyblockultimate.features.mining.HollowsBook.Spot;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.StringJoiner;

@RegisterFeature(id = "mining.hollows_locations", islands = {MiningTab.CRYSTAL_HOLLOWS})
public final class HollowsLocations implements Feature {
    private static final String BASE = "mining.hollows_locations";
    public static final Setting<Boolean> WAYPOINTS = Setting.toggle(BASE + ".waypoints", true);
    public static final Setting<Boolean> CRYSTAL_PLACES = Setting.toggle(BASE + ".crystal_places", true).onlyIf(WAYPOINTS);
    public static final Setting<Boolean> READ_PARTY = Setting.toggle(BASE + ".read_party", true);
    public static final Setting<Boolean> INCOMING_LINE = Setting.toggle(BASE + ".incoming_line", true);
    public static final Setting<Boolean> FOUND_LINE = Setting.toggle(BASE + ".found_line", false);
    public static final Setting<String> SHARE_TOKEN = Setting.text(BASE + ".share_token", "!ch");
    public static final Setting<String> SHARE_FORMAT = Setting.choice(BASE + ".share_format", "skyblocker",
            "skyblocker", "patcher");

    public static final ValueKey<String> DETAILS = ValueKey.of(BASE + "_details", String.class);
    static final ValueKey<Long> KNOWN = ValueKey.of(BASE + "_known", Long.class);
    static final ValueKey<String> NAMES = ValueKey.of(BASE + "_names", String.class);
    static final ValueKey<String> NEAREST = ValueKey.of(BASE + "_nearest", String.class);
    static final ValueKey<Long> DISTANCE = ValueKey.of(BASE + "_nearest_distance", Long.class);
    public static final Id EDIT = Id.of(BASE + "_edit");
    static final Id LEARNED = Id.of(BASE + "_learned");
    static final Id RECEIVED = Id.of(BASE + "_received");
    static final Id FILLED = Id.of(BASE + "_filled");

    private final Map<Waypoint, Subscription> markers = new HashMap<>();
    private Values values;
    private Settings settings;
    private Triggers triggers;
    private SkyblockState state;
    private PlayerPosition player;
    private InstantSource clock;
    private Alerts alerts;
    private Waypoints waypoints;
    private WorldShapes.Handle shapes;
    private ValuePublisher<String> names, nearest, details;
    private ValuePublisher<Long> known, distance;
    private HollowsBook book;
    private String server, lastFill;
    private String self = "";
    private long version, nextScan, line, deadline, lastNameLine;
    private boolean dirty, compassChanged, canScan;
    private HollowsPlace area;
    private StructureLocations.Visit visit;
    private Vec3 previousFeet;
    private HollowsShare.Offer pending;

    @Override
    public void activate(FeatureContext ctx) {
        values = ctx.service(Values.class);
        settings = ctx.service(Settings.class);
        triggers = ctx.service(Triggers.class);
        state = ctx.service(SkyblockState.class);
        player = ctx.service(PlayerPosition.class);
        clock = ctx.service(InstantSource.class);
        alerts = ctx.service(Alerts.class);
        waypoints = ctx.service(Waypoints.class);
        shapes = ctx.own(ctx.service(WorldShapes.class).add(List.of()));
        shapes.category(MarkerLook.HELPERS);
        known = ctx.own(values.publish(KNOWN));
        names = ctx.own(values.publish(NAMES));
        nearest = ctx.own(values.publish(NEAREST));
        distance = ctx.own(values.publish(DISTANCE));
        details = ctx.own(values.publish(DETAILS));
        book = HollowsBook.of(values, settings, clock.millis());
        book.locationsActive = true;
        ctx.own((Subscription) () -> {
            book.locationsActive = false;
            closeMarkers();
            if (server.isEmpty()) book.forget(server);
            book.flush(settings, clock.millis());
        });
        arrive(values.get(SkyblockValues.SERVER).orElse(""));
        ctx.own(values.observe(SkyblockValues.SERVER, id -> {
            if (!server.equals(id.orElse(""))) arrive(id.orElse(""));
        }));
        ctx.own(values.observe(SkyblockValues.AREA, value -> enter(value.orElse(""))));
        ctx.on(AreaChanged.class, event -> enter(event.current()));
        enter(values.get(SkyblockValues.AREA).orElse(""));
        ctx.own(values.observe(WishingCompass.STATE, ignored -> compassChanged = true));
        compassChanged = true;
        ctx.own(values.observe(CrystalNucleus.MISSING, ignored -> dirty = true));
        for (var key : List.of(WAYPOINTS, CRYSTAL_PLACES, CrystalNucleus.WAYPOINTS, WishingCompass.WAYPOINT))
            ctx.own(settings.onChange(key, ignored -> dirty = true));
        ctx.own(triggers.listen(EDIT, this::edit));
        ctx.own(ctx.service(TextInputs.class).add(ctx.featureId(), this::hint));
        var mobs = ctx.service(Mobs.class);
        var blocks = ctx.service(VisibleBlocks.class);
        ctx.own(mobs.need());
        ctx.on(MobsUpdated.class, event -> {
            if (!event.self().isEmpty()) self = event.self();
            if (!canScan || clock.millis() < nextScan) return;
            nextScan = clock.millis() + 1000;
            for (var mob : mobs.nearby()) {
                if (mob.name().contains("Corleone") && state.compiled(HollowsPatterns.CORLEONE).matcher(mob.name()).matches()) {
                    // The game loads him behind walls too. His place counts once he has been in sight.
                    var feet = mobs.player();
                    if (feet.isEmpty() || !blocks.clearTo(feet.get(), mob.position().add(0, 1.5, 0))) continue;
                    learn(HollowsPlace.CORLEONE, mob.position(), Evidence.NPC, "");
                    break;
                }
            }
        });
        listen(ctx);
        ctx.scheduler().every(5, this::sample);
    }

    private void arrive(String id) {
        if ("".equals(server)) book.forget(server);
        server = id;
        book.arrive(server, clock.millis());
        area = null;
        visit = null;
        pending = null;
        nextScan = 0;
        canScan = true;
        lastNameLine = -1;
        compassChanged = false;
        closeMarkers();
        publish();
        draw();
    }

    private void listen(FeatureContext ctx) {
        ChatPatterns chat = ctx.service(ChatPatterns.class);
        ctx.on(ChatReceived.class, ignored -> line++);
        ctx.own(chat.on(ctx.featureId(), NucleusPatterns.HEADER, m -> {
            lastNameLine = line + 2;
            deadline = clock.millis() + 1000;
        }));
        ctx.own(chat.on(ctx.featureId(), NucleusPatterns.NAME, m -> {
            if (line <= lastNameLine && clock.millis() <= deadline) {
                lastNameLine = -1;
                if (area != null && area.crystal().isPresent() && area.crystal().equals(Crystal.byName(m.group("gem"))))
                    witness(area);
            }
        }));
        ctx.own(chat.on(ctx.featureId(), NucleusPatterns.NPC,
                m -> witness(HollowsPlace.structureNpc(m.group("npc")))));
        ctx.own(chat.on(ctx.featureId(), HollowsPatterns.NPC, m -> witness(switch (m.group("npc")) {
            case "Golden Dragon" -> HollowsPlace.DRAGONS_LAIR;
            case "Odawa" -> HollowsPlace.ODAWA;
            default -> HollowsPlace.XALX;
        })));
        ctx.own(chat.on(ctx.featureId(), NucleusProfitPatterns.PROFESSOR, m -> witness(HollowsPlace.LOST_PRECURSOR_CITY)));
        ctx.own(chat.on(ctx.featureId(), NucleusPatterns.SHARE, m -> {
            String sender = m.group("sender");
            if (settings.get(READ_PARTY) && !sender.equalsIgnoreCase(self))
                HollowsPlace.byName(m.group("place"))
                        .filter(place -> place.crystal().isEmpty() || values.get(CrystalNucleus.MISSING).isEmpty()
                                || settings.get(CrystalNucleus.PARTY_COORDS))
                        .ifPresent(place -> learn(place, new Vec3(m.number("x"), m.number("y"), m.number("z")), Evidence.CHAT_SHARE, sender));
        }));
    }

    private void witness(HollowsPlace place) {
        player.feet().ifPresent(pos -> learn(place, pos, Evidence.NPC, ""));
    }

    private void enter(String name) {
        var zone = ZonePatterns.ZONE.compiled().matcher(name);
        canScan = !zone.matches() || "Mithril Deposits".equals(zone.group("zone"));
        var match = state.compiled(HollowsPatterns.AREA).matcher(name);
        HollowsPlace place = match.matches() ? HollowsPlace.byName(match.group("place")).orElse(null) : null;
        if (area == place) return;
        area = place;
        visit = area == null ? null : new StructureLocations.Visit(area.crystal().orElse(null), null, clock.millis());
        sample();
    }

    private void sample() {
        if (compassChanged) {
            compassChanged = false;
            dirty = true;
            if (values.get(WishingCompass.STATE).filter("solved"::equals).isPresent())
                values.get(WishingCompass.TARGET).flatMap(HollowsPlace::byName).ifPresent(place ->
                        learn(place, new Vec3(values.get(WishingCompass.X).orElse(0L),
                                values.get(WishingCompass.Y).orElse(0L), values.get(WishingCompass.Z).orElse(0L)),
                                Evidence.COMPASS, ""));
        }
        Vec3 feet = player.feet().orElse(null);
        if (visit != null && clock.millis() - visit.start() > 60_000) visit = null;
        if (visit != null && feet != null && StructureLocations.inside(feet)) {
            if (visit.entry() == null) visit = new StructureLocations.Visit(visit.crystal(), feet, visit.start());
            Spot old = book.spots(server).get(area);
            if (old == null || old.evidence() == Evidence.AREA_ENTRY && visit.deeper(feet, old.pos()))
                learn(area, feet, Evidence.AREA_ENTRY, "");
        }
        if (version != book.version()) publish();
        if (dirty) draw();
        if (!java.util.Objects.equals(feet, previousFeet)) nearest(feet);
    }

    private void learn(HollowsPlace place, Vec3 pos, Evidence evidence, String sender) {
        Spot old = book.spots(server).get(place);
        if (!book.learn(server, place, pos, evidence, clock.millis(), sender)) return;
        publish();
        if (old != null && old.evidence() == evidence) return;
        triggers.fire(LEARNED, Map.of("place", place.name, "evidence", evidence.name().toLowerCase(Locale.ROOT),
                "x", (int) pos.x(), "y", (int) pos.y(), "z", (int) pos.z(), "sender", sender));
        if (evidence == Evidence.CHAT_SHARE) {
            triggers.fire(RECEIVED, Map.of("place", place.name, "sender", sender));
            if (settings.get(INCOMING_LINE)) alerts.line(sender + " shared " + place.name
                    + player.feet().map(p -> " · " + Math.round(pos.distanceTo(p)) + " m").orElse(""), 3);
        } else if (old == null && settings.get(FOUND_LINE)) alerts.asked("Found " + place.name, 2);
    }

    private void edit(Map<String, Object> fields) {
        if ("reset".equals(fields.get("action"))) {
            book.forget(server);
            visit = null;
        } else {
            var place = HollowsPlace.byName((String) fields.get("place")).orElseThrow();
            if ("remove".equals(fields.get("action"))) {
                book.forget(server, place);
                if (area == place) visit = null;
            } else if ("add".equals(fields.get("action"))) {
                learn(place, new Vec3(((Number) fields.get("x")).doubleValue(), ((Number) fields.get("y")).doubleValue(),
                        ((Number) fields.get("z")).doubleValue()), Evidence.MANUAL, "");
            }
        }
        if (version != book.version()) publish();
        if (dirty) draw();
    }

    private Optional<TextInputs.Hint> hint(TextInputs.Input input) {
        if (input.kind() != TextInputs.Kind.CHAT || !MiningTab.CRYSTAL_HOLLOWS.equals(
                Islands.id(values.get(SkyblockValues.ISLAND).orElse("")))) return Optional.empty();
        var previous = pending;
        pending = null;
        if (previous != null && previous.hint().replacement().filter(input.text()::equals).isPresent()) {
            lastFill = input.text();
            triggers.fire(FILLED, Map.of("place", previous.place(), "channel", previous.channel()));
            return Optional.empty();
        }
        pending = HollowsShare.hint(input.text(), settings.get(SHARE_TOKEN), settings.get(SHARE_FORMAT),
                area, book.spots(server), player.feet().orElse(null), lastFill).orElse(null);
        return Optional.ofNullable(pending).map(HollowsShare.Offer::hint);
    }

    private void publish() {
        version = book.version();
        dirty = true;
        var spots = book.spots(server);
        nearest(player.feet().orElse(null));
        if (spots.isEmpty()) {
            known.clear();
            names.clear();
            details.clear();
            return;
        }
        var list = new StringJoiner(", ");
        var lines = new StringJoiner("\n");
        spots.forEach((place, spot) -> {
            list.add(place.name);
            Vec3 p = spot.pos();
            String source = switch (spot.evidence()) {
                case CHAT_SHARE -> spot.sender().isEmpty() ? "shared in chat" : "shared by " + spot.sender();
                case AREA_ENTRY -> "where you walked in";
                case COMPASS -> "Wishing Compass";
                case NPC -> "found";
                case MANUAL -> "added by you";
            };
            lines.add(place.name + " · " + (int) p.x() + " " + (int) p.y() + " " + (int) p.z() + " · " + source);
        });
        known.set((long) spots.size());
        names.set(list.toString());
        details.set(lines.toString());
    }

    private void nearest(Vec3 feet) {
        previousFeet = feet;
        var spots = book.spots(server);
        var place = HollowsShare.nearest(spots, feet, Double.POSITIVE_INFINITY);
        if (place == null) {
            nearest.clear();
            distance.clear();
        } else {
            nearest.set(place.name);
            distance.set(Math.round(feet.distanceTo(spots.get(place).pos())));
        }
    }

    private void closeMarkers() {
        markers.values().forEach(Subscription::close);
        markers.clear();
    }

    private void draw() {
        dirty = false;
        var wanted = new HashSet<Waypoint>();
        String missing = settings.get(CrystalNucleus.WAYPOINTS) ? values.get(CrystalNucleus.MISSING).orElse("") : "";
        if (settings.get(WAYPOINTS)) book.spots(server).forEach((place, spot) -> {
            Crystal gem = place.crystal().orElse(null);
            if (gem != null && (!settings.get(CRYSTAL_PLACES) || missing.contains(gem.display))) return;
            if (spot.evidence() == Evidence.COMPASS && waypoints.on(MiningTab.CRYSTAL_HOLLOWS).stream()
                    .anyMatch(w -> !markers.containsKey(w) && HollowsPlace.byName(w.name()).orElse(null) == place)) return;
            boolean unsure = spot.evidence() == Evidence.AREA_ENTRY || spot.evidence() == Evidence.CHAT_SHARE;
            Vec3 p = spot.pos();
            wanted.add(new Waypoint(place.name + (unsure ? ", about here" : ""), (int) p.x(), (int) p.y(), (int) p.z(), place.argb));
        });
        markers.entrySet().removeIf(entry -> {
            if (wanted.contains(entry.getKey())) return false;
            entry.getValue().close();
            return true;
        });
        shapes.set(wanted.stream().map(w -> new Shape.Label(w.center(), w.name(), w.argb(), true, true)).toList());
        for (Waypoint w : wanted) markers.computeIfAbsent(w, p -> waypoints.temporary(MiningTab.CRYSTAL_HOLLOWS, p));
    }
}
