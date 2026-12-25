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
import io.github.maltenn.skyblockultimate.api.world.EtherwarpHit;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.util.List;
import java.util.Optional;

@RegisterFeature(id = "combat.etherwarp")
public final class Etherwarp implements Feature {
    public static final Setting<Boolean> LABEL = Setting.toggle("combat.etherwarp.label", true);
    public static final Setting<Boolean> FAILS = Setting.toggle("combat.etherwarp.show_fails", true);
    public static final Setting<Boolean> DISTANCE = Setting.toggle("combat.etherwarp.distance", false);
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
        for (var option : List.of(LABEL, FAILS, DISTANCE)) {
            context.own(settings.onChange(option, ignored -> last = null));
        }
        context.own(values.observe(SkyblockValues.HELD_ITEM, this::equip));
        equip(values.get(SkyblockValues.HELD_ITEM));
    }

    private void equip(Optional<SkyblockItem> held) {
        var item = held.orElse(null);
        if (item == null || !capable(item)) {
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

    private void clear() {
        if (status != null) {
            state.clear();
            metres.clear();
            mark.set(List.of());
        }
        status = null;
        last = null;
    }

    private void tick() {
        var hit = blocks.etherwarp(range).orElse(null);
        if (hit == null || !conduit && !hit.sneaking()) {
            clear();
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
