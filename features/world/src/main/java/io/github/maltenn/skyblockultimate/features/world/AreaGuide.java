package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.AreaChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.features.world.AreaAtlas.Point;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

@RegisterFeature(id = "world.areas")
public final class AreaGuide implements Feature, ModCommands.Command {
    public static final Setting<Boolean> LEARN = Setting.toggle("world.areas.learn", true);
    public static final Setting<Boolean> ENTER = Setting.toggle("world.areas.enter_line", false);
    static final Setting<String> LEARNED = Setting.text("world.areas.learned", "");
    private static final Setting<Boolean> LINE = Setting.toggle("world.guide_line.enabled", true);
    static final ValueKey<Long> KNOWN = ValueKey.of("world.areas_known", Long.class);
    static final ValueKey<String> TARGET = ValueKey.of("world.area_target", String.class);
    static final ValueKey<String> NEAREST = ValueKey.of("world.area_nearest", String.class);
    static final ValueKey<Long> DISTANCE = ValueKey.of("world.area_nearest_distance", Long.class);
    static final Id NEW_POINT = Id.of("world.area_learned");
    static final Id GUIDE = Id.of("world.area_guide");

    private record Wish(String island, String area, long expires) {}
    private static final class Memory { Wish wish; }
    private static final AcrossWarps<Memory> MEMORY = new AcrossWarps<>(Memory::new);
    private record Check(String area, Point point, long due) {}
    private final List<Check> checks = new ArrayList<>();
    private final AreaSampler sampler = new AreaSampler();
    private Memory memory;
    private Settings settings;
    private Values values;
    private Triggers triggers;
    private Waypoints waypoints;
    private InstantSource clock;
    private PlayerPosition player;
    private Alerts alerts;
    private AreaAtlas atlas;
    private ValuePublisher<Long> known, distance;
    private ValuePublisher<String> target, nearest;
    private Subscription marker;
    private Subscription sampling;
    private FeatureContext context;
    private String island, mode, saved, guiding, closest;
    private Point destination;
    private long metres = -1, nextSave;
    private boolean dirty, forgotten;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        values = context.service(Values.class);
        memory = MEMORY.of(values);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        player = context.service(PlayerPosition.class);
        waypoints = context.service(Waypoints.class);
        clock = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        known = context.own(values.publish(KNOWN));
        target = context.own(values.publish(TARGET));
        nearest = context.own(values.publish(NEAREST));
        distance = context.own(values.publish(DISTANCE));
        saved = settings.get(LEARNED);
        atlas = AreaAtlas.decode(saved);
        nextSave = clock.millis() + 30000;
        relocate();
        context.own(settings.onChange(LEARNED, text -> {
            if (text.equals(saved)) return;
            saved = text;
            atlas = AreaAtlas.decode(text);
            checks.clear();
            dirty = false;
            known.set((long) atlas.names(island).size());
        }));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> relocate()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> relocate()));
        context.own(values.observe(SkyblockValues.ALPHA, ignored -> sampler.reset(clock.millis())));
        context.on(AreaChanged.class, this::entered);
        context.own(triggers.listen(GuideLine.CLEARED, data -> {
            if (guiding != null && "arrived".equals(data.get("reason")) && !guiding.equals(current()))
                checks.add(new Check(guiding, destination, clock.millis() + 3000));
            release();
        }));
        context.own(context.service(ModCommands.class).add(context.featureId(), "area", this));
        context.own(() -> {
            release();
            save();
        });
    }

    private void relocate() {
        if (sampling != null) sampling.close();
        sampling = context.scheduler().every(20, this::sample);
        mode = values.get(SkyblockValues.ISLAND).orElse("");
        island = Islands.id(mode);
        sampler.reset(clock.millis());
        forgotten = false;
        checks.clear();
        known.set((long) atlas.names(island).size());
        publish(null, -1);
    }

    private void release() {
        if (marker != null) marker.close();
        marker = null;
        guiding = null;
        destination = null;
        target.clear();
    }

    private void save() {
        if (!dirty) return;
        dirty = false;
        saved = atlas.encode();
        if (!saved.equals(settings.get(LEARNED))) settings.set(LEARNED, saved);
        nextSave = clock.millis() + 30000;
    }

    private void changed() {
        dirty = true;
        known.set((long) atlas.names(island).size());
    }

    private String current() { return values.get(SkyblockValues.AREA).orElse(""); }
    private boolean alpha() { return values.get(SkyblockValues.ALPHA).orElse(false); }

    private void entered(AreaChanged event) {
        String name = event.current();
        forgotten = false;
        checks.removeIf(check -> check.area.equals(name));
        if (name.equals(guiding)) triggers.fire(GuideLine.GUIDED_ARRIVAL, Map.of());
        if (alpha()) return;
        Vec3 feet = player.feet().orElse(null);
        long now = clock.millis();
        Point point = sampler.change(island, event.previous().orElse(null), name, feet, now);
        if (point != null) {
            if (settings.get(ENTER)) alerts.line("Entered " + name, 2);
            learn(name, point);
        }
        resume(name, feet, now);
    }

    private void learn(String name, Point point) {
        if (!settings.get(LEARN) || !atlas.add(island, name, point)) return;
        changed();
        triggers.fire(NEW_POINT, Map.of("island", island, "area", name, "x", point.x(), "y", point.y(),
                "z", point.z(), "entrance", point.entrance()));
    }

    private void sample() {
        long now = clock.millis();
        String here = current();
        // No sidebar yet and no local destinations: there is nothing to measure.
        Vec3 feet = here.isEmpty() && atlas.names(island).isEmpty() ? null : player.feet().orElse(null);
        if (!alpha()) {
            Point point = sampler.sample(island, here, feet, now, forgotten || atlas.names(island).contains(here));
            if (point != null) learn(here, point);
            for (int i = checks.size() - 1; i >= 0; i--) {
                Check check = checks.get(i);
                if (now < check.due) continue;
                checks.remove(i);
                if (!check.area.equals(here) && atlas.remove(island, check.area, check.point)) changed();
            }
            resume(here, feet, now);
        }
        if (dirty && now >= nextSave) save();
        String name = null;
        double best = Double.POSITIVE_INFINITY;
        if (feet != null) {
            for (String other : atlas.names(island)) {
                if (other.equals(here)) continue;
                Point p = atlas.nearest(island, other, feet);
                double d = p.distance(feet);
                if (other.equals(guiding) && d + 15 <= destination.distance(feet))
                    guide(other, p, feet, true, null);
                if (d < best) {
                    name = other;
                    best = d;
                }
            }
        }
        publish(name, name == null ? -1 : Math.round(best));
    }

    private void publish(String name, long blocks) {
        if (!java.util.Objects.equals(name, closest)) {
            closest = name;
            if (name == null) nearest.clear();
            else nearest.set(name);
        }
        if (blocks != metres) {
            metres = blocks;
            if (blocks < 0) distance.clear();
            else distance.set(blocks);
        }
    }

    private void resume(String here, Vec3 feet, long now) {
        Wish wish = memory.wish;
        if (wish == null) return;
        if (now >= wish.expires) {
            memory.wish = null;
            return;
        }
        if (!wish.island.equals(island) || here.isEmpty() || here.equalsIgnoreCase("None") || feet == null) return;
        memory.wish = null;
        Point p = atlas.nearest(island, wish.area, feet);
        if (p != null && !here.equals(wish.area) && settings.get(LINE))
            guide(wish.area, p, feet, false, "arrived_by_warp");
    }

    private void guide(String name, Point p, Vec3 feet, boolean quiet, String source) {
        // Replacing a line synchronously clears its old marker and target.
        triggers.fire(GuideLine.GUIDE, Map.of("x", p.x(), "y", p.y(), "z", p.z(), "name", name, "quiet", quiet));
        if (!values.get(GuideLine.ACTIVE).orElse(false)) return;
        guiding = name;
        destination = p;
        target.set(name);
        marker = waypoints.temporary(mode, new Waypoint(name, p.x(), p.y(), p.z(), 0xFF7AA2F7));
        if (!quiet) triggers.fire(GUIDE, Map.of("area", name, "distance", Math.round(p.distance(feet)), "source", source));
    }

    private List<String> sorted(Vec3 feet) {
        var names = new ArrayList<>(atlas.names(island));
        if (feet != null) names.sort(Comparator.comparingDouble(n -> atlas.nearest(island, n, feet).distance(feet)));
        return names;
    }

    @Override
    public List<String> suggest(String typed) {
        var names = sorted(player.feet().orElse(null));
        names.add("off");
        names.add("forget ");
        return names;
    }

    private String list(Vec3 feet) {
        var reply = new StringJoiner(" · ");
        if (guiding != null) reply.add("To " + guiding + " · " + Math.round(destination.distance(feet)) + " m");
        int shown = 0;
        for (String name : sorted(feet)) {
            if (name.equals(current())) continue;
            Point p = atlas.nearest(island, name, feet);
            reply.add(name + " " + Math.round(p.distance(feet)) + " m "
                    + IncomingShares.compass(p.x() + .5 - feet.x(), p.z() + .5 - feet.z()));
            if (++shown == 5) break;
        }
        return reply.length() == 0 ? "No areas known here yet. Walk through them once." : reply.toString();
    }

    @Override
    public String run(String input) {
        memory.wish = null;
        if (input.equalsIgnoreCase("off") || input.equalsIgnoreCase("stop")) {
            if (guiding == null) return "No area line";
            triggers.fire(GuideLine.COMMAND, Map.of("text", "off"));
            return "";
        }
        if (input.isEmpty()) return list(position());
        boolean forget = input.regionMatches(true, 0, "forget ", 0, 7);
        String query = forget ? input.substring(7).strip() : input;
        String here = current();
        if (!forget && AreaSampler.allowed(island, here) && AreaAtlas.fold(here).equals(AreaAtlas.fold(query)))
            return "You are in " + here;
        List<String> matches = atlas.find(island, query);
        if (matches.size() > 1) throw ambiguous(matches);
        if (matches.isEmpty()) {
            if (forget) throw unknown(query);
            return elsewhere(query);
        }
        String name = matches.getFirst();
        if (forget) {
            if (name.equals(guiding)) triggers.fire(GuideLine.COMMAND, Map.of("text", "off"));
            if (name.equals(here)) forgotten = true;
            atlas.forget(island, name);
            changed();
            return "Forgot " + name;
        }
        if (name.equals(here)) return "You are in " + name;
        requireLine();
        Vec3 feet = position();
        guide(name, atlas.nearest(island, name, feet), feet, false, "command");
        return "";
    }

    private Vec3 position() {
        return player.feet().orElseThrow(() -> new IllegalArgumentException("Position unknown, try again"));
    }

    private void requireLine() {
        if (!settings.get(LINE)) throw new IllegalArgumentException("Guide line is off. /sbu settings guide line");
    }

    private static IllegalArgumentException ambiguous(List<String> matches) {
        return new IllegalArgumentException("Which one? " + String.join(", ", matches.subList(0, Math.min(4, matches.size()))));
    }

    private static IllegalArgumentException unknown(String query) {
        return new IllegalArgumentException("Not been to \"" + query + "\" yet");
    }

    private String elsewhere(String query) {
        var matches = new ArrayList<String>();
        String id = "", name = "";
        for (String other : atlas.islands()) {
            if (other.equals(island)) continue;
            for (String match : atlas.find(other, query)) {
                id = other;
                name = match;
                matches.add(match + " (" + other + ")");
            }
        }
        if (matches.isEmpty()) throw unknown(query);
        if (matches.size() > 1) throw ambiguous(matches);
        requireLine();
        memory.wish = new Wish(id, name, clock.millis() + 120000);
        return name + " is on another island" + warp(id, name);
    }

    private String warp(String id, String name) {
        LandingBook book = LandingBook.decode(settings.get(WarpSuggest.LEARNED));
        book.manual(settings.get(WarpSuggest.LANDINGS));
        return book.usable(id).stream().min(Comparator.comparingDouble(landing ->
                atlas.nearest(id, name, landing.center()).distance(landing.center())))
                .map(LandingBook.Landing::id)
                .or(() -> WarpList.BUNDLED.on(id).stream().map(WarpList.Warp::id)
                        .filter(key -> book.access(key) != LandingBook.Access.LOCKED).findFirst())
                .map(key -> " · /warp " + key).orElse("");
    }
}
