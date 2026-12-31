package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.CommandAliases;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextInputs;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.features.world.LandingBook.Access;
import io.github.maltenn.skyblockultimate.features.world.LandingBook.Landing;
import io.github.maltenn.skyblockultimate.features.world.WarpList.Warp;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Compares local routes. The player alone decides whether to submit the edited chat field. */
@RegisterFeature(id = "world.warp_suggest")
public final class WarpSuggest implements Feature {
    private static final String PREFIX = "world.warp_suggest.";
    public static final Setting<Boolean> USE_MARKERS = Setting.toggle(PREFIX + "use_markers", true).more();
    public static final Setting<String> TARGET = Setting.text(PREFIX + "target", "");
    public static final Setting<Long> TARGET_MINUTES = Setting.wholeNumber(PREFIX + "target_minutes", 5, 1, 60);
    public static final Setting<Long> MIN_SAVING = Setting.wholeNumber(PREFIX + "min_saving", 50, 10, 500);
    public static final Setting<Long> WARP_COST = Setting.wholeNumber(PREFIX + "warp_cost", 15, 0, 200);
    public static final Setting<Boolean> IGNORE_HEIGHT = Setting.toggle(PREFIX + "ignore_height", true).more();
    public static final Setting<Boolean> ON_FOOT = Setting.toggle(PREFIX + "on_foot", true).more();
    public static final Setting<Long> REACHED = Setting.wholeNumber(PREFIX + "reached", 10, 2, 64);
    public static final Setting<String> IGNORE = Setting.text(PREFIX + "ignore", "");
    public static final Setting<String> SKIP_ISLANDS = Setting.text(PREFIX + "skip_islands", "the_rift");
    public static final Setting<String> LANDINGS = Setting.text(PREFIX + "landings", "");
    public static final Setting<Boolean> CHAT_HINT = Setting.toggle(PREFIX + "chat_hint", true);
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", false);
    public static final Setting<Boolean> HUD_LEARNING = Setting.toggle(PREFIX + "hud_learning", false).more().onlyIf(HUD);
    public static final Setting<Boolean> NOTIFY = Setting.toggle(PREFIX + "notify", false);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false);
    static final Setting<String> LEARNED = Setting.text(PREFIX + "learned", "");

    private static final ValueKey<Boolean> RITUAL = ValueKey.of("mayor.perk.mythological_ritual.active", Boolean.class);
    static final ValueKey<String> SUGGESTION = ValueKey.of("world.warp_suggestion", String.class);
    static final ValueKey<Long> SAVING = ValueKey.of("world.warp_saving", Long.class);
    static final ValueKey<Long> DISTANCE = ValueKey.of("world.warp_target_distance", Long.class);
    static final ValueKey<Long> KNOWN = ValueKey.of("world.warp_landings_known", Long.class);
    /** What is locked on this profile, for features that read the same book. */
    record Locks(String text) {}
    static final ValueKey<Locks> LOCKS = ValueKey.of("world.warp_locks", Locks.class);
    static final Id PROFILE = Id.of("world.warp_suggest");
    static final Id SUGGESTED = Id.of("world.warp_suggested");
    static final Id WARP_LEARNED = Id.of("world.warp_learned");
    /** The server refused a warp the player sent. */
    static final Id REFUSED = Id.of("world.warp_refused");

    private static final class Visit {
        final String island;
        final long firstSeen;
        final Set<String> announced = new HashSet<>();
        boolean reached;

        Visit(String island, long now) {
            this.island = island;
            firstSeen = now;
        }
    }

    /** Markers outlive a round trip, and a typed warp ends on another island. Both restart the feature. */
    private static final class Kept {
        private final Map<Waypoint, Visit> visits = new IdentityHashMap<>();
        private Warp pending;
        private long typedAt;
        /** The typed warp leads to another island than the one it was typed on. */
        private boolean crossing;
    }
    private static final AcrossWarps<Kept> KEPT = new AcrossWarps<>(Kept::new);
    /** The target when it was taken away. One that is put back close by with the same name is the same thing, moved. */
    private record Gone(Waypoint marker, Visit visit, long at) {}
    private static final long MOVES = 5_000;
    private static final double MOVED = 48;
    private Gone gone;
    private Kept kept;
    private Map<Waypoint, Visit> visits;
    private FeatureContext context;
    private InstantSource clock;
    private Settings settings;
    private Waypoints waypoints;
    private LandingBook book;
    private Tracker profile;
    private ValuePublisher<Locks> locks;
    private ValuePublisher<String> suggestion;
    private ValuePublisher<Long> saving, distance, known;
    private Subscription learning, planning, widget, changed;
    private String island, widgetTarget, previous, lastShown;
    private long shownAt;
    private WarpWays ways;
    private DianaHunter hunter;
    private Values values;
    private List<Landing> usable;
    private boolean skipped, hasLanding;
    private List<Waypoint> markers = List.of();
    private Waypoint target, named;
    private Visit visit;
    private Vec3 player;
    private TextInputs.Hint edit;
    private Warp pending;
    private long typedAt;
    private Vec3 sample;
    private boolean arrived;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        waypoints = context.service(Waypoints.class);
        values = context.service(Values.class);
        hunter = new DianaHunter(context, () -> { });
        ways = new WarpWays(context.service(WalkedPaths.class));
        suggestion = context.own(values.publish(SUGGESTION));
        saving = context.own(values.publish(SAVING));
        distance = context.own(values.publish(DISTANCE));
        known = context.own(values.publish(KNOWN));
        locks = context.own(values.publish(LOCKS));
        profile = context.service(Trackers.class).tracker(PROFILE);
        book = LandingBook.load(settings, profile);
        island = values.get(SkyblockValues.ISLAND).orElse("");
        kept = KEPT.of(values);
        visits = kept.visits;
        // A named target counts again on every visit.
        visits.entrySet().removeIf(e -> waypoints.savedOn(e.getValue().island).stream().anyMatch(w -> w == e.getKey()));
        if (kept.pending != null) {
            pending = kept.pending;
            typedAt = kept.typedAt;
            arrived = true;
            learning = context.scheduler().every(2, this::learn);
        }
        context.own(() -> {
            if (learning != null) learning.close();
            if (planning != null) planning.close();
            if (widget != null) widget.close();
        });
        context.own(values.observe(SkyblockValues.ISLAND, next -> relocate(next.orElse(""))));
        context.own(values.observe(SkyblockValues.SERVER, ignored ->
                relocate(values.get(SkyblockValues.ISLAND).orElse(""))));
        context.own(waypoints.onChange(() -> {
            if (changed != null) return;
            if (target == null || waypoints.on(island).stream().anyMatch(w -> w == target)) {
                waypointsChanged(false);
                return;
            }
            // A feature moves its marker by taking it away and putting it back: look once it did both.
            changed = context.scheduler().after(1, () -> {
                changed = null;
                waypointsChanged(true);
            });
        }));
        context.own(context.service(TextInputs.class).add(context.featureId(), this::hint));
        // /end sends /warp end, which nobody typed.
        context.own(context.service(CommandAliases.class).onUsed(context.featureId(),
                use -> WarpInput.parse("/" + use.sent()).id().ifPresent(this::typed)));
        context.on(MenuChanged.class, change -> change.menu().ifPresent(this::menu));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), WarpPatterns.LOCKED,
                ignored -> refused()));
        context.own(settings.onChange(LEARNED, text -> {
            if (!text.equals(book.landings())) {
                book = LandingBook.load(settings, profile);
                configure();
            }
        }));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> {
            book = LandingBook.load(settings, profile);
            configure();
        }));
        for (var setting : List.of(USE_MARKERS, TARGET, TARGET_MINUTES, MIN_SAVING, WARP_COST, IGNORE_HEIGHT, ON_FOOT,
                REACHED, IGNORE, SKIP_ISLANDS, LANDINGS, CHAT_HINT, HUD, HUD_LEARNING, NOTIFY, SOUND))
            context.own(settings.onChange(setting, ignored -> configure()));
        configure();
    }

    private Optional<TextInputs.Hint> hint(TextInputs.Input input) {
        if (input.kind() != TextInputs.Kind.CHAT) return Optional.empty();
        WarpInput parsed = WarpInput.parse(input.text());
        if (parsed.id().isPresent()) typed(parsed.id().get());
        else if (pending != null && !arrived) stopLearning();
        if (edit == null || parsed.prefix().isEmpty() || !previous.startsWith(parsed.prefix().get()))
            return Optional.empty();
        return Optional.of(edit);
    }

    private void typed(String id) {
        pending = WarpList.BUNDLED.resolve(id).orElseThrow();
        typedAt = clock.millis();
        kept.pending = pending;
        kept.typedAt = typedAt;
        kept.crossing = !island.isBlank() && !Islands.id(island).equals(pending.island());
        sample = null;
        arrived = false;
        if (learning == null) learning = context.scheduler().every(2, this::learn);
    }

    private void stopLearning() {
        if (learning != null) learning.close();
        learning = null;
        pending = kept.pending = null;
        sample = null;
        arrived = false;
    }

    private void relocate(String next) {
        island = next;
        if (pending != null) {
            arrived = true;
            sample = null;
        }
        player = null;
        target = null;
        visit = null;
        previous = lastShown = null;
        configure();
    }

    private void learn() {
        if (clock.millis() - typedAt >= 8000) {
            stopLearning();
            return;
        }
        if (island.isEmpty()) return;
        // The warp took the player to its island: a refusal remembered from earlier no longer holds, even for one
        // who runs on at once and so never shows where the warp lands.
        if (kept.crossing && Islands.id(island).equals(pending.island())) {
            kept.crossing = false;
            if (book.access(pending.id()) == Access.LOCKED) {
                book.access(pending.id(), Access.UNLOCKED);
                save();
            }
        }
        Vec3 feet = context.service(PlayerPosition.class).feet().orElse(null);
        Vec3 before = sample;
        sample = feet;
        if (feet == null || before == null) return;
        if (!arrived) {
            arrived = WarpPlanner.distance(before, feet, true) >= 16;
            return;
        }
        if (before.distanceTo(feet) >= .3) return;
        Warp warp = pending;
        stopLearning();
        if (!Islands.id(island).equals(warp.island())) return;
        int x = (int) Math.floor(before.x());
        int y = (int) Math.floor(before.y());
        int z = (int) Math.floor(before.z());
        boolean replaced = book.learn(warp, x, y, z);
        player = feet;
        save();
        context.service(Triggers.class).fire(WARP_LEARNED, Map.of("warp", warp.id(), "island", island,
                "x", x, "y", y, "z", z, "replaced", replaced));
    }

    private void menu(Menu menu) {
        if (!menu.type().equals("fast_travel") && !WarpPatterns.MENU_TITLE.compiled().matcher(menu.title()).matches())
            return;
        stopLearning();
        for (var item : menu.items()) {
            Warp warp = null;
            boolean locked = false;
            for (String line : item.lore()) {
                var command = WarpPatterns.MENU_COMMAND.compiled().matcher(line.strip());
                if (command.matches()) warp = WarpList.BUNDLED.resolve(command.group("id")).orElse(null);
                if (WarpPatterns.MENU_LOCKED.compiled().matcher(line.strip()).matches()) locked = true;
            }
            if (warp != null) book.access(warp.id(), locked ? Access.LOCKED : Access.UNLOCKED);
        }
        save();
    }

    private void refused() {
        // The refusal answers the warp the player typed, which can differ from the suggested one.
        Warp sent = pending;
        stopLearning();
        if (sent != null) {
            book.access(sent.id(), Access.LOCKED);
            if (sent.id().equals(lastShown)) lastShown = null;
            save();
            context.service(Triggers.class).fire(REFUSED, Map.of("warp", sent.id(), "island", sent.island()));
            return;
        }
        if (lastShown == null || clock.millis() - shownAt > 10000
                || book.learned(lastShown) && book.access(lastShown) == Access.UNLOCKED) return;
        book.access(lastShown, Access.LOCKED);
        lastShown = null;
        save();
    }

    private void save() {
        profile.setLabel(LandingBook.ACCESS, book.locks());
        locks.set(new Locks(book.locks()));
        String text = book.landings();
        if (!text.equals(settings.get(LEARNED))) settings.set(LEARNED, text);
        configure();
    }

    private void configure() {
        book.manual(settings.get(LANDINGS));
        skipped = island.isBlank();
        for (String name : settings.get(SKIP_ISLANDS).split(","))
            if (Islands.id(name).equals(Islands.id(island))) skipped = true;
        Set<String> ignored = new HashSet<>();
        for (String name : settings.get(IGNORE).split(","))
            WarpList.BUNDLED.resolve(name).ifPresent(warp -> ignored.add(warp.id()));
        hasLanding = WarpList.BUNDLED.on(island).stream()
                .anyMatch(warp -> warp.landing() != null || book.landing(warp.id()) != null);
        usable = skipped ? List.of() : book.usable(island).stream().filter(p -> !ignored.contains(p.id())).toList();
        known.set((long) usable.size());
        waypointsChanged(true);
    }

    private void waypointsChanged(boolean measure) {
        var saved = waypoints.savedOn(island);
        var all = waypoints.on(island);
        var identities = new IdentityHashMap<Waypoint, Boolean>();
        for (Waypoint point : saved) identities.put(point, true);
        markers = all.stream().filter(point -> !identities.containsKey(point)).toList();
        named = saved.stream().filter(point -> point.name().equalsIgnoreCase(settings.get(TARGET).strip()))
                .findFirst().orElse(null);
        long now = clock.millis();
        for (Waypoint marker : markers) identities.put(marker, true);
        // A temporary can outlive a round trip. Never restart its age or revive a reached marker.
        Map<String, List<Waypoint>> elsewhere = new HashMap<>();
        visits.entrySet().removeIf(entry -> {
            String origin = entry.getValue().island;
            if (origin.equals(island)) {
                if (identities.containsKey(entry.getKey())) return false;
                if (entry.getValue() == visit) gone = new Gone(entry.getKey(), visit, now);
                return true;
            }
            return elsewhere.computeIfAbsent(origin, waypoints::on).stream().noneMatch(w -> w == entry.getKey());
        });
        for (Waypoint marker : markers) visits.computeIfAbsent(marker, moved -> visit(moved, now));
        if (named != null) visits.computeIfAbsent(named, ignored -> new Visit(island, now));
        plan(measure);
    }

    private Visit visit(Waypoint marker, long now) {
        Gone old = gone;
        if (old == null || now - old.at > MOVES || !old.visit.island.equals(island) || !old.marker.name().equals(marker.name())
                || old.marker.center().distanceTo(marker.center()) > MOVED) return new Visit(island, now);
        gone = null;
        return old.visit;
    }

    private Waypoint choose(long now) {
        if (skipped) return null;
        if (settings.get(USE_MARKERS)) {
            long age = settings.get(TARGET_MINUTES) * 60000;
            for (Waypoint marker : markers.reversed()) {
                Visit visit = visits.get(marker);
                if (!visit.reached && now - visit.firstSeen < age) return marker;
            }
        }
        return named != null && !visits.get(named).reached ? named : null;
    }

    private void tick() {
        player = context.service(PlayerPosition.class).feet().orElse(null);
        plan(true);
    }

    /** @param measure false inside another feature's change of its markers: ways are measured on our own next tick */
    private void plan(boolean measure) {
        long now = clock.millis();
        Waypoint next = choose(now);
        boolean horizontal = settings.get(IGNORE_HEIGHT);
        while (next != null && player != null
                && WarpPlanner.distance(player, next.center(), horizontal) <= settings.get(REACHED)) {
            visits.get(next).reached = true;
            next = choose(now);
        }
        Visit of = next == null ? null : visits.get(next);
        if (of != visit) previous = null;
        visit = of;
        target = next;
        if (target == null) {
            if (planning != null) planning.close();
            planning = null;
            player = null;
        } else if (planning == null) {
            planning = context.scheduler().every(10, this::tick);
        }
        if (target == null || player == null) distance.clear();
        else distance.set(Math.round(WarpPlanner.distance(player, target.center(), horizontal)));
        var rules = new WarpPlanner.Rules(horizontal, settings.get(WARP_COST), settings.get(MIN_SAVING));
        // Who digs for Diana teleports over the Hub: there the ways on foot say nothing.
        boolean flies = target != null && player != null && Islands.id(island).equals("hub") && hunter.present()
                && values.get(RITUAL).orElse(false);
        boolean walks = !flies && settings.get(ON_FOOT) && target != null && player != null;
        if (walks && measure) ways.begin(target.center(), 2);
        var best = target == null ? null : walks && !measure ? WarpPlanner.LATER : WarpPlanner.best(player, target.center(), usable, rules, previous,
                walks ? ways : flies ? new WarpFlight(new TravelTimes().over(HubTerrain.hub()), horizontal).to(target.center()) : null).orElse(null);
        if (best == WarpPlanner.LATER) {
            if (previous != null) return;
            best = null;
        }
        if (best == null) {
            previous = null;
            edit = null;
            suggestion.clear();
            saving.clear();
            widget(target != null && !hasLanding && settings.get(HUD_LEARNING) ? target.name() : null);
            return;
        }
        previous = best.id();
        long blocks = Math.round(best.saving());
        long metres = Math.round(WarpPlanner.distance(player, target.center(), horizontal));
        suggestion.set(previous);
        saving.set(blocks);
        widget(target.name());
        String command = "/warp " + previous;
        String label = WarpList.BUNDLED.resolve(previous).orElseThrow().name() + " · saves " + blocks
                + " m to " + target.name().replace('§', ' ').replace('\n', ' ').replace('\r', ' ');
        edit = settings.get(CHAT_HINT) ? new TextInputs.Hint(label.substring(0, Math.min(80, label.length())),
                Tone.SUCCESS, Optional.of(command)) : null;
        lastShown = previous;
        shownAt = now;
        if (!visits.get(target).announced.add(previous)) return;
        context.service(Triggers.class).fire(SUGGESTED, Map.of("warp", previous, "target", target.name(),
                "saving", blocks, "distance", metres));
        Alerts alerts = context.service(Alerts.class);
        if (settings.get(NOTIFY)) alerts.asked("Faster: " + command, 3);
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
    }

    private void widget(String name) {
        if (!settings.get(HUD)) name = null;
        if (java.util.Objects.equals(widgetTarget, name)) return;
        if (widget != null) widget.close();
        widgetTarget = name;
        widget = name == null ? null : context.service(Hud.class).add(HudWidget.builder("world.warp_suggest")
                .name("Warp suggestions").happening(reader -> true).content(reader -> {
                    String id = reader.get(SUGGESTION).orElse("");
                    if (id.isEmpty()) return Ui.card("Warp", Ui.hint("No known warp helps here. Each warp you use is learned"));
                    return Ui.card("Warp", Ui.row("/warp " + id, "Saves " + reader.get(SAVING).orElse(0L) + " m",
                            Tone.SUCCESS), Ui.hint(widgetTarget + " · " + reader.get(DISTANCE).orElse(0L) + " m"));
                }).preview(SUGGESTION, "castle").preview(SAVING, 180L).preview(DISTANCE, 215L).build());
    }
}
