package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.AbilityLore;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.EtherwarpHit;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@RegisterFeature(id = "combat.etherwarp")
public final class Etherwarp implements Feature {
    public static final Setting<Boolean> LABEL = Setting.toggle("combat.etherwarp.label", true);
    public static final Setting<Boolean> FAILS = Setting.toggle("combat.etherwarp.show_fails", true);
    public static final Setting<Boolean> DISTANCE = Setting.toggle("combat.etherwarp.distance", false);
    /** Instant Transmission, Wither Impact and the other jumps of a few blocks. */
    public static final Setting<Boolean> SHORT = Setting.toggle("combat.etherwarp.short", false);
    public static final ValueKey<String> STATE = ValueKey.of("combat.etherwarp_state", String.class);
    public static final ValueKey<Double> METRES = ValueKey.of("combat.etherwarp_distance", Double.class);

    private FeatureContext context;
    private Values values;
    private Settings settings;
    private VisibleBlocks blocks;
    private WorldShapes.Handle mark;
    private ValuePublisher<String> state;
    private ValuePublisher<Double> metres;
    private Subscription task;
    private boolean conduit;
    private long cost;
    private int range;
    /** Blocks of the held item's short teleport, 0 without one. */
    private int hop;
    private boolean ether;
    private Vec3 floor;
    private EtherwarpHit last;
    private String status;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        blocks = context.service(VisibleBlocks.class);
        mark = context.own(context.service(WorldShapes.class).add(List.of()));
        mark.category(MarkerLook.HELPERS);
        state = context.own(values.publish(STATE));
        metres = context.own(values.publish(METRES));
        context.own(settings.onChange(SHORT, ignored -> equip(values.get(SkyblockValues.HELD_ITEM))));
        for (var option : List.of(LABEL, FAILS, DISTANCE)) {
            context.own(settings.onChange(option, ignored -> last = null));
        }
        context.own(values.observe(SkyblockValues.HELD_ITEM, this::equip));
        equip(values.get(SkyblockValues.HELD_ITEM));
    }

    private void equip(Optional<SkyblockItem> held) {
        var item = held.orElse(null);
        ether = item != null && capable(item);
        hop = item == null || !settings.get(SHORT) ? 0 : hop(item);
        if (!ether && hop == 0) {
            if (task != null) task.close();
            task = null;
            clear();
            return;
        }
        conduit = item.id().equals("ETHERWARP_CONDUIT");
        range = 57 + (int) Math.clamp(item.number("tuned_transmission").orElse(0).doubleValue(), 0, 4);
        cost = AbilityLore.read(item).stream().filter(a -> a.name().equals("Ether Transmission"))
                .mapToLong(AbilityLore.Ability::manaCost).findFirst().orElse(0);
        // Counter updates can republish the same item every tick. Keep its task and mark.
        if (task == null) task = context.scheduler().every(1, this::tick);
    }

    private static boolean capable(SkyblockItem item) {
        return switch (item.id()) {
            case "ETHERWARP_CONDUIT" -> true;
            case "ASPECT_OF_THE_END", "ASPECT_OF_THE_VOID" -> item.number("ethermerge").orElse(0).doubleValue() == 1;
            default -> false;
        };
    }

    /** A Necron's Blade teleports only with all three scrolls. Ids: SkyHanni SkyBlockItemModifierUtils.kt; OBSERVED */
    private static boolean witherImpact(SkyblockItem item) {
        return item.attribute("ability_scroll").orElse(null) instanceof List<?> scrolls
                && (scrolls.contains("ULTIMATE_WITHER_SCROLL") || scrolls.containsAll(
                        List.of("IMPLOSION_SCROLL", "WITHER_SHIELD_SCROLL", "SHADOW_WARP_SCROLL")));
    }

    /** Ids and blocks: Skyblocker TeleportOverlay.java; OBSERVED */
    static int hop(SkyblockItem item) {
        int tuned = Math.clamp(item.number("tuned_transmission").orElse(0).intValue(), 0, 4);
        return switch (item.id()) {
            case "ASPECT_OF_THE_END", "ASPECT_OF_THE_VOID" -> 8 + tuned;
            case "NECRON_BLADE", "ASTRAEA", "HYPERION", "SCYLLA", "VALKYRIE" -> witherImpact(item) ? 10 : 0;
            case "SINSEEKER_SCYTHE" -> 4 + tuned;
            case "ASPECT_OF_THE_LEECH_1" -> 3;
            case "ASPECT_OF_THE_LEECH_2" -> 4;
            case "ASPECT_OF_THE_LEECH_3" -> 5;
            default -> 0;
        };
    }

    /** The block a short teleport ends on, faint, as it follows the crosshair all the time. */
    private void hop() {
        var next = blocks.landing(hop).orElse(null);
        if (status != null) clear();
        if (Objects.equals(next, floor)) return;
        floor = next;
        mark.visibleTarget(null); // Not in the colour of the last Etherwarp.
        mark.set(next == null ? List.of()
                : List.of(new Shape.Outline(Box.block((int) next.x(), (int) next.y(), (int) next.z()), 0x9974b9ff,
                        false, false)));
    }

    private void clear() {
        if (floor != null) mark.set(List.of());
        floor = null;
        if (status != null) {
            state.clear();
            metres.clear();
            mark.set(List.of());
        }
        status = null;
        last = null;
    }

    private void tick() {
        var hit = ether ? blocks.etherwarp(range).orElse(null) : null;
        if (hit == null || !conduit && !hit.sneaking()) {
            if (hop > 0) hop();
            else clear();
            return;
        }
        String next = switch (hit.outcome()) {
            case TOO_FAR -> "Too far";
            case NO_ROOM -> "No room";
            case LANDS -> cost > 0 && values.get(SkyblockValues.MANA).orElse(cost) < cost ? "Mana" : "Ready";
            case UNKNOWN -> null;
        };
        if (next == null) {
            clear();
            return;
        }
        floor = null;
        if (next.equals(status) && hit.equals(last)) return;
        last = hit;
        status = next;
        state.set(next);
        if (hit.distance() > 0) metres.set(hit.distance());
        else metres.clear();
        boolean ready = next.equals("Ready");
        if (hit.outline() == null || !ready && !settings.get(FAILS)) {
            mark.set(List.of());
            return;
        }
        mark.visibleTarget(ready ? Tone.ACCENT : Tone.WARNING);
        int color = ready ? 0xff74b9ff : 0xffffb454;
        var box = new Shape.Outline(hit.outline(), color, false, false);
        mark.set(settings.get(LABEL)
                ? List.of(box, new Shape.Label(hit.labelAnchor(), next.equals("Mana") ? "Not enough mana" : next, color, false, settings.get(DISTANCE)))
                : List.of(box));
    }
}
