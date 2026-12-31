package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.NucleusPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.world.ChatMarkers.Marker;
import io.github.maltenn.skyblockultimate.features.world.CoordinateParser.Found;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Local, unsaved destinations from the player's chosen channels. */
@RegisterFeature(id = "world.chat_coords")
public final class ChatCoords implements Feature {
    public static final Setting<Boolean> PARTY = Channel.PARTY.setting;
    public static final Setting<Boolean> COOP = Channel.COOP.setting;
    public static final Setting<Boolean> PRIVATE = Channel.PRIVATE.setting;
    public static final Setting<Boolean> GUILD = Channel.GUILD.setting;
    public static final Setting<Boolean> OFFICER = Channel.OFFICER.setting;
    public static final Setting<Boolean> PUBLIC = Channel.PUBLIC.setting;
    public static final Setting<Boolean> BARE = Setting.toggle("world.chat_coords.bare", true).more();
    public static final Setting<String> IGNORE = Setting.text("world.chat_coords.ignore", "");
    public static final Setting<Long> SECONDS = Setting.wholeNumber("world.chat_coords.seconds", 180, 15, 1800).main();
    public static final Setting<Long> MAX_MARKERS = Setting.wholeNumber("world.chat_coords.max_markers", 6, 1, 20);
    public static final Setting<Boolean> CLEAR_ON_ARRIVAL = Setting.toggle("world.chat_coords.clear_on_arrival", true).more();
    public static final Setting<Boolean> BEAM = Setting.toggle("world.chat_coords.beam", true);
    public static final Setting<Boolean> NOTIFY = Setting.toggle("world.chat_coords.notify", false);
    public static final Setting<Boolean> SOUND = Setting.toggle("world.chat_coords.sound", false);

    static final ValueKey<Long> COUNT = ValueKey.of("world.chat_markers", Long.class);
    static final ValueKey<String> NEWEST = ValueKey.of("world.chat_marker", String.class);
    static final ValueKey<Double> DISTANCE = ValueKey.of("world.chat_marker_distance", Double.class);
    static final Id ADDED = Id.of("world.chat_marker_added");
    static final Id REACHED = Id.of("world.chat_marker_reached");

