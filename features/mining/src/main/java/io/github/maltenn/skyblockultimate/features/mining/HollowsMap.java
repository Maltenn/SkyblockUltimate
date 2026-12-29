package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.InstantSource;
import java.util.BitSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@RegisterFeature(id = "mining.hollows_map", islands = {MiningTab.CRYSTAL_HOLLOWS})
public final class HollowsMap implements Feature {
    private static final String ID = "mining.hollows_map";
    public static final Setting<String> SHOW = Setting.choice(ID + ".show", "moving", "moving", "always");
    public static final Setting<Long> CELL = Setting.wholeNumber(ID + ".cell", 3, 2, 5);
    public static final Setting<Boolean> ROTATE = Setting.toggle(ID + ".rotate", false);
    public static final Setting<Boolean> PLACES = Setting.toggle(ID + ".places", true);
    public static final Setting<Boolean> EXPLORED = Setting.toggle(ID + ".explored", true);
    public static final Setting<Boolean> COMPASS = Setting.toggle(ID + ".compass", true);
    public static final Setting<Boolean> SEARCH = Setting.toggle(ID + ".search", true);

    public static final Setting<Boolean> TERRAIN = Setting.toggle(ID + ".terrain", true);

    static final ValueKey<String> CELL_VALUE = ValueKey.of(ID + "_cell", String.class);
    static final ValueKey<Long> WALKED = ValueKey.of(ID + "_explored", Long.class);
    static final ValueKey<String> ZONE = ValueKey.of(ID + "_search", String.class);
    static final ValueKey<String> CRYSTAL = ValueKey.of(ID + "_search_crystal", String.class);
    static final ValueKey<Long> PERCENT = ValueKey.of(ID + "_search_explored", Long.class);
    static final ValueKey<HollowsMapModel> CARD = ValueKey.of(ID + "_card", HollowsMapModel.class);
    static final ValueKey<Boolean> PINNED = ValueKey.of(ID + "_pinned", Boolean.class);
    private static final ValueKey<Boolean> FIRST = ValueKey.of(ID + "_first_move", Boolean.class);
    static final Id CHANGED = Id.of(ID + "_search_changed");

    private final ZoneMap map = new ZoneMap();
    private List<HollowsZone> zones;
    private long revision = -1;
    private Settings settings;
    private Values values;
    private PlayerPosition player;
    private InstantSource clock;
    private Triggers triggers;
    private HollowsBook book;
    private ValuePublisher<String> cell, zone, crystal;
    private ValuePublisher<Long> walked, percent;
    private ValuePublisher<Boolean> pinned, first;
    private ValuePublisher<HollowsMapModel> card;
    private HollowsMapModel previous;
    private String lastMissing;
    private long bookVersion, exploredVersion, firstUntil;
    private int lastCell = -1, known;
    private boolean dirty, moved;
    /** What the card shows, renewed once a second at most. */
    private HollowsTerrain shown = HollowsTerrain.NONE;
    private long nextTerrain;
    private static final long TERRAIN_EVERY = 1000;

