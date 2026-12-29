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
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.features.mining.TunnelsFootprint.Area;
import io.github.maltenn.skyblockultimate.features.mining.TunnelsMapModel.Pin;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;

@RegisterFeature(id = "mining.tunnels_map", islands = {"dwarven_mines", MiningTab.DWARVEN_MINES}, enabledByDefault = true)
public final class TunnelsMap implements Feature {
    private static final String ID = "mining.tunnels_map";
    public static final Setting<String> SHOW = Setting.choice(ID + ".show", "moving", "moving", "always");
    public static final Setting<String> SIZE = Setting.choice(ID + ".size", "normal", "small", "normal", "large");
    public static final Setting<Long> CELL = Setting.wholeNumber(ID + ".cell", 3, 2, 5);
    public static final Setting<Boolean> LEARN = Setting.toggle(ID + ".learn", true).more();
    public static final Setting<Boolean> GROUND = Setting.toggle(ID + ".ground", true);
    public static final Setting<Boolean> VEINS = Setting.toggle(ID + ".veins", true);
    public static final Setting<Boolean> LANDMARKS = Setting.toggle(ID + ".landmarks", true);
    public static final Setting<Boolean> PORTAL = Setting.toggle(ID + ".portal", true);
    public static final Setting<Boolean> CAMP = Setting.toggle(ID + ".camp", true);
    public static final Setting<String> LEARNED = Setting.text(ID + ".learned", "");

    static final ValueKey<String> CELL_VALUE = ValueKey.of(ID + "_cell", String.class);
    static final ValueKey<Long> KNOWN = ValueKey.of(ID + "_known", Long.class);
    static final ValueKey<String> LEVEL = ValueKey.of(ID + "_level", String.class);
    static final ValueKey<Long> CAMP_DISTANCE = ValueKey.of(ID + "_camp_distance", Long.class);
    static final ValueKey<String> CAMP_DIRECTION = ValueKey.of(ID + "_camp_direction", String.class);
    static final ValueKey<Boolean> PORTAL_VALUE = ValueKey.of(ID + "_portal", Boolean.class);
    static final ValueKey<Boolean> PINNED = ValueKey.of(ID + "_pinned", Boolean.class);
    static final ValueKey<TunnelsMapModel> CARD = ValueKey.of(ID + "_card", TunnelsMapModel.class);

    private Settings settings;
    private Values values;
    private PlayerPosition player;
    private WalkedPaths paths;
    private List<WalkedPaths.Stretch> ways = List.of();
    private List<TunnelsGround.Cell> ground = List.of();
    private InstantSource clock;
    private ValuePublisher<String> cell, level, direction;
    private ValuePublisher<Long> known, distance;
    private ValuePublisher<Boolean> portal, pinned;
    private ValuePublisher<TunnelsMapModel> card;
    private TunnelsFootprint map;
    private TunnelsMapModel previous;
    private List<Pin> seen = List.of(), veins = List.of(), places = List.of();
    private List<GemVein> unseen = List.of();
    private List<Waypoint> overrides;
    private Pin opening;
    private String saved, wanted = "";
    private long savedVersion, nextSave, threshold, wakeUntil;
    private boolean dirty, moved, wasCold;
    private int lastX, lastZ, lastY;

