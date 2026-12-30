package io.github.maltenn.skyblockultimate.core.ui;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Both ways to show off a drop, at every age, in every look, with short and very long names. */
class RevealTest {
    private static final float W = Element.Reveal.WIDTH;
    private static final float H = Element.Reveal.HEIGHT;
    private static final FixedWidthMeasurer MEASURE = new FixedWidthMeasurer(5, 9);
    private static final List<Theme> LOOKS = List.of(Themes.blocky(Themes.MODERN), Themes.blocky(Themes.LITE), Themes.VANILLA);
    private static final long STAY = 6000;
    private static final String LONG = "Hyperion of the Extremely Withered Fragged Wise Dragon ✪✪✪✪✪ ×1,234";

    /** Follows clips and scales, so that it knows where each call ends up on the screen. */
    private static final class Eye implements Painter {
        private final ArrayDeque<float[]> transforms = new ArrayDeque<>(List.of(new float[] {0, 0, 1}));
        private final ArrayDeque<float[]> clips = new ArrayDeque<>();
        /** Everything drawn outside of the box and not cut by a clip. */
        private final List<String> outside = new ArrayList<>();
        private final List<String> layers = new ArrayList<>();
        private float[] item;
        private float[] itemClip;
        private int itemLayer = -1;
        private int layer;
        private final List<float[]> texts = new ArrayList<>();
        private int calls;

        private float[] at(float x, float y, float w, float h) {
            float[] t = transforms.peek();
            return new float[] {t[0] + x * t[2], t[1] + y * t[2], t[0] + (x + w) * t[2], t[1] + (y + h) * t[2]};
        }

        private float[] cut(float[] r) {
            float[] out = r.clone();
            for (float[] c : clips) {
                out[0] = Math.max(out[0], c[0]);
                out[1] = Math.max(out[1], c[1]);
                out[2] = Math.min(out[2], c[2]);
                out[3] = Math.min(out[3], c[3]);
            }
            return out;
        }

        private void drawn(String what, float[] r) {
            calls++;
            float[] c = cut(r);
            if (c[2] > c[0] && c[3] > c[1] && (c[0] < -0.01f || c[1] < -0.01f || c[2] > W + 0.01f || c[3] > H + 0.01f)) {
                outside.add(what + " " + java.util.Arrays.toString(c));
            }
        }

        @Override
        public void fillRect(float x, float y, float w, float h, float radius, int argb) {
            drawn("fill", at(x, y, w, h));
        }

        @Override
        public void strokeRect(float x, float y, float w, float h, float line, float radius, int argb) {
            drawn("stroke", at(x, y, w, h));
        }

        @Override
        public void text(String text, float x, float y, TextStyle style, int argb, TextShadow shadow) {
            float[] r = at(x, y, MEASURE.width(text, style), style.size());
            drawn("text", r);
            texts.add(r);
        }

        @Override
        public void item(String id, float x, float y, float size) {
            item = at(x, y, size, size);
            itemClip = cut(item);
            itemLayer = layer;
            drawn("item", item);
        }

        @Override
        public int[][] fragments(String id) {
            return Fragments.stone(0xFF3090B0, 0xFFFFFF, 0);
        }

        @Override
        public void layer() {
            layer++;
        }

        @Override
        public void pushClip(float x, float y, float w, float h) {
            clips.push(at(x, y, w, h));
        }

        @Override
        public void popClip() {
            clips.pop();
        }

        @Override
        public void pushTransform(float tx, float ty, float scale) {
            float[] t = transforms.peek();
            transforms.push(new float[] {t[0] + tx * t[2], t[1] + ty * t[2], t[2] * scale});
        }

        @Override
        public void popTransform() {
            transforms.pop();
        }
    }

    private static RevealPlan plan(Element.Reveal.Scene scene, String title, Theme theme) {
        return RevealPlan.of(new Element.Reveal(scene, "WARDEN_HEART", title, "Revenant Horror 7/12 · 1,532 kills", 0xFFAA00, STAY),
                theme, MEASURE, false);
    }

    /** The same with the row of its collection: nine slots, its own the {@code at}-th. */
    private static RevealPlan row(Element.Reveal.Scene scene, int at, long millis) {
        var slots = java.util.stream.IntStream.range(0, 9).mapToObj(i -> new Element.Reveal.Slot(i == at ? "WARDEN_HEART" : "ITEM_" + i, i < 6))
                .toList();
        return RevealPlan.of(new Element.Reveal(scene, "WARDEN_HEART", LONG, "Revenant Horror 7/12 · 1,532 kills", 0xFFAA00, millis,
                slots, at), LOOKS.getFirst(), MEASURE, false);
    }

