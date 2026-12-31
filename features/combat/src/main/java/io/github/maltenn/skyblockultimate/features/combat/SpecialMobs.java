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
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.HelmetDrops;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.MarkStyle;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.KillCredited;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.combat.SpecialRead.Special;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.regex.Matcher;

/** Reads colour and words from the mob's own visible tag, confirmed by a session health ratio.
 * Nothing hidden is revealed. */
@RegisterFeature(id = "combat.special_mobs")
public final class SpecialMobs implements Feature {
    private static final String PREFIX = "combat.special_mobs.";
    public static final Setting<Boolean> BOX = Setting.toggle(PREFIX + "box", true);
    public static final Setting<String> MARK = MarkStyle.seen(PREFIX + "mark", MarkStyle.OUTLINE);
    public static final Setting<Boolean> ALERT_RUNIC = Setting.toggle(PREFIX + "alert_runic", false);
    public static final Setting<Boolean> ALERT_CORRUPTED = Setting.toggle(PREFIX + "alert_corrupted", false);
    public static final Setting<Long> RANGE = Setting.wholeNumber(PREFIX + "range", 32, 4, 64);
    public static final Setting<String> RUNIC_COLOR = Setting.color(PREFIX + "runic_color", "FFFF55FF");
    public static final Setting<String> CORRUPTED_COLOR = Setting.color(PREFIX + "corrupted_color", "FFAA00AA");
    public static final Setting<String> BOTH_COLOR = Setting.color(PREFIX + "both_color", "FFFF5555");

    public static final ValueKey<Long> RUNIC_NEAR = ValueKey.of("combat.runic_near", Long.class);
    public static final ValueKey<Long> CORRUPTED_NEAR = ValueKey.of("combat.corrupted_near", Long.class);
    public static final ValueKey<String> SPECIAL_NEAREST = ValueKey.of("combat.special_nearest", String.class);
    public static final ValueKey<Long> SPECIAL_DISTANCE = ValueKey.of("combat.special_distance", Long.class);
    public static final ValueKey<Long> RUNIC_KILLS = ValueKey.of("combat.runic_kills", Long.class);
    public static final ValueKey<Long> CORRUPTED_KILLS = ValueKey.of("combat.corrupted_kills", Long.class);
    public static final ValueKey<Long> RUNES_DROPPED = ValueKey.of("combat.runes_dropped", Long.class);

    static final Id TRACKER = Id.of("special_mobs");
    private static final int MAX = 30;
    private static final long WINDOW = 10_000;
    private record Sighting(long first, long last, SpecialKind kind, String name, OptionalInt level, boolean killed) {}
    private record Nearby(Special special, double distance) {}
    /** A mob that may be special, with what its lines and its tag's colour say. */
    private record Candidate(Mob mob, OptionalInt rgb, Optional<Matcher> mark) {}

