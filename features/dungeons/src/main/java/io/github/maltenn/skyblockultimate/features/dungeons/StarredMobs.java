package io.github.maltenn.skyblockultimate.features.dungeons;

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
import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.MarkStyle;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.dungeons.MobClass.Classified;
import io.github.maltenn.skyblockultimate.features.dungeons.MobClass.Kind;
import io.github.maltenn.skyblockultimate.features.dungeons.MobClass.Rules;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@RegisterFeature(id = "dungeons.starred", islands = {"dungeon"})
public final class StarredMobs implements Feature {
    public static final Setting<Boolean> OUTLINE = Setting.toggle("dungeons.starred.outline", true);
    public static final Setting<String> MARK = MarkStyle.seen("dungeons.starred.mark", MarkStyle.OUTLINE);
    public static final Setting<Boolean> MINIBOSSES = Setting.toggle("dungeons.starred.minibosses", true);
    public static final Setting<Boolean> FELS = Setting.toggle("dungeons.starred.fels", true);
    public static final Setting<Boolean> BATS = Setting.toggle("dungeons.starred.bats", true);
    public static final Setting<Long> RANGE = Setting.wholeNumber("dungeons.starred.range", 24, 4, 64);
    public static final Setting<String> DANGER_NAMES = Setting.text("dungeons.starred.danger_names", "");
    public static final Setting<Long> DANGER_HEALTH = Setting.wholeNumber("dungeons.starred.danger_health", 0, 0, 1_000_000_000);
    public static final Setting<Boolean> LAST_HINT = Setting.toggle("dungeons.starred.last_hint", true).more();
    public static final Setting<Boolean> HUD = Setting.toggle("dungeons.starred.hud", true);
    public static final Setting<Boolean> ALERT_MINIBOSS = Setting.toggle("dungeons.starred.alert_miniboss", true);
    public static final Setting<Boolean> SOUND = Setting.toggle("dungeons.starred.sound", false).onlyIf(ALERT_MINIBOSS);
    public static final Setting<String> COLOR_STARRED = Setting.color("dungeons.starred.color_starred", "FFE0AF68");
    public static final Setting<String> COLOR_MINIBOSS = Setting.color("dungeons.starred.color_miniboss", "FFF7768E");
    public static final Setting<String> COLOR_FEL = Setting.color("dungeons.starred.color_fel", "FFBB9AF7");
    public static final Setting<String> COLOR_DANGER = Setting.color("dungeons.starred.color_danger", "FFFF9E64");

    public static final ValueKey<Long> STARRED_NEAR = ValueKey.of("dungeon.starred_near", Long.class);
    public static final ValueKey<Boolean> STARRED_LAST = ValueKey.of("dungeon.starred_last", Boolean.class);
    public static final ValueKey<String> MINIBOSS_NEAR = ValueKey.of("dungeon.miniboss_near", String.class);
    public static final ValueKey<Long> STARRED_KILLS = ValueKey.of("dungeon.starred_kills", Long.class);
    public static final ValueKey<Long> MINIBOSS_KILLS = ValueKey.of("dungeon.miniboss_kills", Long.class);
    static final ValueKey<Card> CARD = ValueKey.of("dungeon.starred_card", Card.class);

    private static final String BAT = "minecraft:bat";
    private static final KeptRun<RoomCount.Kills> RUN = new KeptRun<>();
    private final RunClock clock = new RunClock();
    private final RoomCount room = new RoomCount();
    private final Set<Integer> announced = new HashSet<>();
    private final MobClass classifier = new MobClass();
    private final SleepingFels sleeping = new SleepingFels();
    private List<Mob> current = List.of();
    private boolean unread;
    private Map<Integer, Marker> drawn = Map.of();
    private Subscription demand, bats;
    private String floor;
    private long dangerKills;
    private Rules rules;
    private Settings settings;
    private Values values;
    private Mobs mobs;
    private InstantSource time;
    private Alerts alerts;
    private Triggers triggers;
    private WorldShapes.Handle shapes;
    private ValuePublisher<Long> near;
    private ValuePublisher<Boolean> last;
    private ValuePublisher<String> boss;
    private ValuePublisher<Long> stars;
    private ValuePublisher<Long> bosses;
    private ValuePublisher<Card> card;

