package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class DojoGuideTest {
    private static final Vec3 ZERO = new Vec3(0, 0, 0);

    private Mob mob(int id, String line, int x) {
        return new Mob(id, "", OptionalInt.empty(), OptionalLong.empty(), OptionalLong.empty(), false,
                Optional.empty(), false, List.of(line), ZERO.add(x, 0, 0), Optional.empty());
    }

    @Test void forceAndDiscipline() {
        var force = new ForceGuide();
        var marks = force.shapes(List.of(mob(1, "-10 pts", 0)), 0, 101);
        assertFalse(((Shape.Outline) marks.getFirst()).throughWalls());
        assertEquals(2, marks.size());
        var moved = force.shapes(List.of(mob(1, "-10 pts", 2)), 1000, 101);
        assertEquals("10.1s", ((Shape.Label) moved.getLast()).text());
        String glyph = MobType.UNDEAD.glyphs();
        var discipline = new DisciplineGuide();
        assertEquals(1, discipline.shapes(List.of(mob(1, glyph + " Gold", 1),
                mob(2, glyph + " Wood", 2)), "GOLD_SWORD").size());
        assertEquals("Holding Gold · 1 target", discipline.line);
    }

    @Test void walls() {
        var ids = new ArrayList<>(Collections.nCopies(900, "minecraft:air"));
        for (int i = 0; i < 15; i++) if (i != 4 && i != 5) ids.set(i, "minecraft:stone");
        var marks = new StaminaGuide().shapes(new BlockArea(ZERO, 30, 1, 30, ids),
                new BlockArea(ZERO.add(0, 1, 0), 30, 1, 30, ids), ZERO);
        assertEquals(2, marks.size());
        assertEquals(4, ((Shape.Outline) marks.getFirst()).box().min().x());
    }

    @Test void wool() {
        assertEquals(5950, MasteryGuide.remaining(6550, 0, 100, 30, 60));
        var mastery = new MasteryGuide();
        mastery.update(ZERO, DojoTest.LIME, 0);
        mastery.update(ZERO.add(1, 0, 0), DojoTest.LIME, 200);
        var labels = mastery.shapes(ZERO, 6500, 100, 66, 60);
        assertTrue(((Shape.Label) labels.getFirst()).text().contains("0.0s"));
        var swift = new SwiftnessGuide();
        swift.update(ZERO, DojoTest.LIME);
        swift.update(ZERO.add(1, 0, 0), DojoTest.LIME);
        assertFalse(((Shape.Outline) swift.shapes().getFirst()).filled());
        assertTrue(((Shape.Outline) swift.shapes().getLast()).filled());
    }

    @Test void control() {
        var guide = new ControlGuide();
        var p = ZERO.add(0, 0, 5);
        var bodies = List.of(new BodySeen(1, DojoTest.TARGET, "", p, Box.around(p, .6, 2)));
        guide.shapes(bodies, ZERO, new Look(0, 0), Optional.empty());
        assertEquals("On target 100%", guide.line);
        assertEquals("On target", guide.words.getFirst().text());
        guide.shapes(bodies, ZERO, new Look(90, 0), Optional.empty());
        assertEquals("On target 50%", guide.line);
        assertTrue(guide.words.isEmpty());
    }

    @Test void flames() {
        var guide = new TenacityGuide();
        for (int i = 0; i < 3; i++) guide.accept(new ParticleSeen(DojoTest.FLAME, new Vec3(i, 4 - i, 1), i * 100));
        var mark = (Shape.Outline) guide.shapes(210, 0).getFirst();
        assertEquals(new Vec3(4, 0, 1), mark.box().min());
        assertTrue(guide.shapes(2200, 0).isEmpty());
    }
}
