package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.GuideLines;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Route;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.StringJoiner;
import java.util.stream.Stream;

@RegisterFeature(id = "combat.rescue", islands = {"crimson_isle"})
public final class Rescue implements Feature {
    private static final String ID = "combat.rescue";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> AGENT = Setting.toggle(ID + ".agent", true);
    public static final Setting<Boolean> ROUTE = Setting.toggle(ID + ".route", true);
    public static final Setting<Boolean> LEARN = Setting.toggle(ID + ".learn", true).more();
    public static final Setting<Boolean> BUNDLED = Setting.toggle(ID + ".bundled", true).more();
    public static final Setting<String> LAYOUT = Setting.choice(ID + ".layout", "1", "1", "2").more().onlyIf(BUNDLED);
    public static final Setting<Boolean> RECORD = Setting.toggle(ID + ".record", false).more();
    public static final Setting<Long> AHEAD = Setting.wholeNumber(ID + ".ahead", 0, 0, 10).onlyIf(ROUTE);
    public static final Setting<Long> RADIUS = Setting.wholeNumber(ID + ".radius", 3, 1, 6);
    public static final Setting<String> COLOR = Setting.color(ID + ".color", "FFFF8A94");
    public static final Setting<String> FORGET = Setting.choice(ID + ".forget", "off",
            Stream.concat(Stream.of("off", "all"), RescueRoutes.KEYS.stream()).toArray(String[]::new)).more();
    static final Setting<String> LEARNED = Setting.text(ID + ".learned", "");
    static final Setting<String> PROFILES = Setting.text(ID + ".profiles", "");

    static final ValueKey<Boolean> ACTIVE = ValueKey.of(ID + "_active", Boolean.class);
    static final ValueKey<String> PHASE = ValueKey.of(ID + "_phase", String.class);
    static final ValueKey<String> FACTION = ValueKey.of(ID + "_faction", String.class);
    static final ValueKey<String> TIER = ValueKey.of(ID + "_tier", String.class);
    static final ValueKey<Long> STOP = ValueKey.of(ID + "_stop", Long.class);
    static final ValueKey<Long> STOPS = ValueKey.of(ID + "_stops", Long.class);
    static final ValueKey<Long> CAUGHT = ValueKey.of(ID + "_caught", Long.class);
    static final ValueKey<String> SOURCE = ValueKey.of(ID + "_source", String.class);
    static final ValueKey<Long> DISTANCE = ValueKey.of(ID + "_distance", Long.class);
    static final ValueKey<Boolean> OPEN = ValueKey.of(ID + "_open", Boolean.class);
    static final ValueKey<RescueCard> CARD = ValueKey.of(ID + "_card", RescueCard.class);

    private ValuePublisher<Boolean> active;
    private ValuePublisher<String> phase;
    private ValuePublisher<String> faction;
    private ValuePublisher<String> tier;
    private ValuePublisher<Long> stop;
    private ValuePublisher<Long> stops;
    private ValuePublisher<Long> caught;
    private ValuePublisher<String> source;
    private ValuePublisher<Long> distance;
    private ValuePublisher<Boolean> open;
    private ValuePublisher<RescueCard> card;
    private FeatureContext context;
    private InstantSource clock;
    private Settings settings;
    private Values values;
    private Triggers triggers;
    private WorldShapes.Handle shapes;
    private WalkedPaths.Trail trail;
    private WayLine way;
    /** Around the guards, and the rest of the mission: it has a time limit, so what can wait does. */
    private GuideLines.Line guarded, mission;
    private Vec3 target;
    /** The rest of the route as a trail, made again with every stop. */
    private Route left = Route.NONE;
    private Vec3 leftFrom;
    private int leftIndex;
    private Subscription timer;
    private final RescueBook book = new RescueBook();
    private RescueRoutes routes;
    private boolean identified;
    private String profile = "", side = "", rank = "", header = "";
    private List<String> quests = List.of();
    private long day;

