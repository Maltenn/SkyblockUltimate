package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.mining.CommissionTargets.Target;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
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
    public static final Setting<String> BLOCKS = Setting.choice(ID + ".blocks", "titanium", "titanium", "all", "none");
    static final int MAX = 30;
    /** Veins are large. The nearest few blocks say where to swing. */
    static final int MAX_BLOCKS = 12;
    private static final int REACH = 8;
    private static final Set<String> TOOLS = Set.of("PICKAXE", "DRILL", "GAUNTLET");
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
    private Values values;
    private VisibleBlocks world;
    private WorldShapes.Handle blocks;
    /** The vanilla ids of the open block commissions on this island. */
    private Set<String> wanted = Set.of();
    private Set<String> names = Set.of();
    private boolean blocksShown;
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
        shapes.category(MarkerLook.HELPERS);
        shapes.living();
        values = context.service(Values.class);
        world = context.service(VisibleBlocks.class);
        blocks = context.own(context.service(WorldShapes.class).add(List.of()));
        blocks.category(MarkerLook.HELPERS);
        context.own(settings.onChange(BLOCKS, ignored -> materials()));
        context.own(values.observe(SkyblockValues.AREA, ignored -> materials()));
        context.scheduler().every(10, this::blocks);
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
        materials();
        if (current != null && (previous == null || !previous.commission().equals(current.commission()))) {
            triggers.fire(Id.of(ID + "_changed"), Map.of("target", current.label(), "kind", current.kind(),
                    "commission", current.commission()));
        }
    }

    private void materials() {
        String mode = settings.get(BLOCKS);
        String island = values.get(SkyblockValues.ISLAND).orElse("");
        // "Royal Mines Titanium" counts nowhere else.
        String area = values.get(SkyblockValues.AREA).orElse("").strip();
        names = mode.equals("none") || island.isEmpty() ? Set.of() : open.stream()
                .filter(t -> t.kind().equals("block") && (mode.equals("all") || t.material().equals("Titanium"))
                        && (t.area().isEmpty() || t.area().equalsIgnoreCase(area)))
                .map(Target::material).collect(Collectors.toUnmodifiableSet());
        wanted = names.isEmpty() ? Set.of() : BlockTable.ROWS.stream()
                .filter(row -> row.islands().contains(island) && named(row)).map(BlockTable.Row::vanillaId)
                .collect(Collectors.toUnmodifiableSet());
        blocks();
    }

    private boolean named(BlockTable.Row row) {
        return names.contains(row.name()) || row.category() == BlockTable.Category.MITHRIL && names.contains("Mithril")
                || row.gem().isPresent() && names.contains("Gemstone");
    }

    /** Only blocks in sight, only with a mining tool in hand. */
    private void blocks() {
        boolean mining = !wanted.isEmpty() && values.get(SkyblockValues.HELD_ITEM)
                .filter(item -> TOOLS.contains(item.type())).isPresent();
        if (!mining) {
            if (blocksShown) blocks.set(List.of());
            blocksShown = false;
            return;
        }
        String island = values.get(SkyblockValues.ISLAND).orElse("");
        String area = values.get(SkyblockValues.AREA).orElse("");
        int color = color(settings.get(COLOR));
        List<Shape> next = new ArrayList<>();
        for (var block : world.near(wanted, REACH)) {
            if (BlockTable.lookup(block.block(), island, area).filter(this::named).isEmpty()) continue;
            var p = block.position();
            next.add(new Shape.Outline(Box.block((int) p.x(), (int) p.y(), (int) p.z()).grow(-0.01), color, false, false));
            if (next.size() == MAX_BLOCKS) break;
        }
        if (next.isEmpty() && !blocksShown) return;
        blocksShown = !next.isEmpty();
        blocks.set(next);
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
