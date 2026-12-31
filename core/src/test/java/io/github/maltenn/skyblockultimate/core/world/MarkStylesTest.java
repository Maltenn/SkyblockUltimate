package io.github.maltenn.skyblockultimate.core.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.MarkStyle;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The player picks how a thing is marked, the feature always hands over all of it. */
class MarkStylesTest {
    private static final Vec3 AT = new Vec3(0.5, 1.5, 0.5);
    private static final Shape BEAM = new Shape.Beam(AT, -1);

    private static Shape outline(boolean walls) {
        return new Shape.Outline(Box.block(0, 0, 0), -1, false, walls);
    }

    private static Shape name(boolean walls) {
        return new Shape.Label(AT, "Gem vein", -1, walls, true);
    }

    @Test
    void eachStyleLeavesOutWhatWasNotChosen() {
        var all = List.of(outline(true), name(true), BEAM);
        assertEquals(List.of(outline(false), BEAM), MarkStyles.apply(all, MarkStyle.OUTLINE));
        assertEquals(List.of(outline(true), BEAM), MarkStyles.apply(all, MarkStyle.WALLS));
        assertEquals(List.of(outline(false), name(false), BEAM), MarkStyles.apply(all, MarkStyle.NAME));
        assertEquals(all, MarkStyles.apply(all, MarkStyle.BOTH));
        // What its feature keeps behind walls stays there.
        assertEquals(List.of(outline(false), name(false)), MarkStyles.apply(List.of(outline(false), name(false)), MarkStyle.BOTH));
    }

    @Test
    void aMarkFollowsItsSettingAtOnce() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var settings = new SettingsStore(thread);
        var registry = new WorldShapeRegistry(thread, settings);
        var mark = MarkStyle.place("test.gems.mark", MarkStyle.OUTLINE);
        var group = registry.forFeature(Id.of("test.gems")).add(List.of(outline(true), name(true)));
        assertEquals(List.of(outline(true), name(true)), registry.shapes());
        group.style(mark);
        assertEquals(List.of(outline(false)), registry.shapes());
        settings.set(mark, MarkStyle.BOTH);
        assertEquals(List.of(outline(true), name(true)), registry.shapes());
        settings.set(mark, MarkStyle.WALLS);
        group.set(List.of(name(true), outline(true)));
        assertEquals(List.of(outline(true)), registry.shapes());
        group.close();
        settings.set(mark, MarkStyle.BOTH);
        assertEquals(List.of(), registry.shapes());
        assertThrows(IllegalArgumentException.class, () -> registry.add(List.of()).style(Setting.choice("test.other", "a", "a", "b")));
    }

    @Test
    void aHiddenFeatureDrawsNoMarks() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var registry = new WorldShapeRegistry(thread);
        registry.forFeature(Id.of("test.gems")).add(List.of(outline(true)));
        registry.forFeature(Id.of("test.trees")).add(List.of(BEAM));
        registry.setShown(id -> !id.value().equals("test.gems"));
        assertEquals(List.of(BEAM), registry.shapes());
    }
}