    private final NormalHealth normal = new NormalHealth();
    private final Map<Integer, Sighting> seen = new HashMap<>();
    private Settings settings;
    private Values values;
    private Tracker tracker;
    private Mobs mobs;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource clock;
    private WorldShapes.Handle shapes;
    private List<Shape> drawn = List.of();
    private Subscription need;
    private HelmetDrops helmet;
    private ValuePublisher<Long> runicNear;
    private ValuePublisher<Long> corruptedNear;
    private ValuePublisher<String> nearest;
    private ValuePublisher<Long> distance;
    private long lastAlert;
    private long lastRunicKill;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        tracker = context.service(Trackers.class).tracker(TRACKER);
        mobs = context.service(Mobs.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.style(MARK);
        drawn = List.of();
        runicNear = context.own(values.publish(RUNIC_NEAR));
        corruptedNear = context.own(values.publish(CORRUPTED_NEAR));
        nearest = context.own(values.publish(SPECIAL_NEAREST));
        distance = context.own(values.publish(SPECIAL_DISTANCE));
        var runic = context.own(values.publish(RUNIC_KILLS));
        var corrupted = context.own(values.publish(CORRUPTED_KILLS));
        var runes = context.own(values.publish(RUNES_DROPPED));
        Runnable refresh = () -> {
            runic.set(Math.round(tracker.session("runic_kills")));
            corrupted.set(Math.round(tracker.session("corrupted_kills")));
            runes.set(Math.round(tracker.session("runes")));
        };
        refresh.run();
        reset();
        context.own(tracker.onReset(refresh));
        context.own((Subscription) this::release);
        for (var key : List.of(SkyblockValues.SERVER, SkyblockValues.ISLAND, SkyblockValues.PROFILE_ID)) {
            context.own(values.observe(key, ignored -> {
                reset();
                refresh.run();
            }));
        }
        context.on(MobsUpdated.class, event -> update(event.mobs()));
        context.on(KillCredited.class, kill -> died(kill.death(), refresh));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), SpecialPatterns.RUNE_DROP, match -> {
            if (need == null) {
                return;
            }
            long count = match.group("count") == null ? 1 : Long.parseLong(match.group("count"));
            boolean afterRunic = clock.millis() - lastRunicKill <= 5000;
            helmet.offer(match.group("rune") + " Rune " + match.group("tier"), settled -> {
                long got = settled.outcome().count(count);
                if (got == 0) return;
                tracker.add("runes", got);
                refresh.run();
                triggers.fire(Id.of("combat.rune_drop"), Map.of("rune", match.group("rune"),
                        "tier", match.group("tier"), "count", got, "after_runic", afterRunic));
            });
        }));
        context.own(context.service(Hud.class).add(HudWidget.builder("combat.special_mobs")
                .name("hud.combat.special_mobs").hiddenByDefault()
                .placement(new Placement(new Placement.Target.Vanilla(VanillaElement.SIDEBAR),
                        Anchor.TOP_RIGHT, Anchor.BOTTOM_RIGHT, -8, -8, 1f))
                .content(SpecialMobs::content).activity(RUNIC_KILLS, CORRUPTED_KILLS)
                .preview(RUNIC_NEAR, 1L).preview(CORRUPTED_NEAR, 2L)
                .preview(SPECIAL_NEAREST, "Runic Zombie").preview(SPECIAL_DISTANCE, 12L)
                .preview(RUNIC_KILLS, 3L).preview(CORRUPTED_KILLS, 41L).preview(RUNES_DROPPED, 2L).build()));
        helmet = HelmetDrops.open(context);
    }

    private void release() {
        if (need != null) {
            var previous = need;
            need = null;
            previous.close();
        }
    }

    private void reset() {
        String island = Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
        // Tracking and the HUD values need reads even with all visual options off.
        if (island.equals("the_rift") || island.equals("dungeon")) {
            release();
        } else if (need == null) {
            need = mobs.need();
        }
        seen.clear();
        normal.clear();
        lastAlert = lastRunicKill = clock.millis() - WINDOW;
        show(List.of());
        runicNear.clear();
        corruptedNear.clear();
        nearest.clear();
        distance.clear();
    }

    private void update(List<Mob> list) {
        if (need == null) {
            return;
        }
        long now = clock.millis();
        if (!seen.isEmpty()) {
            seen.values().removeIf(s -> now - s.last() > WINDOW);
        }
        boolean colours = mobs.tagColorsAvailable();
        // Learn first so a normal mob later in the same snapshot can confirm a special. Nearly every mob is
        // plain, and one look settles that; only the others are read, once the whole snapshot is learned.
        Map<String, Integer> attached = Map.of();
        List<Candidate> candidates = List.of();
        for (int i = 0; i < list.size(); i++) {
            Mob mob = list.get(i);
            boolean marked = false;
            for (int n = 0; n < mob.lines().size(); n++) {
                String line = mob.lines().get(n);
                if (line.contains("Corrupted")) {
                    if (attached.isEmpty()) {
                        attached = new HashMap<>();
                    }
                    attached.merge(line.strip(), 1, Integer::sum);
                    marked = true;
                }
            }
            if (mob.boss() || mob.spawnedBy().isPresent()) {
                continue;
            }
            Optional<Matcher> mark = marked ? SpecialRead.corrupted(mob.lines()) : Optional.empty();
            OptionalInt rgb = mobs.tagColor(mob.id());
            boolean plain = colours && SpecialRead.plain(mob, rgb, mark);
            if (mob.level().isPresent() && mob.maxHealth().isPresent()
                    && (plain || !colours && SpecialRead.read(mob, rgb, false, normal, mark).isEmpty())) {
                normal.observe(mob.name(), mob.level(), mob.maxHealth().getAsLong());
            }
            if (!plain) {
                if (candidates.isEmpty()) {
                    candidates = new ArrayList<>();
                }
                candidates.add(new Candidate(mob, rgb, mark));
            }
        }
        List<Nearby> near = new ArrayList<>();
        Vec3 player = mobs.player().orElse(null);
        long range = settings.get(RANGE);
        if (player != null) {
            for (Candidate candidate : candidates) {
                double d = player.distanceTo(candidate.mob().position());
                if (d <= range) {
                    SpecialRead.read(candidate.mob(), candidate.rgb(), colours, normal, candidate.mark())
                            .ifPresent(s -> near.add(new Nearby(s, d)));
                }
            }
            List<NameTag> tags = mobs.nameTags();
            for (int i = 0; i < tags.size(); i++) {
                NameTag tag = tags.get(i);
                if (!tag.text().contains("Corrupted")) continue;
                String line = tag.text().strip();
                if (attached.getOrDefault(line, 0) > 0) {
                    attached.merge(line, -1, Integer::sum);
                    continue;
                }
                double d = player.distanceTo(tag.position());
                if (d <= range) {
                    SpecialRead.readTag(tag).ifPresent(s -> near.add(new Nearby(s, d)));
                }
            }
        }
        if (near.size() > 1) near.sort(Comparator.comparingDouble(Nearby::distance));
        render(near, now);
    }

    private void render(List<Nearby> near, long now) {
        List<Shape> draw = new ArrayList<>();
        int bodies = 0;
        long runic = 0;
        long corrupted = 0;
        for (Nearby entry : near) {
            Special s = entry.special();
            if (s.kind().runic()) {
                runic++;
            }
            if (s.kind().corrupted()) {
                corrupted++;
            }
            Sighting old = seen.get(s.id());
            seen.put(s.id(), new Sighting(old == null ? now : old.first(), now, s.kind(), s.baseName(), s.level(),
                    old != null && old.killed()));
            if (old == null) {
                spotted(s, Math.round(entry.distance()), now);
            }
            if (s.box().isPresent() && bodies++ < MAX) {
                draw(draw, s.box().get(), s.kind());
            }
        }
        show(draw);
        runicNear.set(runic);
        corruptedNear.set(corrupted);
        if (near.isEmpty()) {
            nearest.clear();
            distance.clear();
        } else {
            Special s = near.getFirst().special();
            nearest.set(s.kind().label().replace(" · ", " ") + " " + s.baseName());
            distance.set(Math.round(near.getFirst().distance()));
        }
    }

    /** New shapes make the whole world's list again, so only hand over what differs. */
    private void show(List<Shape> next) {
        if (next.equals(drawn)) {
            return;
        }
        drawn = next;
        shapes.set(next);
    }

    private void draw(List<Shape> draw, Box box, SpecialKind kind) {
        Setting<String> setting = switch (kind) {
            case RUNIC -> RUNIC_COLOR;
            case CORRUPTED -> CORRUPTED_COLOR;
            case BOTH -> BOTH_COLOR;
        };
        int color = ColorCode.of(settings.get(setting), setting);
        if (settings.get(BOX)) {
            draw.add(new Shape.Outline(box, color, false, false));
        }
        Vec3 top = new Vec3(box.center().x(), box.max().y() + 0.5, box.center().z());
        draw.add(new Shape.Label(top, kind.label(), color, false, false));
    }

    private void spotted(Special s, long blocks, long now) {
        count(s.kind(), "_seen");
        triggers.fire(Id.of("combat.special_spotted"), Map.of("kind", s.kind().id(), "name", s.baseName(),
                "level", s.level().orElse(-1), "distance", blocks, "source", s.source(), "confirmed", s.confirmed()));
        boolean runic = s.kind().runic() && settings.get(ALERT_RUNIC);
        if (now - lastAlert >= WINDOW && (runic || s.kind().corrupted() && settings.get(ALERT_CORRUPTED))) {
            lastAlert = now;
            alerts.title((runic ? "Runic " : "Corrupted ") + s.baseName(), 2);
            alerts.sound(runic ? Alerts.Sound.MOB : Alerts.Sound.PING);
        }
    }

    private void count(SpecialKind kind, String suffix) {
        if (kind.runic()) {
            tracker.add("runic" + suffix, 1);
        }
        if (kind.corrupted()) {
            tracker.add("corrupted" + suffix, 1);
        }
    }

    private void died(MobDied death, Runnable refresh) {
        if (need == null) {
            return;
        }
        long now = clock.millis();
        Sighting sight = seen.get(death.id());
        var mark = SpecialRead.corrupted(death.lines());
        boolean recent = sight != null && now - sight.last() <= WINDOW;
        if (recent ? sight.killed() : mark.isEmpty()) {
            return;
        }
        SpecialKind kind = recent ? sight.kind() : SpecialKind.CORRUPTED;
        if (mark.isPresent() && kind.runic()) {
            kind = SpecialKind.BOTH;
        }
        String name = mark.isPresent() ? mark.get().group("name") : sight.name();
        OptionalInt level = recent ? sight.level() : mark.get().group("level") == null ? OptionalInt.empty()
                : OptionalInt.of(Integer.parseInt(mark.get().group("level")));
        // A lingering corrupted line can also match the first-read fallback.
        seen.put(death.id(), new Sighting(recent ? sight.first() : now, now, kind, name, level, true));
        count(kind, "_kills");
        if (kind.runic()) {
            lastRunicKill = now;
        }
        refresh.run();
        triggers.fire(Id.of("combat.special_killed"), Map.of("kind", kind.id(), "name", name, "level", level.orElse(-1)));
    }

    static Element content(ValueReader values) {
        long runic = values.get(RUNIC_NEAR).orElse(0L);
        long corrupted = values.get(CORRUPTED_NEAR).orElse(0L);
        String closest = values.get(SPECIAL_NEAREST)
                .map(name -> name + " · " + values.get(SPECIAL_DISTANCE).orElse(0L) + " m").orElse("Not seen");
        return Ui.card(
                Ui.row("Runic near", Long.toString(runic)),
                Ui.row("Corrupted near", Long.toString(corrupted)),
                Ui.row("Nearest", closest),
                Ui.row("Kills", values.get(RUNIC_KILLS).orElse(0L) + " runic · "
                        + values.get(CORRUPTED_KILLS).orElse(0L) + " corrupted"),
                Ui.row("Runes dropped", Long.toString(values.get(RUNES_DROPPED).orElse(0L))));
    }
}