    @Override public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        player = context.service(PlayerPosition.class);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        book = HollowsBook.of(values, settings, clock.millis());
        context.own((Subscription) () -> book.flush(settings, clock.millis()));
        cell = context.own(values.publish(CELL_VALUE));
        zone = context.own(values.publish(ZONE));
        crystal = context.own(values.publish(CRYSTAL));
        walked = context.own(values.publish(WALKED));
        percent = context.own(values.publish(PERCENT));
        card = context.own(values.publish(CARD));
        pinned = context.own(values.publish(PINNED));
        first = context.own(values.publish(FIRST));
        map.load(settings.get(AreaWalls.LEARNED));
        context.own((Subscription) this::clear);
        context.own(settings.onChange(AreaWalls.LEARNED, map::load));
        for (var option : List.of(SHOW, CELL, ROTATE, PLACES, EXPLORED, COMPASS, SEARCH, TERRAIN)) {
            context.own(settings.onChange(option, ignored -> dirty = true));
        }
        context.own(values.observe(SkyblockValues.SERVER, ignored -> clear()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> clear()));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("hud." + ID)
                .show(Show.WHEN_ACTIVE).activity(CELL_VALUE, HollowsLocations.KNOWN).rows(2)
                .placement(Placement.below(Id.of("mining.area_walls"), 4))
                .content(r -> {
                    // HudRuntime subscribes only to dependencies read by this widget.
                    boolean moved = r.get(CELL_VALUE).isPresent();
                    r.get(HollowsLocations.KNOWN);
                    var model = r.get(CARD).orElse(null);
                    boolean expanded = r.get(HudWidget.EXPANDED).orElse(false);
                    if (!expanded && !moved && model != HollowsMapModel.PREVIEW
                            && !r.get(PINNED).orElse(false) && !r.get(FIRST).orElse(false)) return Element.EMPTY;
                    return HollowsMapCard.render(model, expanded);
                })
                .happening(r -> r.get(PINNED).orElse(false) || r.get(FIRST).orElse(false))
                .preview(CARD, HollowsMapModel.PREVIEW).build()));
        context.scheduler().every(4, this::sample);
    }

    private void clear() {
        previous = null;
        lastMissing = null;
        lastCell = -1;
        shown = HollowsTerrain.NONE;
        nextTerrain = 0;
        moved = false;
        firstUntil = 0;
        cell.clear();
        walked.clear();
        zone.clear();
        crystal.clear();
        percent.clear();
        card.clear();
        pinned.clear();
        first.clear();
    }

    private void sample() {
        Vec3 feet = player.feet().orElse(null);
        if (!ZoneMap.inside(feet)) {
            clear();
            return;
        }
        long now = clock.millis();
        String server = values.get(SkyblockValues.SERVER).orElse("");
        if (!server.isBlank()) book.arrive(server, now);
        var spots = book.spots(server);
        int index = HollowsGrid.index(feet.x(), feet.z());
        boolean tracking = settings.get(EXPLORED) && !server.isBlank();
        HollowsGrid grid = tracking ? book.explored(server) : null;
        if (tracking) grid.mark(index);
        // A happening predicate suppresses the first publication of an activity key.
        boolean crossed = lastCell >= 0 && lastCell != index;
        if (previous != null && ((!moved && crossed) || spots.size() > known)) {
            firstUntil = now + HudWidget.IDLE_SECONDS * 1000L;
            first.set(true);
        }
        if (crossed) {
            moved = true;
            cell.set(index % HollowsGrid.SIDE + "," + index / HollowsGrid.SIDE);
        }
        if (firstUntil > 0 && now >= firstUntil) {
            firstUntil = 0;
            first.clear();
        }
        lastCell = index;
        book.keep(settings, now);

        var look = player.look().orElse(null);
        terrain(tracking && settings.get(TERRAIN) ? book.terrain(server) : null, feet, look, now);
        String heading = look == null ? "" : HollowsMapModel.facing(look.yaw());
        int turn = look == null || !settings.get(ROTATE) ? HollowsMapModel.NORTH_UP : HollowsMapModel.turn(look.yaw());
        boolean below = feet.y() < map.floorY();
        var here = below ? HollowsZone.MAGMA : HollowsZone.of(values.get(AreaWalls.ZONE)
                .orElse(values.get(SkyblockValues.AREA).orElse("")));
        if (here == null) here = map.zoneAt(feet);
        String wanted = values.get(AreaWalls.WANTED).orElse("");
        String missing = settings.get(SEARCH) ? values.get(CrystalNucleus.MISSING).orElse(null) : null;
        int compass = compass(spots);
        if (previous != null && !dirty && revision == map.version() && bookVersion == book.version()
                && exploredVersion == book.exploredVersion() && Objects.equals(lastMissing, missing)
                && previous.player() == index && previous.turn() == turn && previous.heading().equals(heading) && previous.here() == here
                && (turn != HollowsMapModel.NORTH_UP || previous.terrain() == shown) && previous.below() == below && previous.wanted().equals(wanted) && previous.compass() == compass) return;

        if (revision != map.version()) {
            zones = HollowsGrid.zones(map);
            revision = map.version();
        }
        BitSet visited = tracking ? grid.snapshot() : new BitSet();
        if (tracking && grid.percent() > 0) walked.set((long) grid.percent());
        else walked.clear();
        if (settings.get(SHOW).equals("always")) pinned.set(true);
        else pinned.clear();
        var hint = HollowsSearch.next(missing, spots, zones, visited);
        publishSearch(hint, tracking, missing, spots);
        int separator = missing == null ? -1 : missing.indexOf(',');
        String summary = separator < 0 ? Objects.requireNonNullElse(missing, "") : missing.substring(0, separator);
        if (hint != null) summary = hint.crystal().display;
        var model = new HollowsMapModel(zones, visited, settings.get(PLACES) ? HollowsMapModel.pins(spots, feet, turn) : List.of(),
                compass, index, heading, here, below, wanted, settings.get(CELL).intValue(), hint, summary, tracking, turn,
                turn == HollowsMapModel.NORTH_UP ? shown : HollowsTerrain.NONE);
        if (!model.equals(previous)) card.set(model);
        previous = model;
        lastMissing = missing;
        known = spots.size();
        bookVersion = book.version();
        exploredVersion = book.exploredVersion();
        dirty = false;
    }

    /** One line along the crosshair, never a search through blocks. */
    private void terrain(HollowsTerrain terrain, Vec3 feet, Look look, long now) {
        if (terrain == null) {
            shown = HollowsTerrain.NONE;
            return;
        }
        var ray = player.aimAvailable() && !player.blinded() ? look : null;
        terrain.see(feet, ray, ray == null ? null : player.aim(HollowsTerrain.REACH).orElse(null), map.floorY());
        if (shown != HollowsTerrain.NONE && (now < nextTerrain || shown.version() == terrain.version())) return;
        nextTerrain = now + TERRAIN_EVERY;
        shown = terrain.copy();
    }

    private int compass(Map<HollowsPlace, HollowsBook.Spot> spots) {
        if (!settings.get(COMPASS) || !"solved".equals(values.get(WishingCompass.STATE).orElse(""))) return -1;
        var target = HollowsPlace.byName(values.get(WishingCompass.TARGET).orElse("")).orElse(null);
        if (target != null && spots.containsKey(target)) return -1;
        Long x = values.get(WishingCompass.X).orElse(null);
        Long z = values.get(WishingCompass.Z).orElse(null);
        return x == null || z == null ? -1 : HollowsGrid.index(x, z);
    }

    private void publishSearch(HollowsSearch hint, boolean tracking, String missing,
                               Map<HollowsPlace, HollowsBook.Spot> spots) {
        if (hint == null) {
            zone.clear();
            crystal.clear();
            percent.clear();
        } else {
            zone.set(hint.zone());
            crystal.set(hint.crystal().display);
            if (tracking) percent.set((long) hint.percent());
            else percent.clear();
        }
        var old = previous == null ? null : previous.search();
        if (old != null && missing != null && (!missing.contains(old.crystal().display)
                || spots.containsKey(HollowsPlace.byName(old.crystal().structure).orElseThrow()))
                && (hint == null || old.crystal() != hint.crystal())) {
            var change = hint == null ? old : hint;
            triggers.fire(CHANGED, Map.of("zone", change.zone(), "crystal", change.crystal().display,
                    "explored", (long) change.percent()));
        }
    }
}
