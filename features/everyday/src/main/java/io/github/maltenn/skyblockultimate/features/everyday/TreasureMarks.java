package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.EncasedItem;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Boxes around the ice whose treasure the player can see. One still hidden is never marked or counted: every read
 * checks the sight again. The boxes are drawn over the ice, which would otherwise cover its own mark.
 */
final class TreasureMarks {
    static final Setting<Boolean> HIGHLIGHT = Setting.toggle("everyday.frozen_treasure.highlight", true);
    static final Setting<String> COLOR = Setting.text("everyday.frozen_treasure.highlight_color", "CC7AA2F7");
    static final ValueKey<Long> IN_SIGHT = ValueKey.of("frozen_treasure.in_sight", Long.class);
    static final int RARE = 0xFFFFC857;
    /** Packed ice too: chipped open it can show what is inside. */
    static final Set<String> ICE = Set.of("minecraft:ice", "minecraft:packed_ice");

    private final Settings settings;
    private final Mobs mobs;
    private final WorldShapes.Handle shapes;
    private final ValuePublisher<Long> inSight;
    private final Predicate<String> rare;
    private List<Subscription> reading = List.of();
    private List<EncasedItem> marked = List.of();

    TreasureMarks(FeatureContext context, Predicate<String> rare) {
        this.rare = rare;
        settings = context.service(Settings.class);
        mobs = context.service(Mobs.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.category(MarkerLook.HELPERS);
        inSight = context.own(context.service(Values.class).publish(IN_SIGHT));
        context.own(() -> watch(false));
        context.on(MobsUpdated.class, ignored -> {
            if (!reading.isEmpty()) update(mobs.encasedItems());
        });
        context.own(settings.onChange(COLOR, ignored -> draw()));
    }

    /** Entities are read only in the cave. */
    void watch(boolean cave) {
        boolean wanted = cave && settings.get(HIGHLIGHT);
        if (wanted != reading.isEmpty()) return;
        if (wanted) {
            reading = List.of(mobs.watchEncased(ICE), mobs.need());
        } else {
            var open = reading;
            reading = List.of();
            open.forEach(Subscription::close);
            update(List.of());
        }
    }

    private void update(List<EncasedItem> seen) {
        var next = new ArrayList<EncasedItem>(seen.size());
        for (var item : seen) {
            if (!FrozenTreasurePatterns.PORTRAIT.compiled().matcher(item.name()).matches()) next.add(item);
        }
        if (next.equals(marked)) return;
        marked = List.copyOf(next);
        if (marked.isEmpty()) inSight.clear();
        else inSight.set((long) marked.size());
        draw();
    }

    void draw() {
        int color = color(settings.get(COLOR));
        var marks = new ArrayList<Shape>(marked.size());
        for (var item : marked) {
            var corner = item.corner();
            boolean special = rare.test(item.name());
            marks.add(new Shape.Outline(Box.block((int) corner.x(), (int) corner.y(), (int) corner.z()).grow(.003),
                    special ? RARE : color, true, true));
            if (special) marks.add(new Shape.Label(corner.add(.5, 1.4, .5), item.name(), RARE, true, false));
        }
        shapes.set(marks);
    }

    static int color(String text) {
        String hex = text.strip();
        if (hex.startsWith("#")) hex = hex.substring(1);
        if (!hex.matches("[0-9a-fA-F]{6}([0-9a-fA-F]{2})?")) hex = COLOR.defaultValue();
        return Integer.parseUnsignedInt(hex.length() == 6 ? "FF" + hex : hex, 16);
    }
}