    @Override public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        player = context.service(PlayerPosition.class);
        clock = context.service(InstantSource.class);
        paths = context.service(WalkedPaths.class);
        cell = context.own(values.publish(CELL_VALUE));
        known = context.own(values.publish(KNOWN));
        level = context.own(values.publish(LEVEL));
        distance = context.own(values.publish(CAMP_DISTANCE));
        direction = context.own(values.publish(CAMP_DIRECTION));
        portal = context.own(values.publish(PORTAL_VALUE));
        pinned = context.own(values.publish(PINNED));
        card = context.own(values.publish(CARD));
        load(settings.get(LEARNED));
        nextSave = clock.millis() + 30000;
        loadVeins(settings.get(TunnelGems.LEARNED));
        var waypoints = context.service(Waypoints.class);
        overrides = waypoints.savedOn(MiningTab.DWARVEN_MINES);
        loadPlaces(settings.get(CommissionRoute.LEARNED));
        context.own(waypoints.onChange(() -> {
            var points = waypoints.savedOn(MiningTab.DWARVEN_MINES);
            if (points.equals(overrides)) return;
            overrides = points;
            loadPlaces(settings.get(CommissionRoute.LEARNED));
        }));
        thresholds(settings.get(Cold.THRESHOLDS));
        context.own((Subscription) this::save);
        context.own(settings.onChange(LEARNED, this::load));
        context.own(settings.onChange(TunnelGems.LEARNED, this::loadVeins));
        context.own(settings.onChange(CommissionRoute.LEARNED, this::loadPlaces));
        context.own(settings.onChange(Cold.THRESHOLDS, this::thresholds));
        for (var option : List.of(SHOW, SIZE, CELL, LEARN, GROUND, VEINS, LANDMARKS, PORTAL, CAMP)) {
            context.own(settings.onChange(option, ignored -> dirty = true));
        }
        context.own(values.observe(SkyblockValues.SERVER, ignored -> clear()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> clear()));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("hud." + ID)
                .show(Show.WHEN_ACTIVE).activity(CELL_VALUE, PORTAL_VALUE, CAMP_DISTANCE).rows(2)
                .placement(Placement.below(Id.of("mining.tunnel_gems"), 4))
                .content(r -> {
                    boolean moving = r.get(CELL_VALUE).isPresent();
                    r.get(PORTAL_VALUE);
                    r.get(CAMP_DISTANCE);
                    var model = r.get(CARD).orElse(null);
                    boolean expanded = r.get(HudWidget.EXPANDED).orElse(false);
                    if (!expanded && !moving && model != TunnelsMapModel.PREVIEW
                            && !r.get(PINNED).orElse(false)) return Element.EMPTY;
                    return TunnelsMapCard.render(model, expanded);
                })
                .happening(r -> r.get(PINNED).orElse(false))
                .preview(CARD, TunnelsMapModel.PREVIEW).build()));
        context.scheduler().every(4, this::sample);
    }

    private void load(String text) {
        if (text.equals(saved)) return;
        saved = text;
        map = TunnelsFootprint.load(text);
        savedVersion = text.length() > TunnelsFootprint.BYTES ? -1 : map.version();
        dirty = true;
    }

    private void save() {
        if (map.version() == savedVersion) return;
        saved = map.save();
        savedVersion = map.version();
        settings.set(LEARNED, saved);
    }

    private void thresholds(String text) {
        threshold = 101;
        for (String entry : text.split(",")) {
            try {
                int step = Integer.parseInt(entry.strip());
                if (step > 0 && step < threshold) threshold = step;
            } catch (NumberFormatException ignored) {
                // Cold ignores invalid steps.
            }
        }
        if (threshold == 101) threshold = 50;
    }

    private void loadVeins(String text) {
        var book = new VeinBook();
        book.load(text);
        seen = book.known().stream().map(v -> new Pin(v.gem().label(), v.anchor(), v.gem())).toList();
        unseen = TunnelSpots.unseen(book.known());
        joinVeins();
    }

    private boolean marked(Vec3 vein) {
        for (var place : places) {
            if (place.pos().distanceTo(vein) <= TunnelSpots.NEAR) return true;
        }
        return false;
    }

    /** Bundled places after the player's own veins, without those a commission mark already stands for. */
    private void joinVeins() {
        veins = new ArrayList<>(seen);
        for (var v : unseen) {
            if (!marked(v.anchor())) veins.add(new Pin(v.gem().label(), v.anchor(), v.gem(), true));
        }
        dirty = true;
    }

    private void loadPlaces(String text) {
        var book = new CommissionPlaces(MiningTab.DWARVEN_MINES, text);
        places = new ArrayList<>();
        for (String name : book.names()) {
            if (!name.startsWith("Glacite ") && !name.equals("Great Ice Wall") && !name.equals(Area.CAMP.label)) continue;
            // Match CommissionRoute's player overrides without modifying its book.
            Waypoint override = null;
            for (var point : overrides) {
                if (point.name().equalsIgnoreCase(name)) override = point;
                if (point.name().equalsIgnoreCase("cr " + name)) {
                    override = point;
                    break;
                }
            }
            if (override != null) {
                places.add(new Pin(name, override.center(), null));
                continue;
            }
            for (var s : book.spots(name)) {
                if (s.source().own()) {
                    places.add(new Pin(name, s.pos(), null));
                }
            }
        }
        joinVeins();
    }

    private void clear() {
        previous = null;
        moved = false;
        opening = null;
        wakeUntil = 0;
        cell.clear();
        known.clear();
        level.clear();
        distance.clear();
        direction.clear();
        portal.clear();
        pinned.clear();
        card.clear();
    }

    private void sample() {
        long now = clock.millis();
        Area area = Area.of(values.get(SkyblockValues.AREA).orElse(""));
        var feet = player.feet().orElse(null);
        if (area == null || feet == null || !Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("dwarven_mines")) {
            if (previous != null) clear();
            flush(now);
            return;
        }
        var mapped = settings.get(GROUND) ? paths.mappedGround() : List.<WalkedPaths.Stretch>of();
        if (mapped != ways) {
            ways = mapped;
            ground = TunnelsGround.cells(mapped);
            dirty = true;
        }
        int x = TunnelsFootprint.cell(feet.x()), z = TunnelsFootprint.cell(feet.z());
        long before = map.version();
        if (settings.get(LEARN)) map.mark(x, z, area, (int) Math.floor(feet.y()));
        flush(now);
        boolean crossed = previous != null && (x != lastX || z != lastZ);
        boolean open = values.get(Mineshafts.PORTAL).isPresent();
        if (!open) opening = null;
        else if (opening == null) opening = new Pin("Mineshaft", feet, null);
        boolean visible = open && settings.get(PORTAL);
        boolean cold = settings.get(CAMP) && (area == Area.TUNNELS || area == Area.LAKE)
                && values.get(Cold.LEVEL).orElse(0L) >= threshold;
        var look = player.look().orElse(null);
        String heading = look == null ? "" : HollowsMapModel.facing(look.yaw());
        String request = values.get(TunnelGems.WANTED).orElse("");
        if (wakeUntil != 0 && now >= wakeUntil) {
            wakeUntil = 0;
            if (!settings.get(SHOW).equals("always")) pinned.clear();
        }
        if (previous != null && !dirty && !crossed && before == map.version() && previous.full() == map.full()
                && lastY == (int) Math.floor(feet.y()) && area.label.equals(previous.here()) && cold == wasCold && visible == previous.portal()
                && request.equals(wanted)) {
            if (!heading.equals(previous.heading())) {
                previous = previous.facing(heading);
                card.set(previous);
            }
            return;
        }

        wanted = request;
        List<String> names = new ArrayList<>();
        if (settings.get(VEINS)) {
            for (String name : wanted.split(",")) if (!name.isBlank()) names.add(name.strip());
        }
        var layers = new TunnelsMapModel.Layers(settings.get(VEINS) ? veins : List.of(), places,
                settings.get(LANDMARKS) ? TunnelsMapModel.LANDMARKS : List.of(), names, visible ? opening : null, ground);
        var model = TunnelsMapModel.build(map, feet, area, heading, settings.get(SIZE),
                settings.get(CELL).intValue(), cold, layers);
        // The HUD treats the first publication of each activity key as a baseline.
        if (previous != null && (crossed && !moved || visible && !previous.portal()
                || cold && !wasCold && model.camp() != null)) wakeUntil = now + HudWidget.IDLE_SECONDS * 1000L;
        if (crossed) {
            moved = true;
            cell.set(x + "," + z);
        }
        if (wakeUntil > now || settings.get(SHOW).equals("always")) pinned.set(true);
        else pinned.clear();
        if (visible) portal.set(true);
        else portal.clear();
        if (model.count() > 0) known.set((long) model.count());
        else known.clear();
        if (model.level().isEmpty()) level.clear();
        else level.set(model.level());
        if (model.camp() != null) {
            distance.set(model.camp().meters());
            direction.set(model.camp().arrow());
        } else {
            distance.clear();
            direction.clear();
        }
        if (!model.equals(previous)) card.set(model);
        previous = model;
        lastX = x;
        lastZ = z;
        lastY = (int) Math.floor(feet.y());
        wasCold = cold;
        dirty = false;
    }

    private void flush(long now) {
        if (now >= nextSave && savedVersion != map.version()) {
            save();
            nextSave = now + 30000;
        }
    }
}