    @Test
    void bothEndWithTheItemInItsOwnSlot() {
        for (var scene : Element.Reveal.Scene.values()) {
            for (int at : new int[] {0, 4, 8}) {
                var plan = row(scene, at, 6000);
                double slots = Reveal.slotsAt(plan);
                assertTrue(slots > 2500 && slots < 5000, scene + " " + slots);
                for (double age = 0; age < 6100; age += 17) {
                    assertEquals(List.of(), look(plan, age).outside, scene + " slot " + at + " at " + age);
                }
                float[] before = look(plan, slots - 1).item;
                assertEquals(32, before[2] - before[0], 0.01f);
                float[] in = look(plan, slots + 1000).item;
                assertEquals(16, in[2] - in[0], 0.01f, "as large as its slot");
                assertEquals(W / 2 + (at - 4) * 20, (in[0] + in[2]) / 2, 0.6f, scene + " slot " + at);
                assertEquals(Reveal.ROW + 9, (in[1] + in[3]) / 2, 0.01f);
                for (float[] text : look(plan, slots + 1000).texts) {
                    assertTrue(text[3] <= Reveal.ROW + 1, "the words stand over the row");
                }
            }
        }
        assertEquals(Double.MAX_VALUE, Reveal.slotsAt(row(Element.Reveal.Scene.DOOR, 1, 2000)), "no time for it");
        assertEquals(Double.MAX_VALUE, Reveal.slotsAt(row(Element.Reveal.Scene.DOOR, 1, 0)), "the example stands");
    }

    private static Eye look(RevealPlan plan, double at) {
        Eye eye = new Eye();
        Reveal.paint(eye, plan, 0, 0, at);
        assertEquals(1, eye.transforms.size());
        assertTrue(eye.clips.isEmpty());
        return eye;
    }

    @Test
    void nothingLeavesItsBoxAtAnyAge() {
        for (Theme theme : LOOKS) {
            for (var scene : Element.Reveal.Scene.values()) {
                for (String title : List.of("Bow", "Warden Heart", LONG, "")) {
                    var plan = plan(scene, title, theme);
                    for (double at = 0; at < STAY + 600; at += 23) {
                        assertEquals(List.of(), look(plan, at).outside, scene + " " + title + " at " + at);
                    }
                    assertEquals(List.of(), look(plan, Landing.DONE).outside);
                }
            }
        }
    }

    @Test
    void theItemOnlyShowsInTheGapAndUnderTheStone() {
        var plan = plan(Element.Reveal.Scene.DOOR, "Warden Heart", LOOKS.getFirst());
        for (double at = 0; at < STAY + 600; at += 11) {
            Eye eye = look(plan, at);
            float gap = eye.item == null ? 0 : eye.itemClip[2] - eye.itemClip[0];
            if (at < Reveal.SLIDE_AT - 200 || at > STAY - 240) {
                assertNull(eye.item, "shut at " + at);
            } else if (at > Reveal.OPEN_AT + 200 && at < Reveal.shutsAt(STAY)) {
                assertEquals(32, gap, 0.01f, "all of it at " + at);
            }
            if (eye.item != null) {
                assertTrue(eye.layer > eye.itemLayer, "the stone is drawn over it");
            }
        }
    }

    @Test
    void theDoorOpensOnceStandsAndShutsBeforeTheCardGoes() {
        float last = 0;
        for (double at = 0; at < Reveal.OPEN_AT; at += 10) {
            float open = Reveal.open(at, STAY);
            assertTrue(open >= last, "at " + at);
            last = open;
        }
        assertEquals(1, Reveal.open(Reveal.OPEN_AT, STAY));
        assertEquals(1, Reveal.open(Reveal.shutsAt(STAY), STAY));
        assertEquals(0, Reveal.open(STAY - 200, STAY));
        assertEquals(0, Reveal.open(STAY + 5000, STAY));
        assertTrue(Reveal.shutsAt(2000) > Reveal.OPEN_AT, "also with the shortest stay it opens first");
        assertEquals(1, Reveal.open(1e9, 0), "the example in the editor stays open");
    }

    @Test
    void wordsFitAndLongNamesEndInDots() {
        for (Theme theme : LOOKS) {
            for (var scene : Element.Reveal.Scene.values()) {
                var plan = plan(scene, LONG, theme);
                assertTrue(plan.title().endsWith("…"), plan.title());
                assertTrue(plan(scene, "Bow", theme).titleStyle().size() > plan.titleStyle().size() || scene == Element.Reveal.Scene.DOOR);
                Eye eye = look(plan, Landing.DONE);
                assertEquals(2, eye.texts.size());
                float left = scene == Element.Reveal.Scene.DOOR ? 8 + Reveal.REST : 0;
                for (float[] text : eye.texts) {
                    assertTrue(text[0] >= left && text[2] <= W - left, "not behind the stone");
                }
                assertTrue(eye.texts.get(0)[1] >= eye.item[3] - 2, "under the item");
            }
        }
    }

    @Test
    void everyWayItCanComeStaysInTheBox() {
        try {
            for (String style : List.of("chips", "blocks", "clean")) {
                System.setProperty("sbu.dropStyle", style);
                for (var scene : Element.Reveal.Scene.values()) {
                    var plan = row(scene, 4, 6000);
                    for (double at = 0; at < 6100; at += 17) {
                        Eye eye = look(plan, at);
                        assertEquals(List.of(), eye.outside, style + " " + scene + " at " + at);
                        assertTrue(eye.calls < 1300, style + " " + scene + " at " + at + ": " + eye.calls);
                    }
                }
            }
        } finally {
            System.clearProperty("sbu.dropStyle");
        }
    }

    @Test
    void itStaysCheap() {
        for (var scene : Element.Reveal.Scene.values()) {
            var plan = plan(scene, "Warden Heart", LOOKS.getFirst());
            for (double at = 0; at < STAY; at += 50) {
                assertTrue(look(plan, at).calls < 1300, scene + " at " + at + ": " + look(plan, at).calls);
            }
        }
    }
}
