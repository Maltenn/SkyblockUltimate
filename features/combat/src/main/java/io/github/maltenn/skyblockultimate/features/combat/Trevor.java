package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "combat.trevor", islands = {"farming_islands", "farming_1"})
public final class Trevor implements Feature {
    private static final String ID = "combat.trevor";
    static final ValueKey<TrevorCard> CARD = ValueKey.of(ID + "_card", TrevorCard.class);
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> OUTLINE = Setting.toggle(ID + ".outline", true);
    public static final Setting<String> MARK = MarkStyle.seen(ID + ".mark", MarkStyle.NAME).onlyIf(OUTLINE);
    public static final Setting<Boolean> ZONE = Setting.toggle(ID + ".zone", true);
    public static final Setting<Boolean> RINGS = Setting.toggle(ID + ".rings", true).more();
    public static final Setting<Boolean> SPOT = Setting.toggle(ID + ".spot", true).more();
    public static final Setting<Boolean> SEEN_LINE = Setting.toggle(ID + ".seen_line", false).more();
    public static final Setting<Boolean> READY_LINE = Setting.toggle(ID + ".ready_line", true);
    public static final Setting<Boolean> NPC = Setting.toggle(ID + ".npc", true);
    public static final Setting<Boolean> LEARN = Setting.toggle(ID + ".learn", true).more();
    public static final Setting<Boolean> BUNDLED = Setting.toggle(ID + ".bundled", true).more();
    public static final Setting<Long> COOLDOWN = Setting.wholeNumber(ID + ".cooldown", 20, 0, 120).more();
    public static final Setting<String> COLOR = Setting.color(ID + ".color", "FFC8915A").more();
    public static final Setting<String> FORGET = Setting.choice(ID + ".forget", "off", "off", "all").more();
    static final Setting<String> ZONES = Setting.text(ID + ".zones", "");

    /** Vanilla blindness fog ends about here. */
    private static final double BLIND_VIEW = 5;

    /** The last hunt's start: Trevor's wait goes on while the player visits another server. */
    private static final class Last {
        private Instant start;
    }
    private static final AcrossWarps<Last> LAST = new AcrossWarps<>(Last::new);

