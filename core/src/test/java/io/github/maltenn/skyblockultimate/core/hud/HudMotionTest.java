package io.github.maltenn.skyblockultimate.core.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.BoxStyle;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Insets;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.ListChange;
import io.github.maltenn.skyblockultimate.core.ui.RecordingPainter;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.anim.Motion;
import io.github.maltenn.skyblockultimate.core.ui.anim.MotionStyle;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** How cards come, go, grow and change, frame by frame on a held clock. */
class HudMotionTest {
    private static final Id CARD = Id.of("test.card");
    private static final int FRAME = 10;

    private final AnimationClock clock = new AnimationClock();
    private final HudSpace space = new HudSpace(400, 300, 2, 1);
    private final List<String> errors = new ArrayList<>();
    private HudRuntime hud;
    private Element content = Element.EMPTY;

    @BeforeEach
    void setUp() {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        hud = new HudRuntime(new ValueRegistry(thread), new HudLayout(), new FixedWidthMeasurer(), Themes.MODERN,
                (owner, during, error) -> errors.add(owner + " " + during + ": " + error), thread, clock);
    }

    private void add(Anchor anchor) {
        hud.add(HudWidget.builder(CARD.value()).show(Show.ALWAYS).rows(2)
                .placement(Placement.screen(anchor, 0, 0)).content(v -> content).build());
    }

    private void say(Element next) {
        content = next;
        hud.invalidate(CARD);
    }

    private static Element card(String... values) {
        List<Element> rows = new ArrayList<>();
        for (String value : values) {
            rows.add(Ui.line(value));
        }
        return Ui.card(rows.getFirst(), rows.subList(1, rows.size()));
    }

    private List<String> frame() {
        RecordingPainter painter = new RecordingPainter();
        hud.frame(painter, space, Map.of(), null);
        assertEquals(List.of(), errors);
        return painter.calls;
    }

    private void rest() {
        for (int i = 0; i < 100; i++) {
            clock.advanceMillis(50);
            frame();
        }
        assertFalse(hud.animating());
    }

    /** Where the card's own transform puts it. */
    private static float[] at(List<String> calls) {
        String[] xy = calls.stream().filter(c -> c.startsWith("transform")).findFirst().orElseThrow().split(" ")[1].split(",");
        return new float[] {Float.parseFloat(xy[0]), Float.parseFloat(xy[1])};
    }

    private static String text(List<String> calls, String text) {
        return calls.stream().filter(c -> c.startsWith("text " + text)).findFirst().orElseThrow(() -> new AssertionError(text + " in " + calls));
    }

    private static float textY(List<String> calls, String text) {
        String[] parts = text(calls, text).split(" ");
        return Float.parseFloat(parts[parts.length - 2].split(",")[1]);
    }

    @Test
    void aCardComesInFromItsSideAndSettlesWithoutGoingBack() {
        for (Anchor anchor : List.of(Anchor.TOP_LEFT, Anchor.TOP_RIGHT)) {
            setUp();
            content = card("One");
            add(anchor);
            frame();
            clock.advanceMillis(FRAME);
            boolean left = anchor == Anchor.TOP_LEFT;
            float first = at(frame())[0];
            float last = first;
            for (int ms = 0; ms < 300; ms += FRAME) {
                clock.advanceMillis(FRAME);
                float x = at(frame())[0];
                assertTrue(left ? x >= last : x <= last, anchor + ": " + last + " then " + x);
                last = x;
            }
            float travel = Math.abs(last - first);
            assertTrue(travel > 4 && travel <= Motion.SLIDE_CARD, anchor + " travelled " + travel);
            assertEquals(hud.drawnRects().get(CARD).x(), last, 0.001f);
            assertFalse(hud.animating());
        }
    }

    @ParameterizedTest
    @EnumSource(MotionStyle.class)
    void inEveryStyleACardComesRestsAtItsPlaceAndLeaves(MotionStyle style) {
        clock.setStyle(style);
        content = card("One");
        add(Anchor.TOP_LEFT);
        List<List<String>> seen = new ArrayList<>();
        frame();
        for (int ms = 0; ms < 360; ms += FRAME) {
            clock.advanceMillis(FRAME);
            seen.add(frame());
        }
        assertFalse(hud.animating());
        float[] rest = at(seen.getLast());
        assertEquals(hud.drawnRects().get(CARD).x(), rest[0], 0.001f);
        assertEquals(hud.drawnRects().get(CARD).y(), rest[1], 0.001f);
        assertTrue(seen.stream().distinct().count() > 6, "it can be seen moving");
        float past = 0;
        for (List<String> calls : seen) {
            float[] at = at(calls);
            assertTrue(Math.abs(at[0] - rest[0]) + Math.abs(at[1] - rest[1]) <= 27);
            past = Math.max(past, at[0] - rest[0]);
        }
        assertEquals(style == MotionStyle.SPRING, past > 1, "only a spring swings past its place: " + past);
        say(Element.EMPTY);
        for (int ms = 0; ms < 800; ms += FRAME) {
            clock.advanceMillis(FRAME);
            frame();
        }
        assertTrue(frame().isEmpty(), "gone");
    }