    @Override public void activate(FeatureContext context) {
        this.context = context;
        clock = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        triggers = context.service(Triggers.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.category(MarkerLook.HELPERS);
        trail = context.service(WalkedPaths.class).trail();
        way = new WayLine(context);
        var lines = context.service(GuideLines.class);
        guarded = context.own(lines.join(context.featureId(), GuideLines.Rank.GUARDED, this::lead));
        mission = context.own(lines.join(context.featureId(), GuideLines.Rank.TIMED, this::lead));
        active = context.own(values.publish(ACTIVE));
        phase = context.own(values.publish(PHASE));
        faction = context.own(values.publish(FACTION));
        tier = context.own(values.publish(TIER));
        stop = context.own(values.publish(STOP));
        stops = context.own(values.publish(STOPS));
        caught = context.own(values.publish(CAUGHT));
        source = context.own(values.publish(SOURCE));
        distance = context.own(values.publish(DISTANCE));
        open = context.own(values.publish(OPEN));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).takesTurns("combat.area_bosses", 20).name("Rescue mission")
                .placement(Placement.below(Id.of("combat.crimson_npcs"), 4))
                .show(Show.WHEN_ACTIVE).activity(CARD).happening(v -> v.get(CARD).isPresent())
                .content(v -> v.get(CARD).map(RescueCard::render).orElse(Element.EMPTY))
                .preview(CARD, RescueCard.preview()).build()));
        routes = RescueRoutes.parse(settings.get(LEARNED));
        forget(settings.get(FORGET));
        context.own(settings.onChange(FORGET, this::forget));
        context.own(settings.onChange(LEARNED, text -> {
            routes = RescueRoutes.parse(text);
            refresh();
        }));
        for (var key : List.of(HUD, AGENT, ROUTE, AHEAD, RADIUS, LEARN, BUNDLED, LAYOUT, RECORD, COLOR))
            context.own(settings.onChange(key, ignored -> {
                if (!learning()) book.discard();
                refresh();
            }));
        context.own(this::cancel);
        context.own(values.observe(SkyblockValues.SERVER, ignored -> reset()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> reset()));
        identified = values.get(SkyblockValues.PROFILE_ID).isPresent();
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            reset();
            if (id.isEmpty() || identified) return;
            identified = true;
            // The tab list often comes before the profile line and does not repeat itself.
            context.service(SkyblockState.class).tabList().widgets().forEach(this::tab);
        }));
        reset();
        context.on(TabWidgetChanged.class, e -> {
            if (e.widget().isPresent()) tab(e.widget().get());
            else if (e.name().equals("Faction Quests")) quest(List.of());
            else if (e.name().endsWith("Reputation")) header = "";
        });
        context.service(SkyblockState.class).tabList().widgets().forEach(this::tab);
        context.on(MenuChanged.class, e -> e.menu().ifPresent(menu -> {
            if (!RescuePatterns.TITLE.compiled().matcher(menu.title()).matches()) return;
            for (var item : menu.items()) {
                var match = RescuePatterns.TIER.compiled().matcher(item.name());
                if (match.matches()) {
                    remember(side, RescuePatterns.letter(match.group("tier")));
                    break;
                }
            }
        }));
        var chat = context.service(ChatPatterns.class);
        var id = context.featureId();
        context.own(chat.on(id, RescuePatterns.RECRUITER, m -> recruit()));
        context.own(chat.on(id, RescuePatterns.START, m -> {
            if (book.phase() != RescueBook.Phase.AGENT) return;
            book.start();
            refresh();
            triggers.fire(Id.of(ID + "_start"), Map.of("faction", side, "tier", rank, "source", sourceName()));
        }));
        context.own(chat.on(id, RescuePatterns.CAUGHT, m -> {
            if (book.phase() != RescueBook.Phase.ROUTE) return;
            long at = book.stop();
            book.capture();
            refresh();
            triggers.fire(Id.of(ID + "_caught"), Map.of("stop", at, "caught", book.caught()));
        }));
        context.own(chat.on(id, RescuePatterns.AFRAID, m -> fail("afraid")));
        context.own(chat.on(id, RescuePatterns.LEFT, m -> fail("left")));
        context.own(chat.on(id, RescuePatterns.TIMEOUT, m -> fail("timeout")));
        context.own(chat.on(id, RescuePatterns.DONE, m -> {
            if ("rescue".equalsIgnoreCase(m.group("type"))) finish();
        }));
    }

    private void forget(String key) {
        if (key.equals("off")) return;
        routes.forget(key);
        settings.set(LEARNED, routes.encode());
        settings.set(FORGET, "off");
    }

    private long today() { return Math.floorDiv(clock.millis(), 86_400_000L); }

    private void reset() {
        end();
        open.clear();
        quests = List.of();
        header = "";
        profile = values.get(SkyblockValues.PROFILE_ID).orElse("");
        day = today();
        side = rank = "";
        if (profile.isEmpty()) return;
        for (String entry : settings.get(PROFILES).split("\\|")) {
            if (!entry.startsWith(profile + "=")) continue;
            String[] parts = entry.substring(profile.length() + 1).split(";", -1);
            if (parts.length != 3) continue;
            if (RescuePlaces.agent(parts[0]) != null) side = parts[0];
            if (parts[2].equals(Long.toString(day)) && parts[1].length() == 1 && "SABCD".contains(parts[1]))
                rank = parts[1];
        }
    }

    private void remember(String factionName, String letter) {
        if (side.equals(factionName) && rank.equals(letter) && day == today()) return;
        side = factionName;
        rank = letter;
        day = today();
        if (!profile.isEmpty()) {
            var entries = new StringJoiner("|");
            for (String entry : settings.get(PROFILES).split("\\|"))
                if (!entry.isEmpty() && !entry.startsWith(profile + "=")) entries.add(entry);
            entries.add(profile + "=" + side + ";" + rank + ";" + day);
            settings.set(PROFILES, entries.toString());
        }
        refresh();
    }

    private void tab(TabWidget widget) {
        if (widget.name().equals("Faction Quests")) quest(widget.lines());
        if (!widget.name().endsWith("Reputation") || header.equals(widget.header())) return;
        header = widget.header();
        var match = CrimsonNpcPatterns.FACTION.compiled().matcher(header);
        if (match.matches()) remember(match.group("faction").toLowerCase(Locale.ROOT), day == today() ? rank : "");
    }

    private void quest(List<String> lines) {
        if (quests.equals(lines)) return;
        quests = lines;
        for (String line : lines) {
            var match = RescuePatterns.QUEST.compiled().matcher(line);
            if (match.matches()) {
                update(OPEN, open, match.group("status").equals("✖"));
                return;
            }
        }
        open.clear();
    }

    private void recruit() {
        if (values.get(SkyblockValues.ISLAND).map(Islands::id).filter("crimson_isle"::equals).isEmpty()) return;
        if (day != today()) remember(side, "");
        if (side.isEmpty()) context.service(PlayerPosition.class).feet()
                .ifPresent(p -> remember(RescuePlaces.nearest(p), rank));
        book.recruit(clock.millis());
        if (timer == null) timer = context.scheduler().every(10, this::sample);
        refresh();
    }

    private void cancel() {
        if (timer != null) timer.close();
        timer = null;
    }

    private void end() {
        cancel();
        book.end();
        target = null;
        left = Route.NONE;
        leftFrom = null;
        shapes.set(List.of());
        way.hide();
        guarded.rest();
        mission.rest();
        for (var value : List.of(active, phase, faction, tier, stop, stops, caught, source, distance, card)) value.clear();
    }

    private void fail(String reason) {
        if (timer == null) return;
        end();
        triggers.fire(Id.of(ID + "_failed"), Map.of("reason", reason));
    }

    private String key() { return side + "_" + rank; }
    private boolean learning() { return settings.get(RECORD) || settings.get(LEARN); }

    private void finish() {
        if (timer != null) {
            boolean manual = settings.get(RECORD);
            if (learning() && book.save(routes, key(), manual, settings.get(BUNDLED), settings.get(LAYOUT))) {
                long size = routes.get(key(), false).stops().size();
                settings.set(LEARNED, routes.encode());
                triggers.fire(Id.of(ID + "_learned"), Map.of("faction", side, "tier", rank,
                        "stops", size, "how", manual ? "record" : "run"));
                context.service(Alerts.class).line("Rescue route saved: " + size + " stops", 2);
            }
            if (manual) settings.set(RECORD, false);
            long seconds = book.seconds(clock.millis());
            long captures = book.caught();
            end();
            triggers.fire(Id.of(ID + "_done"), Map.of("faction", side, "tier", rank,
                    "seconds", seconds, "caught", captures));
        }
        remember(side, "");
    }

    private RescuePlaces agentPlace() {
        return book.phase() == RescueBook.Phase.AGENT ? RescuePlaces.agent(side) : null;
    }

    private void sample() {
        // The mission under way keeps its tier, and with it the route, until it ends.
        if (day != today() && book.phase() != RescueBook.Phase.ROUTE) remember(side, "");
        var feet = context.service(PlayerPosition.class).feet().orElse(null);
        lead(feet);
        if (feet == null) {
            distance.clear();
            return;
        }
        int before = book.stop();
        book.sample(feet, settings.get(RADIUS), learning());
        if (before != book.stop()) refresh();
        update(DISTANCE, distance, target == null ? null : Math.round(feet.distanceTo(target)));
    }

    /**
     * Known ground to the agent, and after the briefing to the first stop, around the places where that is known to go
     * wrong. Not a safe way: we do not know where guards walk.
     *
     * <p>The way to the agent gives way to a line the player asked for. The way to the first stop does not: that other
     * line knows no guard places. On the route itself the trail runs along its stops: they are the way that worked, so no
     * shorter one is looked for.
     */
    private void lead() {
        lead(context.service(PlayerPosition.class).feet().orElse(null));
    }

    private void lead(Vec3 feet) {
        var place = agentPlace();
        Vec3 to = null;
        if (place != null) {
            if (settings.get(AGENT)) to = place.point();
        } else if (book.approaching() && settings.get(ROUTE)) {
            to = book.target().add(.5, 0, .5);
            // Close enough to be on the route at the next look.
            if (feet != null && RescueBook.away(feet, book.target()) <= settings.get(RADIUS)) to = null;
        }
        boolean route = book.phase() == RescueBook.Phase.ROUTE && settings.get(ROUTE);
        Route next = Route.NONE;
        if (feet != null && to != null && !(route ? guarded : mission).waits()) {
            trail.avoid(route ? RescuePlaces.guards(side) : List.of());
            next = trail.to(feet, to);
        }
        // A step aside can leave no way around the guards for a moment: the line stays ours for its two seconds.
        if (route && (!next.isEmpty() || to != null && guarded.leads())) guarded.lead(!next.isEmpty());
        else {
            if (route) mission.lead(true);
            else if (to == null) mission.rest();
            else mission.lead(!next.isEmpty());
            guarded.rest();
        }
        if (route && to == null && !mission.waits()) next = left();
        way.show(next, null, color());
    }

    private Route left() {
        if (leftFrom != book.target() || leftIndex != book.stop()) {
            leftFrom = book.target();
            leftIndex = book.stop();
            left = book.left();
        }
        return left;
    }

    private String sourceName() {
        if (book.phase() == RescueBook.Phase.ROUTE && (settings.get(RECORD) || book.stop() == 0 && learning()))
            return "recording";
        return book.source();
    }

    private int color() {
        return ColorCode.of(settings.get(COLOR), COLOR);
    }

    private void refresh() {
        if (timer == null) return;
        book.follow(routes.get(key(), settings.get(BUNDLED), settings.get(LAYOUT)));
        var place = agentPlace();
        if (place != null && settings.get(AGENT)) shapes.set(RescueShapes.agent(place.point(), color()));
        else if (book.stop() > 0 && settings.get(ROUTE))
            shapes.set(RescueShapes.route(book, settings.get(AHEAD).intValue(), color()));
        else shapes.set(List.of());
        lead();
        Vec3 next = place == null ? book.target() : place.point();
        if (!Objects.equals(next, target)) distance.clear();
        target = next;
        update(ACTIVE, active, true);
        update(PHASE, phase, book.phase() == RescueBook.Phase.AGENT ? "agent" : "route");
        update(FACTION, faction, side.isEmpty() ? null : side);
        update(TIER, tier, rank.isEmpty() ? null : rank);
        update(STOP, stop, book.stop() == 0 ? null : (long) book.stop());
        update(STOPS, stops, book.stop() == 0 ? null : (long) book.stops().size());
        update(CAUGHT, caught, book.caught() == 0 ? null : book.caught());
        update(SOURCE, source, sourceName());
        update(CARD, card, settings.get(HUD) ? new RescueCard(side, rank, place == null ? "" : place.place(),
                book.stop(), book.stops().size(), book.caught(), book.phase() == RescueBook.Phase.ROUTE && learning(),
                book.source().equals("bundled") && RescueRoutes.hasLayouts(key()) ? settings.get(LAYOUT) : "") : null);
    }

    private <T> void update(ValueKey<T> key, ValuePublisher<T> publisher, T value) {
        if (Objects.equals(values.get(key).orElse(null), value)) return;
        if (value == null) publisher.clear();
        else publisher.set(value);
    }
}
