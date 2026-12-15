package io.github.maltenn.skyblockultimate.core.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.RecordingPainter;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class HudRuntimeTest {
    private static final ValueKey<Long> PURSE = ValueKey.of("skyblock.purse", Long.class);
    private static final ValueKey<Long> BITS = ValueKey.of("skyblock.bits", Long.class);

    private ValueRegistry values;
    private HudLayout layout;
    private HudRuntime hud;
    private final List<String> errors = new ArrayList<>();
    private final HudSpace space = new HudSpace(400, 300, 2, 1);

    @BeforeEach
    void setUp() {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        values = new ValueRegistry(thread);
        layout = new HudLayout();
        hud = new HudRuntime(values, layout, new FixedWidthMeasurer(), Themes.VANILLA,
                (owner, during, error) -> errors.add(owner + ": " + error.getMessage()), thread);
    }

    private static HudWidget purseWidget() {
        return HudWidget.builder("test.purse")
                .placement(Placement.screen(Anchor.TOP_RIGHT, -2, 2))
                .content(v -> v.get(PURSE).<Element>map(p -> Element.text("Purse " + p)).orElse(Element.EMPTY))
                .preview(PURSE, 12_345L)
                .build();
    }

    private List<String> frame(Id context) {
        RecordingPainter painter = new RecordingPainter();
        hud.frame(painter, space, Map.of(), context);
        return painter.calls;
    }

    @Test
    void cardsInAStackShareTheWidestCardsWidth() {
        Id top = Id.of("test.top");
        hud.add(HudWidget.builder(top.value()).placement(Placement.screen(Anchor.TOP_LEFT, 8, 8))
                .content(v -> io.github.maltenn.skyblockultimate.api.ui.Ui.card(
                        io.github.maltenn.skyblockultimate.api.ui.Ui.row("a", "1")))
                .build());
        hud.add(HudWidget.builder("test.below").placement(Placement.below(top, 4))
                .content(v -> io.github.maltenn.skyblockultimate.api.ui.Ui.card(
                        io.github.maltenn.skyblockultimate.api.ui.Ui.row("A much longer label here", "1")))
                .build());
        hud.add(HudWidget.builder("test.alone").placement(Placement.screen(Anchor.TOP_RIGHT, -8, 8))
                .content(v -> io.github.maltenn.skyblockultimate.api.ui.Ui.card(
                        io.github.maltenn.skyblockultimate.api.ui.Ui.row("b", "2")))
                .build());
        List<String> widths = frame(null).stream().filter(c -> c.startsWith("fill ") && c.endsWith("#CC000000"))
                .map(c -> c.split(" ")[2].split("x")[0]).toList();
        // The stack: both cards as wide as the longer one; the card on its own keeps the 96 minimum.
        assertEquals(3, widths.size(), widths.toString());
        assertEquals(widths.get(0), widths.get(1));
        assertTrue(Float.parseFloat(widths.get(0)) > 96, widths.toString());
        assertEquals("96", widths.get(2));
    }
    @Test
    void contentIsRebuiltOnlyWhenAValueItReadChanges() {
        ValuePublisher<Long> purse = values.publish(PURSE);
        ValuePublisher<Long> bits = values.publish(BITS);
        hud.add(purseWidget());
        assertEquals(List.of(), frame(null), "nothing to show while the purse is unknown");
        purse.set(100L);
        List<String> calls = frame(null);
        assertEquals(List.of("transform 344,2 x1", "text Purse 100 0,0 #FFFFFFFF", "untransform"), calls);
        long builds = hud.builds();
        for (int i = 0; i < 100; i++) {
            frame(null);
        }
        bits.set(5L); // not read by the widget
        frame(null);
        assertEquals(builds, hud.builds());
        purse.set(1_000L);
        assertEquals("transform 338,2 x1", frame(null).get(0), "wider text, still right-aligned");
        assertEquals(builds + 1, hud.builds());
    }

    @Test
    void closingTheHandleRemovesTheWidgetAndItsListeners() {
        ValuePublisher<Long> purse = values.publish(PURSE);
        purse.set(1L);
        Subscription handle = hud.add(purseWidget());
        assertThrows(IllegalStateException.class, () -> hud.add(purseWidget()));
        frame(null);
        handle.close();
        assertEquals(List.of(), frame(null));
        long builds = hud.builds();
        purse.set(2L);
        frame(null);
        assertEquals(builds, hud.builds());
        hud.add(purseWidget());
    }

    @Test
    void aThrowingWidgetIsReportedAndDoesNotStopOthers() {
        values.publish(PURSE).set(7L);
        hud.add(HudWidget.builder("test.broken").content(v -> {
            throw new IllegalStateException("boom");
        }).build());
        hud.add(purseWidget());
        List<String> calls = frame(null);
        assertEquals(List.of("test.broken: boom"), errors);
        assertTrue(calls.contains("text Purse 7 0,0 #FFFFFFFF"));
    }

    @Test
    void layoutEntriesAndContextOverridesApply() {
        values.publish(PURSE).set(1L);
        hud.add(purseWidget());
        Id id = Id.of("test.purse");
        layout.put(null, id, WidgetLayout.of(Placement.screen(Anchor.TOP_LEFT, 5, 6)));
        layout.put(Id.of("island.garden"), id, WidgetLayout.of(Placement.screen(Anchor.TOP_LEFT, 50, 60).withScale(2)));
        assertEquals("transform 5,6 x1", frame(null).get(0));
        assertEquals("transform 50,60 x2", frame(Id.of("island.garden")).get(0));
        layout.put(null, id, WidgetLayout.of(Placement.screen(Anchor.TOP_LEFT, 5, 6)).withHidden(true));
        assertEquals(List.of(), frame(null));
    }

    @Test
    void offscreenWidgetsAreClampedWhenDrawnButNotWhenStored() {
        values.publish(PURSE).set(1L);
        hud.add(purseWidget());
        Placement far = Placement.screen(Anchor.TOP_LEFT, 1_000, -50);
        layout.put(null, Id.of("test.purse"), WidgetLayout.of(far));
        assertEquals("transform 358,0 x1", frame(null).get(0));
        assertEquals(far, layout.at(null, Id.of("test.purse")).orElseThrow().placement());
    }

    @Test
    void userStyleWrapsTheContent() {
        values.publish(PURSE).set(1L);
        hud.add(purseWidget());
        layout.put(null, Id.of("test.purse"), WidgetLayout.of(Placement.screen(Anchor.TOP_LEFT, 0, 0))
                .withStyle(new WidgetStyle(ColorRef.argb(0x80000000), 2f, null, TextShadow.OUTLINE)));
        List<String> calls = frame(null);
        assertEquals("fill 0,0 46x13 #80000000", calls.get(1));
        assertEquals("text Purse 1 2,2 #FFFFFFFF", calls.get(2));
    }

    @Test
    void previewUsesPreviewValuesAndAlwaysHasSomethingToGrab() {
        hud.add(purseWidget());
        hud.add(HudWidget.builder("test.empty").content(v -> Element.EMPTY).build());
        assertEquals(new Size(6 * 11, 9), hud.previewSize(Id.of("test.purse")));
        assertTrue(hud.previewSize(Id.of("test.empty")).width() > 0);
        assertEquals(List.of(Id.of("test.purse"), Id.of("test.empty")), hud.widgets());
    }

    @Test
    void widgetsFadeInAndOutInPlaceWithAClock() {
        io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock clock =
                new io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock();
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        HudRuntime moving = new HudRuntime(values, layout, new FixedWidthMeasurer(), Themes.MODERN,
                (owner, during, error) -> errors.add(owner + ": " + error.getMessage()), thread, clock);
        ValuePublisher<Long> purse = values.publish(PURSE);
        moving.add(purseWidget());
        purse.set(100L);
        RecordingPainter painter = new RecordingPainter();
        moving.frame(painter, space, Map.of(), null);
        assertEquals(List.of(), painter.calls, "fully transparent on its first frame");
        assertTrue(moving.animating());
        clock.advanceMillis(40);
        painter.calls.clear();
        moving.frame(painter, space, Map.of(), null);
        String transform = painter.calls.get(0);
        float y = Float.parseFloat(transform.split(" ")[1].split(",")[1]);
        assertEquals(2f, y, 0.001f, "fades in place, no rise: " + transform);
        assertTrue(painter.calls.get(1).contains("#") && !painter.calls.get(1).endsWith("#FFEDEEFF"), "still faded");
        for (int i = 0; i < 10; i++) {
            clock.advanceMillis(100);
        }
        painter.calls.clear();
        moving.frame(painter, space, Map.of(), null);
        assertEquals("text Purse 100 0,0 #FFEDEEFF", painter.calls.get(1));
        assertTrue(!moving.animating());
        // Gone: the old content fades out instead of vanishing.
        purse.clear();
        painter.calls.clear();
        moving.frame(painter, space, Map.of(), null);
        clock.advanceMillis(30);
        painter.calls.clear();
        moving.frame(painter, space, Map.of(), null);
        assertTrue(painter.calls.stream().anyMatch(c -> c.startsWith("text Purse 100")), painter.calls.toString());
        for (int i = 0; i < 5; i++) {
            clock.advanceMillis(100);
        }
        painter.calls.clear();
        moving.frame(painter, space, Map.of(), null);
        assertEquals(List.of(), painter.calls);
    }
}