    @Test
    void aCardInTheMiddleRisesInstead() {
        content = card("One");
        add(Anchor.CENTER);
        frame();
        clock.advanceMillis(FRAME);
        float[] first = at(frame());
        rest();
        float[] last = at(frame());
        assertEquals(last[0], first[0]);
        assertTrue(first[1] > last[1]);
    }

    @Test
    void aLineMoreUnrollsAndALineLessCloses() {
        content = card("One");
        add(Anchor.TOP_LEFT);
        rest();
        float small = hud.drawnRects().get(CARD).height();
        say(card("One", "Two"));
        float last = clipHeight(frame());
        assertEquals(small + 2, last, 0.6f, "starts at the size it had, with its outline");
        float full = hud.drawnRects().get(CARD).height();
        assertTrue(full > small);
        for (int ms = 0; ms < 150; ms += FRAME) {
            clock.advanceMillis(FRAME);
            float now = clipHeight(frame());
            assertTrue(now >= last && now <= full + 2, last + " then " + now);
            last = now;
        }
        rest();
        assertTrue(frame().stream().noneMatch(c -> c.startsWith("clip")), "nothing is cut at rest");
        say(card("One"));
        assertEquals(full + 2, clipHeight(frame()), 0.6f);
        clock.advanceMillis(60);
        assertTrue(clipHeight(frame()) < full + 2);
        rest();
        assertEquals(small, hud.drawnRects().get(CARD).height());
    }

    private static float clipHeight(List<String> calls) {
        String clip = calls.stream().filter(c -> c.startsWith("clip")).findFirst().orElseThrow();
        return Float.parseFloat(clip.substring(clip.indexOf('x') + 1));
    }

    @Test
    void aNewValueRisesAndACountdownStaysStill() {
        content = card("Kills 1");
        add(Anchor.TOP_LEFT);
        rest();
        float home = textY(frame(), "Kills 1");
        say(card("Kills 2"));
        assertEquals(home + Motion.RISE, textY(frame(), "Kills 2"), 0.001f, "the true number from the first frame");
        clock.advanceMillis(80);
        float later = textY(frame(), "Kills 2");
        assertTrue(later > home && later < home + Motion.RISE);
        rest();
        assertEquals(home, textY(frame(), "Kills 2"), 0.001f);
        say(card("Kills 3"));
        frame();
        for (int i = 4; i < 9; i++) {
            for (int ms = 0; ms < 1000; ms += 100) {
                clock.advanceMillis(100);
                frame();
            }
            say(card("Kills " + i));
            assertEquals(home, textY(frame(), "Kills " + i), 0.001f, "changes every second: it only changes");
        }
        assertTrue(ListChange.CALM_MS > 2000);
    }

    @Test
    void aMeterEasesFromWhatIsShown() {
        content = Ui.card(Ui.line("Fuel"), Ui.meter(0.2f, Tone.SUCCESS));
        add(Anchor.TOP_LEFT);
        rest();
        float before = meter(frame());
        say(Ui.card(Ui.line("Fuel"), Ui.meter(0.8f, Tone.SUCCESS)));
        assertEquals(before, meter(frame()), 0.01f);
        clock.advanceMillis(60);
        float half = meter(frame());
        assertTrue(half > before);
        say(Ui.card(Ui.line("Fuel"), Ui.meter(0.1f, Tone.SUCCESS)));
        assertEquals(half, meter(frame()), 0.01f, "turned around where it was");
        clock.advanceMillis(60);
        assertTrue(meter(frame()) < half);
        rest();
        assertTrue(meter(frame()) < before);
    }

    private static float meter(List<String> calls) {
        String color = String.format(java.util.Locale.ROOT, "#%08X", Themes.MODERN.color(Tone.SUCCESS.color()));
        String fill = calls.stream().filter(c -> c.startsWith("fill") && c.endsWith(color)).findFirst()
                .orElseThrow(() -> new AssertionError(color + " in " + calls));
        String size = fill.split(" ")[2];
        return Float.parseFloat(size.substring(0, size.indexOf('x')));
    }