    private record Registration(Waypoint waypoint, Subscription handle) {}
    private final Map<Marker, Registration> registered = new HashMap<>();
    private FeatureContext context;
    private Settings settings;
    private InstantSource clock;
    private Waypoints waypoints;
    private PlayerPosition position;
    private String[] ignoredNames;
    private WorldShapes.Handle shapes;
    private static final Setting<Boolean> ENABLED = Setting.toggle("world.chat_coords.enabled", true);
    private static final AcrossWarps<ChatMarkers> MARKED = new AcrossWarps<>(() -> new ChatMarkers(180, 6));
    private ChatMarkers markers;
    private ValuePublisher<Long> count;
    private ValuePublisher<String> newest;
    private ValuePublisher<Double> distance;
    private Subscription publicChat;
    private Subscription timer;
    private String island;
    private long lastDraw;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        waypoints = context.service(Waypoints.class);
        position = context.service(PlayerPosition.class);
        ignore(settings.get(IGNORE));
        context.own(settings.onChange(IGNORE, this::ignore));
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.category(MarkerLook.SHARED);
        Values values = context.service(Values.class);
        markers = MARKED.of(values);
        markers.configure(settings.get(SECONDS), settings.get(MAX_MARKERS).intValue(), clock.millis());
        count = context.own(values.publish(COUNT));
        newest = context.own(values.publish(NEWEST));
        distance = context.own(values.publish(DISTANCE));
        count.set(0L);
        island = values.get(SkyblockValues.ISLAND).orElse("");
        context.own(values.observe(SkyblockValues.ISLAND, next -> {
            island = next.orElse("");
            refresh(true);
        }));
        context.own(this::closeResources);
        // Diana sharing noticed that a shared mob is dead or gone.
        context.own(context.service(Triggers.class).listen(DianaShare.CLEARED, fields -> {
            if (List.of("dead", "died", "not_found").contains(fields.get("reason")) && fields.get("sender") instanceof String sender
                    && markers.ended(sender, note -> DianaShare.kind(note, Set.of()) != null)) refresh(true);
        }));
        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), ChatCoordPatterns.CHANNEL, match -> {
            switch (match.group("channel")) {
                case "Party" -> accept(Channel.PARTY, match);
                case "Guild" -> accept(Channel.GUILD, match);
                case "Officer" -> accept(Channel.OFFICER, match);
                case "Co-op" -> accept(Channel.COOP, match);
                default -> { } // Unknown channel in a data override: do not trust it.
            }
        }));
        context.own(chat.on(context.featureId(), ChatCoordPatterns.PRIVATE, m -> accept(Channel.PRIVATE, m)));
        listenPublic(settings.get(PUBLIC));
        context.own(settings.onChange(PUBLIC, this::listenPublic));
        for (Setting<?> setting : List.of(PARTY, COOP, PRIVATE, GUILD, OFFICER, PUBLIC, BARE, IGNORE,
                SECONDS, MAX_MARKERS, CLEAR_ON_ARRIVAL, BEAM, NOTIFY, SOUND)) {
            context.own(settings.onChange(setting, ignored -> {
                markers.configure(settings.get(SECONDS), settings.get(MAX_MARKERS).intValue(), clock.millis());
                refresh(true);
            }));
        }
        refresh(true);
    }

    private void listenPublic(boolean enabled) {
        if (publicChat != null) publicChat.close();
        publicChat = enabled ? context.service(ChatPatterns.class).on(context.featureId(),
                ChatCoordPatterns.PUBLIC, m -> accept(Channel.PUBLIC, m)) : null;
    }

    private void closeResources() {
        if (!settings.get(ENABLED)) markers.clear();
        if (publicChat != null) publicChat.close();
        if (timer != null) timer.close();
        registered.values().forEach(r -> r.handle.close());
        registered.clear();
    }

    private void ignore(String csv) {
        ignoredNames = csv.split(",");
        for (int i = 0; i < ignoredNames.length; i++) ignoredNames[i] = ignoredNames[i].strip();
    }

    private void accept(Channel channel, TextMatch match) {
        if (island.isBlank() || !settings.get(channel.setting)) return;
        String sender = match.group("sender");
        for (String ignored : ignoredNames) {
            if (sender.equalsIgnoreCase(ignored)) return;
        }
        if (island.equals("crystal_hollows") && NucleusPatterns.SHARE.compiled().matcher(match.text()).matches()) return;
        new CoordinateParser(settings.get(BARE)).parse(match.group("message"))
                .ifPresent(point -> share(channel, sender, grounded(point)));
    }

    /** People send where they are, also in the middle of a jump. */
    private Found grounded(Found point) {
        if (!Islands.id(island).equals("hub")) return point;
        return new Found(point.x(), HubTerrain.hub().stand(point.x(), point.y(), point.z()), point.z(), point.note());
    }

    private void share(Channel channel, String sender, Found point) {
        // Compare by identity so a saved waypoint with identical fields still blocks a share.
        List<Waypoint> others = waypoints.on(island);
        if (!registered.isEmpty()) {
            var own = new IdentityHashMap<Waypoint, Boolean>(registered.size());
            for (Registration r : registered.values()) own.put(r.waypoint, true);
            var remaining = new ArrayList<Waypoint>(others.size());
            for (Waypoint w : others) if (!own.containsKey(w)) remaining.add(w);
            others = remaining;
        }
        long now = clock.millis();
        Optional<Marker> result = markers.add(island, sender, channel, point, others, now);
        Optional<Vec3> feet = position.feet();
        update(now, feet, true);
        if (result.isEmpty()) return;
        Marker marker = result.get();
        double metres = feet.map(p -> rounded(p.distanceTo(marker.waypoint().center()))).orElse(-1.0);
        context.service(Triggers.class).fire(ADDED, Map.of("sender", sender, "channel", channel.id,
                "x", marker.x(), "y", marker.y(), "z", marker.z(), "note", point.note(),
                "merged", marker.senders().size() > 1, "distance", metres));
        Alerts alerts = context.service(Alerts.class);
        if (settings.get(NOTIFY)) {
            alerts.asked("Marker from " + sender + (metres < 0 ? "" : ", " + Math.round(metres) + " m"), 3);
        }
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
    }

    private void refresh(boolean force) {
        long now = clock.millis();
        Optional<Vec3> feet = position.feet();
        List<Marker> reached = markers.refresh(island, settings.get(CLEAR_ON_ARRIVAL) ? feet : Optional.empty(), now);
        update(now, feet, force);
        for (Marker m : reached) {
            context.service(Triggers.class).fire(REACHED, Map.of("sender", m.senders().getFirst(),
                    "x", m.x(), "y", m.y(), "z", m.z()));
        }
    }

    private void update(long now, Optional<Vec3> feet, boolean redraw) {
        List<Marker> live = markers.current(now);
        if (redraw || live.size() != registered.size()) {
            sync(live);
            redraw = true;
        }
        Marker latest = null;
        double nearest = Double.POSITIVE_INFINITY;
        for (Marker m : live) {
            if (!m.island().equals(island)) continue;
            latest = m;
            if (feet.isPresent()) nearest = Math.min(nearest, feet.get().distanceTo(registered.get(m).waypoint.center()));
            if (markers.alpha(m, lastDraw) - markers.alpha(m, now) >= 0.1) redraw = true;
        }
        if (redraw) draw(live, now);
        count.set((long) live.size());
        if (latest == null) newest.clear();
        else newest.set(registered.get(latest).waypoint.name());
        if (Double.isFinite(nearest)) distance.set(rounded(nearest));
        else distance.clear();

        if (live.isEmpty() && timer != null) {
            timer.close();
            timer = null;
        } else if (!live.isEmpty() && timer == null) {
            timer = context.scheduler().every(10, () -> refresh(false));
        }
    }

    private void sync(List<Marker> live) {
        registered.entrySet().removeIf(entry -> {
            if (live.contains(entry.getKey())) return false;
            entry.getValue().handle.close();
            return true;
        });
        for (Marker marker : live) {
            registered.computeIfAbsent(marker, m -> {
                Waypoint w = m.waypoint();
                return new Registration(w, waypoints.temporary(m.island(), w));
            });
        }
    }

    private void draw(List<Marker> live, long now) {
        List<Shape> next = new ArrayList<>();
        for (Marker m : live) {
            if (!m.island().equals(island)) continue;
            Waypoint w = registered.get(m).waypoint;
            int color = (int) Math.round(255 * markers.alpha(m, now)) << 24 | (w.argb() & 0xFFFFFF);
            next.add(new Shape.Outline(Box.block(w.x(), w.y(), w.z()), color, false, true));
            if (settings.get(BEAM)) next.add(new Shape.Beam(w.center(), color));
            next.add(new Shape.Label(w.center().add(0, 1.5, 0), w.name(), color, true, true));
        }
        shapes.set(next);
        lastDraw = now;
    }

    private static double rounded(double metres) {
        return Math.round(metres * 10) / 10.0;
    }
}