    private Last last;
    private TrevorPost post;
    private Values values;
    private Settings settings;
    private InstantSource clock;
    private Scheduler scheduler;
    private Triggers triggers;
    private Alerts alerts;
    private Tracker tracker;
    private PlayerPosition player;
    private Mobs mobs;
    private WorldShapes.Handle guide, outline;
    private Subscription need, distances, countdown;
    private TrevorZones zones;
    private TrevorHunt hunt = new TrevorHunt();
    private String area = "", drawnZone = "";
    private List<String> lastLines = List.of();
    private Vec3 anchor, spot;
    private TrevorShapes.Target target;
    private Integer tracked;
    private int misses;
    private boolean seen;
    private boolean knownServer;
    private ValuePublisher<TrevorCard> card;
    private ValuePublisher<Boolean> active, inside;
    private ValuePublisher<String> rarity, zone, animal;
    private ValuePublisher<Long> distance, height, left, ready, balance, session, rate;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        scheduler = context.scheduler();
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        player = context.service(PlayerPosition.class);
        mobs = context.service(Mobs.class);
        var shapes = context.service(WorldShapes.class);
        guide = context.own(shapes.add(List.of()));
        outline = context.own(shapes.add(List.of()));
        outline.style(MARK);
        context.own(this::release);
        last = LAST.of(values);
        post = new TrevorPost(mobs, context.own(shapes.add(List.of())));
        context.own(post::close);
        context.own(settings.onChange(NPC, ignored -> visit()));
        card = context.own(values.publish(CARD));
        active = publisher(context, "active", Boolean.class);
        inside = publisher(context, "in_zone", Boolean.class);
        rarity = publisher(context, "rarity", String.class);
        zone = publisher(context, "zone", String.class);
        animal = publisher(context, "animal", String.class);
        distance = publisher(context, "distance", Long.class);
        height = publisher(context, "height", Long.class);
        left = publisher(context, "time_left", Long.class);
        ready = publisher(context, "ready_in", Long.class);
        balance = publisher(context, "pelts", Long.class);
        session = publisher(context, "session_pelts", Long.class);
        rate = publisher(context, "pelts_per_hour", Long.class);
        context.own(tracker.onReset(() -> {
            totals();
            if (hunt.hunting()) updateCard();
        }));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).takesTurns("combat.area_bosses", 30)
                .name("Trevor hunt")
                .placement(new Placement(new Placement.Target.Vanilla(VanillaElement.SIDEBAR),
                        Anchor.BOTTOM_RIGHT, Anchor.TOP_RIGHT, -8, 8, 1f))
                .show(Show.WHEN_ACTIVE).activity(CARD).happening(v -> v.get(CARD).isPresent())
                .content(v -> v.get(CARD).map(TrevorCard::render).orElse(Element.EMPTY))
                .preview(CARD, TrevorCard.preview()).build()));

        zones = new TrevorZones(settings.get(ZONES));
        forget(settings.get(FORGET));
        context.own(settings.onChange(FORGET, this::forget));
        for (var toggle : List.of(HUD, OUTLINE, ZONE, RINGS, SPOT, BUNDLED)) {
            context.own(settings.onChange(toggle, ignored -> redraw()));
        }
        context.own(settings.onChange(COLOR, ignored -> redraw()));
        context.own(settings.onChange(COOLDOWN, ignored -> cooldown()));
        knownServer = values.get(SkyblockValues.SERVER).isPresent();
        context.own(values.observe(SkyblockValues.SERVER, server -> {
            // The first scoreboard can arrive after the start message.
            if (knownServer) travel();
            knownServer = server.isPresent();
        }));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> travel()));
        context.own(values.observe(SkyblockValues.AREA, value -> {
            area = value.orElse("");
            if (hunt.hunting()) redraw();
        }));
        travel();
        area = values.get(SkyblockValues.AREA).orElse("");
        scheduler.every(40, this::sample);
        scheduler.every(20, this::visit);
        context.on(MobsUpdated.class, this::scan);
        context.on(TabWidgetChanged.class, event -> {
            if (event.name().equals("Trapper") && island()) tab(event.widget().map(TabWidget::lines).orElse(List.of()));
        });
        context.on(SidebarChanged.class, event -> {
            if (island()) sidebar(event.sidebar().lines());
        });
        var chat = context.service(ChatPatterns.class);
        Id id = context.featureId();
        context.own(chat.on(id, TrevorPatterns.START, this::start));
        context.own(chat.on(id, TrevorPatterns.RETURN, ignored -> end("returned", 0)));
        context.own(chat.on(id, TrevorPatterns.TIMEOUT, ignored -> end("timeout", 0)));
        context.own(chat.on(id, TrevorPatterns.KILL, match -> end("killed", number(match.group("pelts")))));
        context.own(chat.on(id, TrevorPatterns.DIED, match -> end("died", number(match.group("pelts")))));
        context.own(chat.on(id, TrevorPatterns.ABOVE, match -> read(match, 1)));
        context.own(chat.on(id, TrevorPatterns.BELOW, match -> read(match, -1)));
        context.own(chat.on(id, TrevorPatterns.LEVEL, match -> read(match, 0)));
    }

    private <T> ValuePublisher<T> publisher(FeatureContext context, String key, Class<T> type) {
        return context.own(values.publish(ValueKey.of(ID + "_" + key, type)));
    }

    private static <T> void publish(ValuePublisher<T> out, T value) {
        if (value == null) out.clear();
        else out.set(value);
    }

    private boolean island() {
        return Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("farming_islands");
    }

    private void release() {
        if (need != null) need.close();
        if (distances != null) distances.close();
        if (countdown != null) countdown.close();
        need = distances = countdown = null;
    }

    private void clear() {
        release();
        target = null;
        tracked = null;
        misses = 0;
        seen = false;
        drawnZone = "";
        anchor = spot = null;
        guide.set(List.of());
        outline.set(List.of());
        card.clear();
        active.set(false);
        for (var out : List.of(inside, rarity, zone, animal, distance, height, left, ready)) out.clear();
    }

    private void travel() {
        hunt = new TrevorHunt();
        area = "";
        lastLines = List.of();
        clear();
        balance.clear();
        session.clear();
        rate.clear();
        if (!island()) active.clear();
    }

    private void forget(String action) {
        if (!action.equals("all")) return;
        zones.forget();
        settings.reset(ZONES);
        settings.reset(FORGET);
        redraw();
    }

    /** Follows Trevor only near him. */
    private void visit() {
        post.near(settings.get(NPC) && island() ? player.feet().orElse(null) : null);
        drawPost();
    }

    private void drawPost() {
        long since = last.start == null ? Long.MAX_VALUE : Duration.between(last.start, clock.instant()).toSeconds();
        long limit = settings.get(COOLDOWN);
        post.draw(hunt.hunting(), since >= 0 && since < limit ? limit - since : 0);
    }

    private void sample() {
        if (!TrevorZones.NAMES.contains(area) || !settings.get(LEARN) || !island()) return;
        player.feet().ifPresent(feet -> {
            if (!zones.sample(area, feet)) return;
            settings.set(ZONES, zones.save());
            if (hunt.hunting() && hunt.zone.equals(area)) redraw();
        });
    }

    private void start(TextMatch match) {
        if (!island()) return;
        clear();
        last.start = clock.instant();
        hunt.begin(last.start, match.group("rarity"), match.group("zone"));
        tracker.add("hunts", 1);
        tracker.add(hunt.rarity.toLowerCase(Locale.ROOT), 1);
        sync();
        fire("start", Map.of("rarity", hunt.rarity, "zone", hunt.zone));
    }

    private void tab(List<String> lines) {
        String time = null, location = "";
        for (String line : lines) {
            var timer = TrevorPatterns.TIME.compiled().matcher(line);
            var place = TrevorPatterns.ZONE.compiled().matcher(line);
            if (timer.matches()) time = timer.group("time");
            if (place.matches()) location = place.group("zone");
        }
        Long previous = hunt.seconds;
        hunt.tab(clock.instant(), time, location);
        if (hunt.hunting() && !Objects.equals(previous, hunt.seconds)) {
            publish(left, hunt.seconds);
            if (need != null && hunt.zone.equals(drawnZone)) updateCard();
        }
        sync();
    }

    private void sidebar(List<String> lines) {
        if (lastLines.equals(lines)) return;
        lastLines = lines;
        String location = "";
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            var pelts = TrevorPatterns.PELTS.compiled().matcher(line);
            if (pelts.matches()) balance.set(number(pelts.group("pelts").replace(",", "")));
            if (i + 1 < lines.size() && TrevorPatterns.LOCATION.compiled().matcher(line).matches()
                    && TrevorZones.NAMES.contains(lines.get(i + 1))) location = lines.get(i + 1);
        }
        hunt.sidebar(clock.instant(), location);
        sync();
    }

    private void sync() {
        if (!hunt.hunting()) return;
        if (need == null) {
            release();
            ready.clear();
            need = mobs.need();
            distances = scheduler.every(10, this::tick);
            active.set(true);
            if (!hunt.baseline()) rarity.set(hunt.rarity);
            totals();
            redraw();
        } else if (!hunt.zone.equals(drawnZone)) redraw();
    }

    private void tick() {
        var now = clock.instant();
        if (hunt.gone(now)) {
            end("gone", 0);
            return;
        }
        hunt.reconcile(now);
        if (!drawnZone.equals(hunt.zone)) redraw();
        else updateCard();
    }

    private void totals() {
        long pelts = (long) tracker.session("pelts");
        long hourly = Math.round(tracker.perHour("pelts"));
        publish(session, pelts > 0 ? pelts : null);
        publish(rate, hourly > 0 ? hourly : null);
    }

    private void end(String how, long pelts) {
        if (!island()) return;
        if (how.equals("killed") || how.equals("died")) {
            tracker.add(how, 1);
            tracker.count("pelts", pelts);
            totals();
        }
        var result = hunt.finish(clock.instant(), how, pelts, settings.get(COOLDOWN));
        if (result == null) return;
        clear();
        cooldown();
        fire("end", Map.of("rarity", result.rarity(), "zone", result.zone(), "how", how,
                "pelts", pelts, "seconds", result.seconds()));
    }

    private void cooldown() {
        var now = clock.instant();
        long duration = settings.get(COOLDOWN);
        long remaining = hunt.readyIn(now, duration);
        if (remaining > 0) {
            ready.set(remaining);
            if (countdown == null) countdown = scheduler.every(20, this::cooldown);
        } else if (hunt.ready(now, duration)) {
            ready.clear();
            if (countdown != null) countdown.close();
            countdown = null;
            if (settings.get(READY_LINE)) alerts.line("Trevor is ready", 2);
            fire("ready", Map.of());
        }
    }

    private void fire(String name, Map<String, Object> fields) {
        triggers.fire(Id.of(ID + "_" + name), fields);
    }

    private static long number(String digits) {
        try {
            return Long.parseLong(digits);
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private void read(TextMatch match, int sign) {
        if (!hunt.hunting()) return;
        player.feet().ifPresent(feet -> {
            if (sign == 0) hunt.rings.level(feet);
            else {
                long dy = number(match.group("height")), angle = number(match.group("angle"));
                if (dy > Integer.MAX_VALUE || angle > 90 || !hunt.rings.read(feet, sign * (int) dy, (int) angle)) return;
            }
            height.set(Math.round(hunt.rings.height()));
            redraw();
        });
    }

    private void scan(MobsUpdated event) {
        drawPost();
        if (!hunt.hunting() || hunt.baseline()) return;
        TrevorShapes.Target nearest = null;
        // Fog hides what is farther away, so it is not in sight and gets no outline.
        Vec3 blind = player.blinded() ? player.feet().orElse(null) : null;
        // MobsUpdated is nearest first. Keep looking for the previous id even
        // when another hunter brings a matching animal closer.
        for (Mob mob : event.mobs()) {
            if (mob.box().isEmpty() || !mob.name().startsWith(hunt.rarity)) continue;
            if (blind != null && mob.position().distanceTo(blind) > BLIND_VIEW) continue;
            var match = TrevorPatterns.ANIMAL.compiled().matcher(mob.name());
            if (!match.matches() || !match.group("rarity").equals(hunt.rarity)) continue;
            boolean same = tracked != null && tracked == mob.id();
            if (nearest == null || same) {
                nearest = new TrevorShapes.Target(mob.id(), match.group("animal"), mob.position(), mob.box().get());
            }
            if (same || tracked == null) break;
        }
        if (tracked != null && (nearest == null || tracked != nearest.id())) {
            if (++misses < 3) nearest = null;
            else tracked = null;
        }
        if (nearest != null) {
            tracked = nearest.id();
            misses = 0;
        }
        if (Objects.equals(target, nearest)) return;
        boolean changedAnimal = target == null || nearest == null || target.id() != nearest.id();
        target = nearest;
        if (changedAnimal) publish(animal, target == null ? null : target.species());
        if (!seen && target != null) {
            seen = true;
            redraw();
            String name = hunt.rarity + " " + target.species();
            if (settings.get(SEEN_LINE)) alerts.asked(name + " in sight", 2);
            var fields = new HashMap<String, Object>();
            fields.put("rarity", hunt.rarity);
            fields.put("animal", target.species());
            player.feet().ifPresent(p -> fields.put("distance", Math.round(p.distanceTo(target.position()))));
            fire("seen", fields);
        } else {
            drawAnimal();
            if (changedAnimal) updateCard();
        }
    }

    private void drawAnimal() {
        outline.set(target != null && settings.get(OUTLINE)
                ? TrevorShapes.animal(target, hunt.rarity, ColorCode.of(settings.get(COLOR), COLOR)) : List.of());
    }

    private boolean inZone() {
        return !hunt.zone.isEmpty() && hunt.zone.equals(area);
    }

    private void redraw() {
        if (!hunt.hunting()) return;
        drawnZone = hunt.zone;
        if (!drawnZone.isEmpty()) {
            zone.set(drawnZone);
            inside.set(inZone());
        }
        anchor = zones.anchor(drawnZone, settings.get(BUNDLED));
        spot = hunt.rings.spot(anchor);
        guide.set(TrevorShapes.guide(settings, drawnZone, seen || inZone() ? null : anchor, hunt.rings.latest(), spot));
        drawAnimal();
        updateCard();
    }

    private static Long blocks(Vec3 from, Vec3 to) {
        return from == null || to == null ? null : Math.round(from.distanceTo(to));
    }

    private void updateCard() {
        Vec3 feet = player.feet().orElse(null);
        Long toZone = blocks(feet, anchor);
        Long toSpot = blocks(feet, spot);
        Long toAnimal = target == null ? null : blocks(feet, target.position());
        publish(distance, toAnimal != null ? toAnimal : toSpot != null ? toSpot : toZone);
        if (!settings.get(HUD)) {
            card.clear();
            return;
        }
        card.set(new TrevorCard(hunt.rarity, hunt.zone, inZone(), toZone, target == null ? null : target.species(),
                toAnimal, hunt.rings.height() == null ? null : Math.round(hunt.rings.height()), toSpot, hunt.seconds,
                (long) tracker.session("pelts"), Math.round(tracker.perHour("pelts"))));
    }
}