    @Test
    void withReducedMotionEverythingIsThereAtOnce() {
        clock.setReducedMotion(true);
        content = card("One");
        add(Anchor.TOP_RIGHT);
        frame();
        assertEquals(hud.drawnRects().get(CARD).x(), at(frame())[0], 0.001f);
        float home = textY(frame(), "One");
        clock.advanceMillis(100);
        say(card("Two", "Three"));
        List<String> calls = frame();
        assertTrue(calls.stream().noneMatch(c -> c.startsWith("clip")));
        assertEquals(home, textY(calls, "Two"), 0.001f);
        assertFalse(hud.animating());
    }

    private static Element slot(String item) {
        return new Element.Box(Element.ItemIcon.landing(item, 16, 0xFFAA00), BoxStyle.NONE.withPadding(Insets.all(1)));
    }

    private static float itemY(List<String> calls) {
        String call = calls.stream().filter(c -> c.startsWith("item ")).findFirst().orElse("item none 0,-999");
        return Float.parseFloat(call.split(" ")[2].split(",")[1]);
    }

    @Test
    void aNewItemFallsIntoItsSlotOnce() {
        content = slot("SCYTHE_BLADE");
        add(Anchor.TOP_CENTER);
        frame();
        float last = -999;
        float highest = 0;
        for (int ms = 0; ms < 700; ms += FRAME) {
            clock.advanceMillis(FRAME);
            float y = itemY(frame());
            assertTrue(y >= last, last + " then " + y);
            highest = y > -999 ? Math.min(highest, y) : highest;
            last = y;
        }
        assertTrue(highest < -20, "it came from above: " + highest);
        assertEquals(1, last);
        assertTrue(hud.animating(), "its bits still fly");
        rest();
        List<String> still = frame();
        hud.invalidate(CARD);
        assertEquals(still, frame(), "a value that changes does not drop it again");
        say(slot("WARDEN_HEART"));
        assertEquals(-999, itemY(frame()), "the next one falls too");
    }

    private static Element door(String item, long millis) {
        return new Element.Reveal(Element.Reveal.Scene.DOOR, item, "Name of " + item, "Somewhere 1/9", 0xFFAA00, millis);
    }

    private boolean itemSeen() {
        return frame().stream().anyMatch(c -> c.startsWith("item "));
    }

    private void wait(int ms) {
        for (int t = 0; t < ms; t += 50) {
            clock.advanceMillis(50);
            frame();
        }
    }

    @Test
    void aDoorOpensShutsAndOpensAgainForTheNextDrop() {
        content = door("SCYTHE_BLADE", 6000);
        add(Anchor.TOP_CENTER);
        assertFalse(itemSeen(), "shut");
        wait(2000);
        assertTrue(itemSeen(), "open");
        assertTrue(hud.animating());
        hud.invalidate(CARD);
        assertTrue(itemSeen(), "a value that changes does not shut it");
        wait(4000);
        assertFalse(itemSeen(), "shut at the end");
        assertFalse(hud.animating());
        say(door("WARDEN_HEART", 6000));
        assertFalse(itemSeen(), "the next one starts shut");
        wait(2000);
        assertTrue(itemSeen());
        // Goes while open: it fades as it is, and does not begin again.
        say(Element.EMPTY);
        frame();
        wait(50);
        wait(1000);
        say(door("WARDEN_HEART", 6000));
        wait(300);
        assertFalse(itemSeen(), "the same again after a pause plays again");
        clock.setReducedMotion(true);
        wait(300);
        assertTrue(itemSeen(), "standing still it is open");
    }

    @Test
    void withReducedMotionTheItemLiesInItsSlot() {
        clock.setReducedMotion(true);
        content = slot("SCYTHE_BLADE");
        add(Anchor.TOP_CENTER);
        frame();
        assertEquals(1, itemY(frame()));
        assertFalse(hud.animating());
    }

    @Test
    void aSeasonDressesCardsAndTakesNoRoom() {
        content = card("One");
        add(Anchor.TOP_LEFT);
        rest();
        List<String> plain = frame();
        var place = hud.drawnRects();
        hud.setSeason(Season.CHRISTMAS);
        List<String> dressed = frame();
        assertEquals(plain, dressed.subList(0, plain.size()), "the card itself stays");
        assertTrue(dressed.size() > plain.size() + 20);
        assertEquals(place, hud.drawnRects());
        hud.setSeason(null);
        assertEquals(plain, frame());
    }
}
