package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.*;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.mining.MonolithSpots.Spot;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "mining.monolith", islands = {"mining_3", "dwarven_mines"})
public final class Monoliths implements Feature {
    static final String ID = "mining.monolith";
    public static final Setting<String> SHOW = Setting.choice(ID + ".show", "hunting", "hunting", "always");
    public static final Setting<Long> HUNT_MINUTES = Setting.wholeNumber(ID + ".hunt_minutes", 10, 1, 60).onlyIf(SHOW, "hunting");
    public static final Setting<Long> RECHECK = Setting.wholeNumber(ID + ".recheck", 5, 1, 30);
    public static final Setting<Boolean> MARKERS = Setting.toggle(ID + ".markers", true);
    public static final Setting<String> MARK = MarkStyle.place(ID + ".mark", MarkStyle.WALLS).onlyIf(MARKERS);
    public static final Setting<Long> MAX = Setting.wholeNumber(ID + ".max", 3, 1, 14).onlyIf(MARKERS);
    public static final Setting<Boolean> ALERT = Setting.toggle(ID + ".alert", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", false).onlyIf(ALERT);
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<String> LEARNED = Setting.text(ID + ".learned", "");

    public static final ValueKey<String> NEXT = ValueKey.of(ID + "_next", String.class);
    public static final ValueKey<Long> DISTANCE = ValueKey.of(ID + "_next_distance", Long.class);
    public static final ValueKey<Long> CHECKED = ValueKey.of(ID + "_checked", Long.class);
    public static final ValueKey<Long> SPOTS = ValueKey.of(ID + "_spots", Long.class);
    public static final ValueKey<Boolean> VISIBLE = ValueKey.of(ID + "_visible", Boolean.class);
    public static final ValueKey<Boolean> HUNTING = ValueKey.of(ID + "_hunting", Boolean.class);
    public static final ValueKey<Boolean> AVAILABLE = ValueKey.of(ID + "_available", Boolean.class);
    public static final ValueKey<Long> FOUND = ValueKey.of(ID + "_found_session", Long.class);
    public static final ValueKey<Long> TOTAL = ValueKey.of(ID + "_found_total", Long.class);
    public static final ValueKey<Long> COINS = ValueKey.of(ID + "_coins_session", Long.class);
    public static final ValueKey<Long> POWDER = ValueKey.of(ID + "_powder_session", Long.class);
    static final ValueKey<Card> CARD = ValueKey.of(ID + "_card", Card.class);

    // Feature instances restart on warp. Only the notice history crosses activations.
    private static final Map<Values, Map<String, Set<Vec3>>> NOTICES = new WeakHashMap<>();
    private Settings settings;
    private Values values;
    private VisibleBlocks blocks;
    private PlayerPosition player;
    private Waypoints waypoints;
    private Alerts alerts;
    private Triggers triggers;
    private Tracker tracker;
    private InstantSource time;
    private WorldShapes.Handle shapes;
    private List<Shape> drawn = List.of();
    private MonolithHunt hunt;
    private String saved;
    private String server;
    /** The area read last, and whether it belongs to the Glacite Tunnels. */
    private String readArea;
    private boolean glacite;
    private ValuePublisher<Long> distance, checked, spots, found, total, coins, powder;
    private ValuePublisher<Boolean> visible, hunting, available;
    private ValuePublisher<String> next;
    private ValuePublisher<Card> card;
    private final List<ValuePublisher<?>> publishers = new ArrayList<>();

    private <T> ValuePublisher<T> publish(FeatureContext c, ValueKey<T> key) {
        var publisher = c.own(values.publish(key));
        publishers.add(publisher);
        return publisher;
    }

    @Override public void activate(FeatureContext c) {
        settings = c.service(Settings.class);
        values = c.service(Values.class);
        blocks = c.service(VisibleBlocks.class);
        player = c.service(PlayerPosition.class);
        waypoints = c.service(Waypoints.class);
        alerts = c.service(Alerts.class);
        triggers = c.service(Triggers.class);
        tracker = c.service(Trackers.class).tracker(Id.of("mining_monolith"));
        time = c.service(InstantSource.class);
        shapes = c.own(c.service(WorldShapes.class).add(List.of()));
        shapes.style(MARK);
        shapes.category(MarkerLook.HELPERS);
        distance = publish(c, DISTANCE);
        checked = publish(c, CHECKED);
        spots = publish(c, SPOTS);
        visible = publish(c, VISIBLE);
        hunting = publish(c, HUNTING);
        available = publish(c, AVAILABLE);
        found = publish(c, FOUND);
        total = publish(c, TOTAL);
        coins = publish(c, COINS);
        powder = publish(c, POWDER);
        next = publish(c, NEXT);
        card = publish(c, CARD);
        saved = settings.get(LEARNED);
        server = values.get(SkyblockValues.SERVER).orElse("");
        hunt = new MonolithHunt(saved);
        c.own(settings.onChange(LEARNED, text -> {
            if (text.equals(saved)) return;
            saved = text;
            hunt = new MonolithHunt(saved);
            refresh();
        }));
        c.own(values.observe(SkyblockValues.SERVER, id -> {
            server = id.orElse("");
            hunt = new MonolithHunt(saved);
            refresh();
        }));
        c.own(values.observe(SkyblockValues.AREA, ignored -> refresh()));
        for (var option : List.of(SHOW, HUNT_MINUTES, RECHECK, MARKERS, MAX, HUD))
            c.own(settings.onChange(option, ignored -> refresh()));
        c.on(BlockUsed.class, e -> touch(e.block(), e.position(), e.atMillis()));
        c.on(BlockMined.class, e -> touch(e.block(), e.position(), e.atMillis()));
        c.own(c.service(ChatPatterns.class).on(c.featureId(), MonolithPatterns.FOUND, this::reward));
        c.scheduler().every(10, this::sample);
        c.own(c.service(Hud.class).add(HudWidget.builder(ID).name("Dark Monoliths")
                .show(Show.WHEN_ACTIVE).activity(HUNTING, VISIBLE).rows(1)
                .happening(r -> r.get(HUNTING).orElse(false) || r.get(VISIBLE).orElse(false))
                // Below the ability cooldown in turn: that one counts down.
                .placement(Placement.screen(Anchor.TOP_RIGHT, -8, 8)).takesTurns("mining.ability", -10)
                .content(r -> r.get(CARD).map(v -> v.render(r.get(HudWidget.EXPANDED).orElse(false)))
                        .orElse(Element.EMPTY))
                .preview(CARD, new Card("Check Lava Springs", 25, 2, 14, 1, 0, 100)).build()));
        refresh();
    }

    private String area() { return values.get(SkyblockValues.AREA).orElse(""); }

    private boolean here() {
        String area = area();
        if (!area.equals(readArea)) {
            readArea = area;
            glacite = MiningPatterns.GLACITE.compiled().matcher(area).matches();
        }
        return !glacite && "dwarven_mines".equals(Islands.id(values.get(SkyblockValues.ISLAND).orElse("")));
    }

    private void touch(String block, Vec3 p, long now) {
        if (MonolithHunt.EGG.equals(block) && here()) hunt.touch(p, now);
    }

    private void sample() {
        if (!here()) return;
        Vec3 feet = player.feet().orElse(null);
        if (feet == null || !blocks.available()) {
            hunt.eggs.clear();
            refresh();
            return;
        }
        Set<Vec3> prior = Set.copyOf(hunt.eggs.keySet());
        Spot scan = hunt.scan(feet);
        var cube = scan == null ? Optional.<BlockCube>empty() : blocks.cube(scan.cell(), 2, 2);
        // Only feet are available. Use a lower bound for eye height rather than assume a standing pose.
        hunt.read(feet, feet.y(), scan, cube, blocks.near(Set.of(MonolithHunt.EGG), 8), area(), time.millis());
        save();
        refresh();
        hunt.eggs.forEach((cell, spot) -> {
            if (!prior.contains(cell)) triggers.fire(Id.of(ID + "_seen"), coordinates(cell, spot.place()));
            if (server.isEmpty()) return;
            var history = NOTICES.computeIfAbsent(values, ignored -> new HashMap<>())
                    .computeIfAbsent(server, ignored -> new HashSet<>());
            if (history.add(cell) && settings.get(ALERT)) {
                alerts.notice(MonolithHunt.EGG, "Dark Monolith · " + spot.place(), 2.5);
                if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
            }
        });
    }

    private static Map<String, Object> coordinates(Vec3 p, String name) {
        Map<String, Object> data = new HashMap<>();
        data.put("x", (long) p.x());
        data.put("y", (long) p.y());
        data.put("z", (long) p.z());
        if (name != null) data.put("place", name);
        return data;
    }

    private void save() {
        List<Spot> fresh = hunt.book.takeFresh();
        if (fresh.isEmpty()) return;
        saved = hunt.book.save();
        settings.set(LEARNED, saved);
        for (Spot s : fresh)
            triggers.fire(Id.of(ID + "_learned"), coordinates(s.cell(), null));
    }

    private void reward(TextMatch m) {
        if (!here()) return;
        Spot spot = hunt.find(player.feet().orElse(null), area(), time.millis());
        save();
        long money = m.group("coins") == null ? 0 : m.number("coins");
        long dust = m.group("powder") == null ? 0 : m.number("powder");
        String other = Objects.requireNonNullElse(m.group("other"), "");
        tracker.add("finds", 1);
        if (money > 0) tracker.add("coins", money);
        if (dust > 0) tracker.add("powder", dust);
        if (!other.isEmpty()) {
            tracker.add("others", 1);
            tracker.setLabel("last_other", other);
        }
        refresh();
        Map<String, Object> data = new HashMap<>();
        if (spot != null) data.put("place", spot.place());
        data.put("coins", money);
        data.put("powder", dust);
        data.put("other", other);
        triggers.fire(Id.of(ID + "_found"), data);
    }

    private static long count(ValuePublisher<Long> publisher, double amount) {
        long n = Math.round(amount);
        if (n > 0) publisher.set(n);
        else publisher.clear();
        return n;
    }

    private void refresh() {
        if (!here()) {
            hunt.eggs.clear();
            publishers.forEach(ValuePublisher::clear);
            draw(List.of());
            return;
        }
        long now = time.millis();
        hunt.expire(now, settings.get(RECHECK));
        boolean active = settings.get(SHOW).equals("always") || hunt.hunting(now, settings.get(HUNT_MINUTES));
        Vec3 feet = player.feet().orElse(null);
        Spot target = feet == null ? null : hunt.next(feet);
        Vec3 egg = feet == null ? null : hunt.nearestEgg(feet);
        int known = hunt.book.spots.size();
        int done = hunt.checked.size();
        available.set(blocks.available());
        hunting.set(active);
        visible.set(egg != null);
        spots.set((long) known);
        checked.set((long) done);
        long finds = count(found, tracker.session("finds"));
        count(total, tracker.total("finds"));
        long money = count(coins, tracker.session("coins"));
        long dust = count(powder, tracker.session("powder"));
        if (target == null) {
            next.clear();
            distance.clear();
        } else {
            next.set(target.place());
            distance.set(Math.round(feet.distanceTo(target.cell())));
        }
        if (settings.get(HUD) && (egg != null || active && (target != null || finds > 0))) {
            String name = egg != null ? "Dark Monolith" : target == null ? "" : label(target);
            Vec3 point = egg != null ? egg : target == null ? null : target.cell();
            card.set(new Card(name, point == null ? 0 : Math.round(feet.distanceTo(point)), done, active ? known : 0,
                    finds, money, dust));
        } else card.clear();
        if (!settings.get(MARKERS) || feet == null) draw(List.of());
        else markers(active ? hunt.unchecked(feet) : List.of());
    }

    /** A spot is only a place to look at. An egg gets its own mark once it is in view. */
    private static String label(Spot spot) { return "Check " + spot.place(); }

    private void markers(List<Spot> open) {
        List<Shape> marks = new ArrayList<>();
        var own = waypoints.savedOn(values.get(SkyblockValues.ISLAND).orElse(""));
        int left = settings.get(MAX).intValue();
        for (Spot spot : open) {
            Vec3 p = spot.cell();
            if (own.stream().anyMatch(w -> w.center().distanceTo(p.add(.5, .5, .5)) <= 3)) continue;
            marks.add(new Shape.Outline(new Box(p, p.add(1, 1, 1)), 0x885bbaff, false, true));
            marks.add(new Shape.Label(p.add(.5, 1.2, .5), label(spot), 0xff5bbaff, true, true));
            if (--left == 0) break;
        }
        for (Vec3 p : hunt.eggs.keySet())
            marks.add(new Shape.Outline(new Box(p, p.add(1, 1, 1)).grow(.03), 0xffb58cff, false, false));
        draw(marks);
    }

    private void draw(List<Shape> marks) {
        if (drawn.equals(marks)) return;
        drawn = List.copyOf(marks);
        shapes.set(drawn);
    }

    record Card(String name, long meters, int checked, int known, long finds, long coins, long powder) {
        Element render(boolean details) {
            List<Element> rows = new ArrayList<>();
            if (!name.isEmpty()) rows.add(Ui.row(name, meters + " m"));
            if (known > 0) rows.add(Ui.row("Checked", checked + "/" + known, Tone.NEUTRAL));
            if (details) {
                if (finds > 0) rows.add(Ui.row("Found", Long.toString(finds), Tone.NEUTRAL));
                if (coins > 0) rows.add(Ui.symbolRow("Coins", MiningTab.compact(coins), Tone.NEUTRAL));
                if (powder > 0) rows.add(Ui.row("Powder", MiningTab.compact(powder), Tone.NEUTRAL));
            }
            return rows.isEmpty() ? Element.EMPTY : Ui.card(Element.EMPTY, rows);
        }
    }
}
