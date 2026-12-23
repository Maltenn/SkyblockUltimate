package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.mining.CommissionTargets.Target;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** Name the next commission target and mark visible bodies for all open kill commissions. */
@RegisterFeature(id = "mining.commission_target", islands = {MiningTab.DWARVEN_MINES, MiningTab.CRYSTAL_HOLLOWS,
        MiningTab.MINESHAFT})
public final class CommissionTarget implements Feature {
    private static final String ID = "mining.commission_target";
    public static final ValueKey<String> TARGET = ValueKey.of(ID, String.class);
    public static final ValueKey<String> KIND = ValueKey.of(ID + "_kind", String.class);
    public static final ValueKey<String> TARGETS = ValueKey.of(ID + "s", String.class);
    public static final ValueKey<Long> NEAR = ValueKey.of(ID + "_near", Long.class);
    public static final ValueKey<Long> UNKNOWN = ValueKey.of(ID + "_unknown", Long.class);
    public static final Setting<Boolean> HIGHLIGHT = Setting.toggle(ID + ".highlight", true);
    public static final Setting<Boolean> LABELS = Setting.toggle(ID + ".labels", true);
    public static final Setting<String> COLOR = Setting.text(ID + ".color", "FFFFD54F");
    public static final Setting<Boolean> NEAR_SOUND = Setting.toggle(ID + ".near_sound", false);
    public static final Setting<Long> REPEAT_SECONDS = Setting.wholeNumber(ID + ".repeat_seconds", 30, 5, 600);
    static final int MAX = 30;
    private static final int MAX_LABELS = 10;

    private Settings settings;
    private Mobs mobs;
    private WorldShapes.Handle shapes;
    private Triggers triggers;
    private Alerts alerts;
    private InstantSource clock;
    private ValuePublisher<String> target, kind, targets;
    private ValuePublisher<Long> near, unknown;
    private List<Target> open = List.of();
    private final TextMemo<Optional<Target>> matches = new TextMemo<>(
            name -> CommissionTargets.match(open, name, false));
    private List<Mob> lastRead = List.of();
    private Subscription need;
    private int count;
    private Instant lastPing;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        mobs = context.service(Mobs.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        clock = context.service(InstantSource.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        Values values = context.service(Values.class);
        target = context.own(values.publish(TARGET));
        kind = context.own(values.publish(KIND));
        targets = context.own(values.publish(TARGETS));
        near = context.own(values.publish(NEAR));
        unknown = context.own(values.publish(UNKNOWN));
        context.own((Subscription) this::release);
        context.own(settings.onChange(HIGHLIGHT, ignored -> refresh()));
        context.own(settings.onChange(LABELS, ignored -> draw()));
        context.own(settings.onChange(COLOR, ignored -> draw()));
        context.on(MobsUpdated.class, event -> {
            if (need != null) {
                lastRead = event.mobs();
                draw();
            }
        });
        MiningTab.watch(context, "Commissions", widget ->
                update(CommissionTargets.open(widget.map(TabWidget::lines).orElse(List.of()))));
    }

    private Target first() {
        for (Target entry : open) {
            if (!entry.unknown()) {
                return entry;
            }
        }
        return null;
    }

    private void update(List<Target> next) {
        Target previous = first();
        open = next;
        Target current = first();
        if (current == null) {
            target.clear();
            kind.clear();
        } else {
            target.set(current.label());
            kind.set(current.kind());
        }
        if (open.isEmpty()) {
            targets.clear();
            unknown.clear();
        } else {
            targets.set(open.stream().map(t -> t.commission() + ": " + t.label()).collect(Collectors.joining("\n")));
            unknown.set(open.stream().filter(Target::unknown).count());
        }
        refresh();
        if (current != null && (previous == null || !previous.commission().equals(current.commission()))) {
            triggers.fire(Id.of(ID + "_changed"), Map.of("target", current.label(), "kind", current.kind(),
                    "commission", current.commission()));
        }
    }

    private void release() {
        if (need != null) {
            need.close();
            need = null;
        }
        lastRead = List.of();
    }

    private void refresh() {
        if (settings.get(HIGHLIGHT) && open.stream().anyMatch(t -> t.kind().equals("mob"))) {
            if (need == null) {
                need = mobs.need();
            }
        } else {
            release();
        }
        // Re-filter the last immutable snapshot immediately, even if other kills are still open.
        draw();
    }

    private void draw() {
        int color = color(settings.get(COLOR));
        boolean labels = settings.get(LABELS);
        List<Shape> next = new ArrayList<>();
        int previous = count;
        count = 0;
        String nearest = "";
        Target written = null;
        String label = "";
        matches.begin(open);
        for (Mob mob : lastRead) { // MobsUpdated guarantees nearest first.
            if (mob.box().isEmpty() || mob.ownedByPlayer()) {
                continue;
            }
            // Corleone can use the same tag as a member. Health belongs to the body.
            var match = mob.maxHealth().orElse(0) == 1_000_000
                    ? CommissionTargets.match(open, mob) : matches.get(mob.name());
            if (match.isEmpty()) {
                continue;
            }
            Target hit = match.get();
            if (count == 0) {
                nearest = hit.label();
            }
            var box = mob.box().get();
            next.add(new Shape.Outline(box, color, false, false));
            if (labels && count < MAX_LABELS) {
                var above = mob.position().add(0, box.max().y() - mob.position().y() + 0.3, 0);
                if (hit != written) {
                    written = hit;
                    label = hit.commission() + " " + hit.progress();
                }
                next.add(new Shape.Label(above, label, color, false, false));
            }
            if (++count == MAX) {
                break;
            }
        }
        shapes.set(next);
        if (open.isEmpty()) {
            near.clear();
        } else {
            near.set((long) count);
        }
        if (previous == 0 && count > 0) {
            Instant now = clock.instant();
            if (lastPing == null || !now.isBefore(lastPing.plusSeconds(settings.get(REPEAT_SECONDS)))) {
                lastPing = now;
                triggers.fire(NEAR.id(), Map.of("target", nearest, "count", (long) count));
                if (settings.get(NEAR_SOUND)) {
                    alerts.sound(Alerts.Sound.PING);
                }
            }
        }
    }

    private static int color(String text) {
        String hex = text.strip();
        if (hex.startsWith("#")) {
            hex = hex.substring(1);
        }
        if (hex.length() == 8 || hex.length() == 6) {
            try {
                return HexFormat.fromHexDigits(hex) | (hex.length() == 6 ? 0xFF000000 : 0);
            } catch (IllegalArgumentException ignored) {
                // Fall back to the default below.
            }
        }
        return HexFormat.fromHexDigits(COLOR.defaultValue());
    }
}