    @Override
    public void activate(FeatureContext context) {
        mobs = context.service(Mobs.class);
        demand = mobs.need();
        context.own(this::stopReading);
        context.own(() -> {
            if (bats != null) bats.close();
        });
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.style(MARK);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        RUN.open(context);
        time = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        near = context.own(values.publish(STARRED_NEAR));
        last = context.own(values.publish(STARRED_LAST));
        boss = context.own(values.publish(MINIBOSS_NEAR));
        stars = context.own(values.publish(STARRED_KILLS));
        bosses = context.own(values.publish(MINIBOSS_KILLS));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder("dungeons.starred").hiddenByDefault().name("Starred mobs")
                .placement(Placement.screen(Anchor.TOP_LEFT, 4, 120)).show(Show.ALWAYS)
                .content(v -> v.get(CARD).map(Card::render).orElse(Element.EMPTY))
                .preview(CARD, new Card(1, true, "Shadow Assassin · 1.2M HP", 9, 2)).build()));

        rules = readRules();
        watchBats();
        for (Setting<?> setting : List.of(OUTLINE, MARK, MINIBOSSES, FELS, BATS, RANGE, DANGER_NAMES, DANGER_HEALTH,
                LAST_HINT, HUD, COLOR_STARRED, COLOR_MINIBOSS, COLOR_FEL, COLOR_DANGER)) {
            context.own(settings.onChange(setting, ignored -> {
                rules = readRules();
                watchBats();
                refresh();
            }));
        }
        floor = values.get(DungeonRun.FLOOR).orElse(null);
        context.own(values.observe(DungeonRun.FLOOR, value -> value.ifPresent(next -> {
            if (floor != null && !floor.equals(next)) reset();
            floor = next;
            if (demand == null && next.equals(clock.floor())) demand = mobs.need();
        })));
        context.on(SidebarChanged.class, event -> sidebar(event.sidebar()));
        context.on(MobsUpdated.class, event -> {
            current = event.mobs();
            unread = true;
            refresh();
            for (int id : room.vanished(time.millis())) died(id, room.name(id));
        });
        context.on(MobDied.class, this::died);
        sidebar(context.service(SkyblockState.class).sidebar());
    }

    private Rules readRules() {
        return new Rules(settings.get(DANGER_NAMES), settings.get(DANGER_HEALTH));
    }

    private void sidebar(Sidebar side) {
        boolean active = clock.started();
        String previous = clock.floor();
        boolean restarted = clock.update(DungeonText.lines(side));
        // Drop the old world's read on a floor transition. Resume on floor confirmation
        // or the next stable sidebar if the score feature is disabled.
        if (previous != null && !previous.equals(clock.floor())) {
            stopReading();
            floor = clock.floor();
        } else if (demand == null && clock.started()) demand = mobs.need();
        if (restarted) reset();
        var kept = RUN.sync(values, clock, time.millis(), room.kills());
        if (kept != room.kills()) {
            // Back after a disconnect: the run's count goes on.
            room.resume(kept);
            refresh();
        } else if (active != clock.started()) refresh();
    }

    private void watchBats() {
        boolean wanted = settings.get(BATS) && (settings.get(OUTLINE) || MarkStyle.named(settings.get(MARK)));
        if (wanted == (bats != null)) return;
        if (wanted) bats = mobs.watchBodies(Set.of(BAT));
        else {
            bats.close();
            bats = null;
        }
    }

    private void stopReading() {
        if (demand != null) demand.close();
        demand = null;
    }

    private void reset() {
        room.reset();
        dangerKills = 0;
        announced.clear();
        sleeping.reset();
        unread = false;
        current = List.of();
        refresh();
    }

    private void died(MobDied death) {
        died(death.id(), death.name());
    }

    private void died(int id, String name) {
        long now = time.millis();
        boolean wasLast = room.lastBeforeDeath(id, now);
        Kind kind = room.onDied(id, now);
        if (kind == Kind.NONE) return;
        current = current.stream().filter(m -> m.id() != id).toList();
        refresh();
        long kills = switch (kind) {
            case STARRED -> room.starredKills();
            case MINIBOSS -> room.minibossKills();
            case FEL -> room.felKills();
            case DANGER -> ++dangerKills;
            case NONE -> throw new IllegalStateException();
        };
        triggers.fire(Id.of("dungeon.starred_killed"), Map.of("kind", kind.name().toLowerCase(Locale.ROOT),
                "name", name, "kills", kills, "last", wasLast));
    }

    private void refresh() {
        Vec3 player = mobs.player().orElse(null);
        double range = settings.get(RANGE);
        var entries = new ArrayList<Classified>();
        classifier.begin();
        if (player != null) {
            for (Mob mob : current) {
                if (mobs.leftOver(mob)) continue;
                Kind kind = classifier.read(mob, rules);
                if (kind == Kind.NONE) room.ignore(mob.id());
                else entries.add(new Classified(mob, kind));
            }
        }
        room.update(entries, player, range, time.millis());
        if (unread) {
            unread = false;
            sleeping.read(mobs.heads(), entries, time.millis());
        }
        boolean hint = settings.get(LAST_HINT) && room.lastStarredNear();
        boolean outline = settings.get(OUTLINE);
        boolean labels = MarkStyle.named(settings.get(MARK));
        boolean fels = settings.get(FELS);
        boolean minibosses = settings.get(MINIBOSSES);
        var markers = new HashMap<Integer, Marker>();
        Mob nearest = null;
        for (var entry : entries) {
            Mob mob = entry.mob();
            Kind kind = entry.kind();
            if (kind == Kind.FEL && !fels) continue;
            if (kind == Kind.MINIBOSS) {
                if (!minibosses) continue;
                double distance = mob.position().distanceTo(player);
                if (distance <= range) {
                    if (nearest == null) nearest = mob; // MobsUpdated is nearest first.
                    if (announced.add(mob.id())) announce(mob, distance);
                }
            }
            if (mob.box().isPresent() && (outline || labels)) {
                String text = labels ? label(mob, kind, hint && room.last(mob.id())) : "";
                markers.put(mob.id(), new Marker(mob.box().get(), color(kind), outline, text));
            }
        }
        // Marks only: a head on the floor is no star, no kill and no alert.
        if (player != null && fels && (outline || labels)) {
            for (var fel : sleeping.within(player, range, time.millis())) {
                String text = !labels ? "" : fel.waking() ? "Fel" : "Fel · asleep";
                markers.put(fel.id(), new Marker(fel.box(), color(Kind.FEL), outline, text));
            }
        }
        // Bats carry no name tag. A Spirit Sceptre shoots bats too, only the health of a secret one differs.
        if (player != null && bats != null) {
            for (var bat : mobs.bodies()) {
                if (!bat.type().equals(BAT) || !SecretSignals.secretHealth(bat.maxHealth().orElse(0))
                        || bat.position().distanceTo(player) > range) continue;
                markers.put(bat.id(), new Marker(bat.box(), color(Kind.STARRED), outline, labels ? "Bat" : ""));
            }
        }
        draw(markers);
        near.set((long) room.starredNear());
        last.set(room.lastStarredNear());
        stars.set(room.starredKills());
        bosses.set(room.minibossKills());
        if (nearest == null) boss.clear();
        else boss.set(nearest.name());
        if (clock.started() && settings.get(HUD)) {
            card.set(new Card(room.starredNear(), hint, nearest == null ? "" : label(nearest, Kind.MINIBOSS, false),
                    room.starredKills(), room.minibossKills()));
        } else card.clear();
    }

    private void announce(Mob mob, double distance) {
        if (settings.get(ALERT_MINIBOSS)) {
            alerts.line(mob.name() + " nearby", 2);
            if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
        }
        Map<String, Object> fields = new HashMap<>();
        fields.put("name", mob.name());
        fields.put("distance", distance);
        mob.health().ifPresent(hp -> fields.put("health", hp));
        triggers.fire(Id.of("dungeon.miniboss_seen"), Map.copyOf(fields));
    }

    private record Marker(Box box, int color, boolean outline, String label) {}

    private void draw(Map<Integer, Marker> markers) {
        if (drawn.equals(markers)) return;
        drawn = markers;
        var next = new ArrayList<Shape>();
        for (Marker m : markers.values()) {
            Box box = m.box();
            if (m.outline()) next.add(new Shape.Outline(box.grow(0.05), m.color(), false, false));
            if (!m.label().isEmpty()) {
                var top = new Vec3(box.center().x(), box.max().y() + 0.9, box.center().z());
                next.add(new Shape.Label(top, m.label(), m.color(), false, false));
            }
        }
        shapes.set(next);
    }

    private int color(Kind kind) {
        return switch (kind) {
            case STARRED -> ColorCode.of(settings.get(COLOR_STARRED), COLOR_STARRED);
            case MINIBOSS -> ColorCode.of(settings.get(COLOR_MINIBOSS), COLOR_MINIBOSS);
            case FEL -> ColorCode.of(settings.get(COLOR_FEL), COLOR_FEL);
            case DANGER -> ColorCode.of(settings.get(COLOR_DANGER), COLOR_DANGER);
            case NONE -> 0;
        };
    }

    private static String label(Mob mob, Kind kind, boolean last) {
        if (last) return "Last ✯";
        // The game writes the star, the name and the health over each of them: a room full needs nothing more.
        if (kind == Kind.STARRED) return "";
        String name = mob.name();
        if (mob.health().isEmpty()) return name;
        long hp = mob.health().getAsLong();
        long unit = hp >= 1_000_000 ? 1_000_000 : hp >= 1000 ? 1000 : 1;
        if (unit == 1) return name + " · " + hp + " HP";
        long tenths = Math.round(hp * 10.0 / unit);
        String number = tenths % 10 == 0 ? Long.toString(tenths / 10) : tenths / 10 + "." + tenths % 10;
        return name + " · " + number + (unit == 1000 ? "k HP" : "M HP");
    }

    record Card(int count, boolean hint, String nearest, long stars, long bosses) {
        Element render() {
            var rows = new ArrayList<Element>();
            if (hint) rows.add(Ui.chip("Last starred mob", Tone.ACCENT));
            if (!nearest.isEmpty()) rows.add(Ui.value(nearest));
            rows.add(Ui.row("Kills", stars + " starred · " + bosses + (bosses == 1 ? " miniboss" : " minibosses")));
            return Ui.card(Ui.header("Starred", Ui.value(count + " nearby")), rows);
        }
    }
}
