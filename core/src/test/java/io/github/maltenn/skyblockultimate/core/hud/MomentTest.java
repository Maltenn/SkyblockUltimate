package io.github.maltenn.skyblockultimate.core.hud;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.hud.HudMoments.Kind;
import io.github.maltenn.skyblockultimate.api.hud.HudMoments.Moment;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.List;
import org.junit.jupiter.api.Test;

class MomentTest {
    private static final double LENGTH = LevelGrowth.of(12, 60).length();
    private final MomentStage stage = stage();

    private static MomentStage stage() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        return new MomentStage(thread);
    }

    private static Moment level(int to) {
        return new Moment(Kind.LEVEL_UP, "Farming", Integer.toString(to - 1), Integer.toString(to), to, 60);
    }

    private String after(double now, boolean open) {
        var playing = stage.playing(Kind.LEVEL_UP, now, open);
        return playing == null ? null : playing.moment().after();
    }

    @Test
    void oneAfterTheOtherAndEachKindOnItsOwn() {
        stage.show(level(12));
        stage.show(level(13));
        stage.show(new Moment(Kind.BEST_HIT, "Your best hit", "", "12.3M"));
        assertEquals("12", after(1000, true));
        assertEquals("12.3M", stage.playing(Kind.BEST_HIT, 1000, true).moment().after());
        assertEquals("12", after(1000 + LENGTH - 1, true));
        assertEquals("13", after(1000 + LENGTH, true));
        assertEquals(0, stage.playing(Kind.LEVEL_UP, 1000 + LENGTH, true).age());
        assertNull(after(1000 + LENGTH + MomentStage.length(level(13)), true));
    }

    @Test
    void behindAMenuNoneBeginsAndOldNewsIsDropped() {
        stage.show(level(12));
        assertNull(after(0, false));
        assertEquals("12", after(MomentStage.WAIT_MS, true));
        assertNull(after(MomentStage.WAIT_MS + 100, false), "a menu covers it");
        assertNull(after(MomentStage.WAIT_MS + LENGTH, true), "it ran out behind the menu");
        stage.show(level(13));
        assertNull(after(20_000, false));
        assertNull(after(20_001 + MomentStage.WAIT_MS, true));
        assertEquals(List.of(), stage.waiting());
    }

    @Test
    void aFloodKeepsTheNewest() {
        for (int i = 1; i <= 10; i++) {
            stage.show(level(i));
        }
        assertEquals(List.of("8", "9", "10"), stage.waiting().stream().map(Moment::after).toList());
    }

    @Test
    void aLevelOpensTurnsAndLeaves() {
        var growth = LevelGrowth.of(12, 60);
        var first = MomentMotion.level(0, false, growth);
        assertEquals(0, first.in());
        assertEquals(0, first.flip());
        assertTrue(first.since() < 0);
        var rest = MomentMotion.level(1500, false, growth);
        assertEquals(1, rest.alpha());
        assertEquals(1, rest.in());
        assertEquals(1, rest.flip());
        assertTrue(rest.since() > 0);
        assertEquals(0, MomentMotion.level(growth.length(), false, growth).alpha());
    }

    @Test
    void aHitSlamsThudsAndLeaves() {
        assertEquals(2.4f, MomentMotion.heavy(0, false).scale(), 0.001f);
        assertEquals(4, MomentMotion.heavy(300, false).dy());
        assertTrue(MomentMotion.heavy(300 + 88, false).dy() < 0);
        assertEquals(new MomentMotion.Heavy(1, 1, 0, -1, 1), MomentMotion.heavy(1500, false));
        assertEquals(0, MomentMotion.heavy(MomentMotion.LENGTH_MS, false).alpha());
    }

    @Test
    void withReduceMotionBothStandStill() {
        var growth = LevelGrowth.of(12, 60);
        for (double age = 0; age < MomentMotion.LENGTH_MS; age += 50) {
            var level = MomentMotion.level(age, true, growth);
            assertEquals(MomentMotion.level(0, true, growth), level);
            assertTrue(level.alpha() == 1 && level.in() == 1 && level.flip() == 1 && level.count() == 1);
            assertEquals(MomentMotion.heavy(1500, false), MomentMotion.heavy(age, true));
        }
    }

    @Test
    void theyStayOffTheCrosshairOnEveryWindow() {
        for (int[] size : new int[][] {{427, 240}, {320, 240}, {640, 360}, {960, 540}, {1920, 1080}}) {
            int w = size[0];
            int h = size[1];
            Rect middle = new Rect(w / 2f - 12, h / 2f - 12, 24, 24);
            for (float ceiling : new float[] {h - 75, h - 95}) {
                var place = MomentPlace.level(w, h, ceiling, null, 60, 30);
                Rect box = new Rect(place.centerX() - 30 * place.scale(), place.bottom() - 30 * place.scale(),
                        60 * place.scale(), 30 * place.scale());
                assertFalse(box.intersects(middle), w + "x" + h + " " + box);
                assertTrue(box.bottom() + (place.label() ? MomentPlace.LABEL : 0) <= ceiling);
            }
            for (float number : new float[] {30, 90, 160}) {
                float left = MomentPlace.hitLeft(w, number);
                assertTrue(left >= w / 2f + MomentPlace.CLEAR);
                assertTrue(left + number * MomentPlace.hitScale(w, number) <= w - 6 + 0.01f);
            }
        }
    }

    @Test
    void aMovedBarTakesTheLevelAlong() {
        var top = MomentPlace.level(960, 540, 465, new Rect(40, 12, 182, 5), 60, 30);
        assertEquals(131, top.centerX());
        assertEquals(53, top.bottom());
        var inTheMiddle = MomentPlace.level(960, 540, 465, new Rect(389, 310, 182, 5), 60, 30);
        assertEquals(480, inTheMiddle.centerX());
        assertEquals(465 - MomentPlace.LABEL, inTheMiddle.bottom(), "never over the crosshair");
    }

    @Test
    void aBoxThatLandsLargeStaysOffTheCrosshair() {
        // 1920 x 1080 at GUI scale 4, with the box as large as it comes in.
        var place = MomentPlace.level(480, 270, 195, null, 62, 54);
        assertTrue(place.label(), "the words of the highest level have room");
        float size = 54 * place.scale() * 1.8f;
        float middle = place.bottom() - 27 * place.scale();
        Rect room = MomentPlace.around(480, 270, new Rect(200, middle - 27 * place.scale(), 80, 54 * place.scale()));
        float top = middle + MomentPlace.shift(middle, size, room.y(), room.bottom()) - size / 2;
        assertTrue(top >= 135 + MomentPlace.CLEAR - 0.01f, "top " + top);
        assertEquals(0, MomentPlace.shift(200, 50, 151, 270), "it stays where it has room");
    }
}
