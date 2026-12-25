package io.github.maltenn.skyblockultimate.core.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertFalse;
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

    @Test
    void heldFadesWakeIdleContentAndReuseBuilds() {
        var clock = new io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock();
        hud = withClock(clock);
        Id id = Id.of("test.held");
        hud.add(HudWidget.builder(id.value()).happening(v -> false).content(v -> Element.text("Held")).build());
        WidgetLayout entry = hud.defaultLayout(id);
        layout.put(null, id, entry.withHidden(true));
        layout.put(HeldLayer.GLOBAL, id, entry);
        frame(null);
        assertTrue(hud.drawnRects().isEmpty());
        hud.setHeld(true, false);
        frame(null);
        long builds = hud.builds();
        long revision = layout.revision();
        clock.advanceMillis(60);
        hud.setHeld(true, false);
        frame(null);
        assertEquals(HudRuntime.ENTER.apply(.5f), hud.presence(id), .001);
        assertTrue(hud.drawnRects().containsKey(id));
        clock.advanceMillis(60);
        frame(null);
        assertEquals(1, hud.presence(id));
        assertEquals(builds, hud.builds());
        assertEquals(revision, layout.revision());
        hud.setHeld(false, false);
        frame(null);
        clock.advanceMillis(40);
        frame(null);
        assertEquals(1 - HudRuntime.EXIT.apply(.5f), hud.presence(id), .001);
        clock.advanceMillis(40);
        frame(null);
        assertTrue(hud.drawnRects().isEmpty());
        clock.setReducedMotion(true);
        hud.setHeld(true, false);
        frame(null);
        assertEquals(1, hud.presence(id));
    }

    @Test
    void heldMovesGlideForTheSlowDuration() {
        var clock = new io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock();
        hud = withClock(clock);
        Id id = Id.of("test.slide");
        hud.add(HudWidget.builder(id.value()).content(v -> Element.text("Move")).build());
        layout.put(HeldLayer.GLOBAL, id, WidgetLayout.of(Placement.screen(Anchor.TOP_LEFT, 90, 40)));
        run(hud, clock, space, 500);
        assertFalse(hud.animating());
        hud.setHeld(true, false);
        frame(null);
        clock.advanceMillis(80);
        frame(null);
        assertTrue(hud.animating());
        clock.advanceMillis(80);
        frame(null);
        assertFalse(hud.animating());
        assertEquals(90, hud.drawnRects().get(id).x());
    }

    @Test
    void replaceKeepsNormalWarningsEvenWhenOnlyTheirToneChanges() {
        Id id = Id.of("test.status");
        Id banner = Id.of("sbu.alert");
        var signal = values.publish(PURSE);
        signal.set(0L);
        hud.add(HudWidget.builder(banner.value()).content(v -> Element.text("Alert")).build());
        hud.add(HudWidget.builder(id.value()).content(v -> io.github.maltenn.skyblockultimate.api.ui.Ui.row(
                "Level", "1", v.get(PURSE).orElseThrow() > 0
                        ? io.github.maltenn.skyblockultimate.api.ui.Tone.WARNING
                        : io.github.maltenn.skyblockultimate.api.ui.Tone.NEUTRAL)).build());
        frame(null);
        assertEquals(1, hud.presence(id));
        hud.setHeld(true, true);
        frame(null);
        assertEquals(0, hud.presence(id));
        assertEquals(1, hud.presence(banner));
        signal.set(1L);
        frame(null);
        assertEquals(1, hud.presence(id));
        signal.set(0L);
        frame(null);
        assertEquals(0, hud.presence(id));
    }

    @Test
    void heldScopeMovesThePlaceEvenWhenAnotherCardHasItsTurn() {
        Id place = Id.of("test.run");
        Id boss = Id.of("test.boss");
        hud.add(turn(place.value(), 0, PURSE, Placement.screen(Anchor.TOP_LEFT, 8, 8)));
        hud.add(turn(boss.value(), 9, BITS, Placement.screen(Anchor.TOP_LEFT, 9, 9)));
        values.publish(BITS).set(1L);
        layout.put(HeldLayer.GLOBAL, place, WidgetLayout.of(Placement.screen(Anchor.TOP_LEFT, 80, 50)));
        hud.setHeld(true, false);
        frame(null);
        assertEquals(boss, hud.cardAt(82, 52).orElseThrow());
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
    void detailsKeyRebuildsContentEvenWhenInitiallyEmpty() {
        hud.add(HudWidget.builder("test.details").placement(Placement.screen(Anchor.TOP_LEFT, 0, 0))
                .content(v -> v.get(HudWidget.EXPANDED).orElseThrow() ? Element.text("Details") : Element.EMPTY)
                .build());
        assertTrue(frame(null).isEmpty());
        hud.setExpanded(true);
        assertTrue(frame(null).toString().contains("Details"));
        hud.setExpanded(false);
        assertFalse(frame(null).toString().contains("Details"));
    }

    @Test
    void cardsInAStackLineUpWhenNearlyAsWideAndElseKeepTheirOwnWidth() {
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
        // Round 11: a clearly narrower card keeps its own width and panel, so no card has blank space.
        assertEquals(List.of("40", "171", "40"), widths);
        assertEquals(3, hud.panels());
        // A card nearly as wide as the one above it takes its width, and they share a panel (round 3).
        hud.add(HudWidget.builder("test.third").placement(Placement.below(Id.of("test.below"), 4))
                .content(v -> io.github.maltenn.skyblockultimate.api.ui.Ui.card(
                        io.github.maltenn.skyblockultimate.api.ui.Ui.row("A much longer label her", "1")))
                .build());
        assertEquals(2, frame(null).stream().filter(c -> c.startsWith("fill ") && c.endsWith("#CC000000"))
                .filter(c -> c.split(" ")[2].startsWith("40x")).count());
        assertEquals(3, hud.panels());
    }
    private static HudWidget turn(String id, int turn, ValueKey<Long> when, Placement placement) {
        var b = HudWidget.builder(id).placement(placement)
                .content(v -> v.get(when).<Element>map(p -> Element.text(id + p)).orElse(Element.EMPTY));
        return (turn > 0 ? b.takesTurns("test.run", turn) : b).build();
    }

    /** Round 12: one dungeon card that changes; each part keeps its own switch. */
    @Test
    void cardsThatTakeTurnsShareOnePlace() {
        Id run = Id.of("test.run");
        Id boss = Id.of("test.boss");
        hud.add(turn("test.run", 0, PURSE, Placement.screen(Anchor.TOP_LEFT, 8, 8)));
        hud.add(turn("test.boss", 9, BITS, Placement.screen(Anchor.BOTTOM_RIGHT, -8, -8)));
        assertEquals(List.of(boss, run), hud.turns(run));
        assertEquals(run, hud.place(boss));
        ValuePublisher<Long> purse = values.publish(PURSE);
        ValuePublisher<Long> bits = values.publish(BITS);
        purse.set(1L);
        assertTrue(frame(null).toString().contains("test.run1"));
        var place = hud.cardAt(10, 10);
        assertEquals(java.util.Optional.of(run), place);
        bits.set(2L);
        frame(null);
        assertEquals(java.util.Optional.of(boss), hud.cardAt(10, 10), "the boss has its turn, at the run's place");
        // Switched off, it never takes a turn.
        layout.put(null, boss, new WidgetLayout(Placement.screen(Anchor.TOP_LEFT, 0, 0), true, false,
                WidgetStyle.NONE, null));
        frame(null);
        assertEquals(java.util.Optional.of(run), hud.cardAt(10, 10));
    }

    /** Round 12: never the same picture twice on a card. */
    @Test
    void aCardsIconTakesItsOnlyPictureAndStaysAwayFromMore() {
        var wheat = io.github.maltenn.skyblockultimate.api.ui.Ui.itemRow("minecraft:wheat", "Wheat/h", "1");
        var coins = io.github.maltenn.skyblockultimate.api.ui.Ui.itemRow("minecraft:gold_nugget", "Profit/h", "2");
        var plain = io.github.maltenn.skyblockultimate.api.ui.Ui.row("Pests", "3");
        Id garden = Id.of("garden.hud");
        for (CardLook look : List.of(CardLook.LINE, CardLook.RING, CardLook.NUMBER, CardLook.TILES, CardLook.BARE,
                CardLook.BADGE)) {
            assertEquals(List.of("minecraft:wheat"), pictures(look.apply(panel(wheat, plain), garden, true)), look.name());
            assertEquals(List.of("minecraft:wheat", "minecraft:gold_nugget"),
                    pictures(look.apply(panel(wheat, coins), garden, true)), look + " adds no picture");
            assertEquals(2, pictures(look.apply(panel(plain, coins), garden, true)).size(), look + ": its own and the coin");
            assertEquals(List.of("minecraft:sunflower"), pictures(look.apply(panel(plain), garden, true)), look.name());
        }
    }

    /** Round 13: one slim line by default, everything while the card is open. */
    @Test
    void theDefaultLookShowsOneLineUntilTheCardIsOpen() {
        hud.setCardLook(CardLook.LINE);
        hud.add(HudWidget.builder("test.line").placement(Placement.screen(Anchor.TOP_LEFT, 8, 8))
                .content(v -> io.github.maltenn.skyblockultimate.api.ui.Ui.card(
                        io.github.maltenn.skyblockultimate.api.ui.Ui.row("First", "1"),
                        io.github.maltenn.skyblockultimate.api.ui.Ui.row("Second", "2"),
                        io.github.maltenn.skyblockultimate.api.ui.Ui.meter(0.5f))).build());
        String closed = frame(null).toString();
        assertTrue(closed.contains("First") && !closed.contains("Second"), closed);
        hud.setExpanded(true);
        assertTrue(frame(null).toString().contains("Second"));
    }

    @Test
    void theRingShowsTheCardsProgress() {
        var card = panel(io.github.maltenn.skyblockultimate.api.ui.Ui.row("Farming", "61%"),
                io.github.maltenn.skyblockultimate.api.ui.Ui.meter(0.61f));
        String ring = CardLook.RING.apply(card, Id.of("everyday.skill_tracker"), false).toString();
        assertTrue(ring.contains("Ring[progress=0.61") && !ring.contains("Bar["), ring);
        var measurer = new io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer();
        var layout = new io.github.maltenn.skyblockultimate.core.ui.ElementLayout(measurer);
        var half = new Element.Ring(0.5f, 24, io.github.maltenn.skyblockultimate.api.ui.ColorRef.argb(0xFFFF0000),
                io.github.maltenn.skyblockultimate.api.ui.ColorRef.argb(0xFF0000FF));
        var out = new io.github.maltenn.skyblockultimate.core.ui.DrawList();
        var node = layout.layout(half, io.github.maltenn.skyblockultimate.core.ui.Constraints.UNBOUNDED);
        assertEquals(24, node.width());
        layout.paint(node, 0, 0, io.github.maltenn.skyblockultimate.core.ui.Themes.MODERN, out);
        var painter = new io.github.maltenn.skyblockultimate.core.ui.RecordingPainter();
        out.replay(painter);
        int filled = 0;
        int left = 0;
        for (String call : painter.calls) {
            String[] parts = call.split("[ ,x]"); // fill x,y wxh #color
            float x = Float.parseFloat(parts[1]);
            float w = Float.parseFloat(parts[3]);
            if (call.endsWith("#FFFF0000")) {
                assertTrue(x >= 12, "clockwise from the top: " + call);
                filled += (int) w;
            } else {
                assertTrue(x + w <= 12, call);
                left += (int) w;
            }
        }
        assertEquals(filled, left, "half filled");
        assertTrue(filled > 60, "" + filled);
    }

    private static Element.Box panel(Element... rows) {
        return new Element.Box(new Element.Flow(false, List.of(rows), 1,
                io.github.maltenn.skyblockultimate.api.ui.Align.STRETCH),
                io.github.maltenn.skyblockultimate.api.ui.BoxStyle.HUD_PANEL);
    }

    private static List<String> pictures(Element e) {
        return switch (e) {
            case Element.ItemIcon i -> List.of(i.itemId());
            case Element.Box b -> pictures(b.child());
            case Element.Flex f -> pictures(f.child());
            case Element.Flow f -> f.children().stream().flatMap(c -> pictures(c).stream()).toList();
            case Element.Stack s -> s.children().stream().flatMap(c -> pictures(c).stream()).toList();
            default -> List.of();
        };
    }

    @Test
    void aHoveredCardExpandsReadsHoveredAndRunsItsClick() {
        int[] clicks = {0};
        Id id = Id.of("test.hover");
        hud.add(HudWidget.builder(id.value()).placement(Placement.screen(Anchor.TOP_LEFT, 8, 8))
                .content(v -> io.github.maltenn.skyblockultimate.api.ui.Ui.card(
                        io.github.maltenn.skyblockultimate.api.ui.Ui.row("a", "1"),
                        io.github.maltenn.skyblockultimate.api.ui.Ui.row("b", "2"),
                        io.github.maltenn.skyblockultimate.api.ui.Ui.row("c", "3"),
                        v.get(HudWidget.HOVERED).orElse(false)
                                ? io.github.maltenn.skyblockultimate.api.ui.Ui.row("hover", "yes") : Element.EMPTY))
                .onClick(() -> clicks[0]++)
                .build());
        String compact = String.join("\n", frame(null));
        assertFalse(compact.contains("text c"), "two rows by default: " + compact);
        assertEquals(java.util.Optional.of(id), hud.cardAt(10, 10));
        assertEquals(java.util.Optional.empty(), hud.cardAt(300, 250));
        hud.setHovered(id);
        String hovered = String.join("\n", frame(null));
        assertTrue(hovered.contains("text c") && hovered.contains("text hover"), "four rows, the hover row too: " + hovered);
        assertTrue(hovered.contains("stroke "), "the accent outline: " + hovered);
        assertTrue(hud.click(id));
        assertEquals(1, clicks[0]);
        hud.setHovered(null);
        assertFalse(String.join("\n", frame(null)).contains("text hover"));
        hud.add(purseWidget());
        assertFalse(hud.click(Id.of("test.purse")), "a card without an action ignores the click");
    }

    @Test
    void chatOpenRebuildsOnlyContentAndActivityReadersOnTransitions() {
        Id signal = Id.of("test.signal");
        hud.add(purseWidget());
        hud.add(HudWidget.builder("test.screen").placement(Placement.screen(Anchor.TOP_LEFT, 2, 2))
                .content(v -> Element.text(v.get(HudWidget.CHAT_OPEN).orElseThrow() ? "typing" : "closed"))
                .build());
        hud.add(HudWidget.builder(signal.value()).placement(Placement.screen(Anchor.TOP_LEFT, 2, 30))
                .content(v -> Element.text("signal"))
                .happening(v -> Boolean.TRUE.equals(v.get(HudWidget.CHAT_OPEN.id()).orElseThrow())).build());
        assertTrue(String.join(" ", frame(null)).contains("closed"));
        assertFalse(hud.happening(signal));
        long before = hud.builds();
        hud.setChatOpen(true);
        assertTrue(String.join(" ", frame(null)).contains("typing"));
        assertTrue(hud.happening(signal));
        hud.setChatOpen(true);
        frame(null);
        assertEquals(before + 2, hud.builds());
        hud.setChatOpen(false);
        assertTrue(String.join(" ", frame(null)).contains("closed"));
        assertFalse(hud.happening(signal));
        assertTrue(values.get(HudWidget.CHAT_OPEN).isEmpty());
        assertTrue(errors.isEmpty());
    }

    @Test
    void chatDependentWarningsRespectTypingAndTheActivityWindow() {
        var clock = new io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock();
        HudRuntime moving = withClock(clock);
        ValuePublisher<Long> purse = values.publish(PURSE);
        purse.set(1L);
        moving.add(HudWidget.builder("test.typing")
                .content(v -> io.github.maltenn.skyblockultimate.api.ui.Ui.card(
                        io.github.maltenn.skyblockultimate.api.ui.Ui.row("Value", v.get(PURSE).orElseThrow().toString(),
                                io.github.maltenn.skyblockultimate.api.ui.Tone.WARNING)))
                .activity(PURSE).happening(v -> v.get(HudWidget.CHAT_OPEN).orElse(false)).build());
        run(moving, clock, space, 500);
        assertTrue(moving.drawnRects().isEmpty());
        purse.set(2L);
        run(moving, clock, space, 500);
        assertEquals(1, moving.drawnRects().size());
        run(moving, clock, space, HudWidget.IDLE_SECONDS * 1000);
        assertTrue(moving.drawnRects().isEmpty());
        moving.setChatOpen(true);
        run(moving, clock, space, 500);
        assertEquals(1, moving.drawnRects().size());
        moving.setChatOpen(false);
        run(moving, clock, space, 500);
        assertTrue(moving.drawnRects().isEmpty());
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

    /** What a widget built against another version of the mod throws. */
    @Test
    void aWidgetThatDoesNotLinkIsReportedAndDoesNotStopOthers() {
        values.publish(PURSE).set(7L);
        hud.add(HudWidget.builder("test.broken").content(v -> {
            throw new NoSuchMethodError("gone");
        }).build());
        hud.add(purseWidget());
        List<String> calls = frame(null);
        assertEquals(List.of("test.broken: gone"), errors);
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

    private static final ValueKey<Long> TIMER = ValueKey.of("test.timer", Long.class);

    private HudRuntime withClock(io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock clock) {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        return new HudRuntime(values, layout, new FixedWidthMeasurer(), Themes.MODERN,
                (owner, during, error) -> errors.add(owner + ": " + error.getMessage()), thread, clock);
    }

    private static void run(HudRuntime runtime, io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock clock,
                            HudSpace space, double ms) {
        for (double t = 0; t < ms; t += 100) {
            clock.advanceMillis(100);
            runtime.frame(new RecordingPainter(), space, Map.of(), null);
        }
    }

    @Test
    void whenActiveCardsFadeOutWhenIdleAndBackInOnAChange() {
        var clock = new io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock();
        HudRuntime moving = withClock(clock);
        ValuePublisher<Long> purse = values.publish(PURSE);
        ValuePublisher<Long> timer = values.publish(TIMER);
        moving.add(HudWidget.builder("test.active")
                .content(v -> Element.text("Purse " + v.get(PURSE).orElse(0L) + " " + v.get(TIMER).orElse(0L)))
                .activity(PURSE)
                .build());
        moving.add(HudWidget.builder("test.clock").show(io.github.maltenn.skyblockultimate.api.hud.Show.ALWAYS)
                .placement(Placement.screen(Anchor.BOTTOM_LEFT, 2, -2))
                .content(v -> Element.text("Clock"))
                .build());
        purse.set(1L);
        run(moving, clock, space, 500);
        assertEquals(2, moving.drawnRects().size(), "both show at first");
        // A value outside the activity list ticks; the card still goes idle after 10 s.
        for (int i = 0; i < 11; i++) {
            timer.set((long) i);
            run(moving, clock, space, 1000);
        }
        assertEquals(List.of(Id.of("test.clock")), List.copyOf(moving.drawnRects().keySet()), "only the clock stays");
        purse.set(2L);
        run(moving, clock, space, 300);
        assertTrue(moving.drawnRects().containsKey(Id.of("test.active")), "a change of an activity value wakes it");
        // The player can pin it in the editor.
        layout.put(null, Id.of("test.active"), WidgetLayout.of(Placement.screen(Anchor.TOP_LEFT, 4, 4))
                .withShow(io.github.maltenn.skyblockultimate.api.hud.Show.ALWAYS));
        run(moving, clock, space, 12_000);
        assertTrue(moving.drawnRects().containsKey(Id.of("test.active")), "Always keeps it on screen");
    }

    @Test
    void aCardShowsWhileItsSubjectIsHappeningAndAppearingDoesNotWakeIt() {
        var clock = new io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock();
        HudRuntime moving = withClock(clock);
        ValuePublisher<Long> purse = values.publish(PURSE);
        ValuePublisher<Long> timer = values.publish(TIMER);
        purse.set(0L);
        timer.set(0L);
        moving.add(HudWidget.builder("test.farming")
                .content(v -> Element.text("Rate " + v.get(PURSE).orElse(0L) + " " + v.get(TIMER).orElse(0L)))
                .happening(v -> v.get(PURSE).orElse(0L) > 0)
                .build());
        run(moving, clock, space, 500);
        assertTrue(moving.drawnRects().isEmpty(), "idle: an empty HUD, even right after the card appears");
        assertFalse(moving.onScreen(Id.of("test.farming")));
        assertTrue(moving.live(Id.of("test.farming")), "it has live values, it just waits");
        // Its values tick while nothing happens: with a happening signal and no activity values
        // that does not wake it.
        timer.set(5L);
        run(moving, clock, space, 300);
        assertTrue(moving.drawnRects().isEmpty(), "a ticking value is not activity");
        purse.set(3L);
        run(moving, clock, space, 300);
        assertTrue(moving.happening(Id.of("test.farming")));
        assertTrue(moving.onScreen(Id.of("test.farming")));
        run(moving, clock, space, 15_000);
        assertEquals(1, moving.drawnRects().size(), "stays while it is happening, past the idle time");
        purse.set(0L);
        run(moving, clock, space, 1_000);
        assertTrue(moving.drawnRects().isEmpty(), "gone as soon as it stops");
    }

    @Test
    void warningsAndTheDetailsKeyKeepIdleCardsOnScreen() {
        var clock = new io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock();
        HudRuntime moving = withClock(clock);
        ValuePublisher<Long> purse = values.publish(PURSE);
        moving.add(HudWidget.builder("test.warn")
                .content(v -> v.get(PURSE).<Element>map(p -> io.github.maltenn.skyblockultimate.api.ui.Ui.card(
                        io.github.maltenn.skyblockultimate.api.ui.Ui.row("Pests", Long.toString(p),
                                p > 0 ? io.github.maltenn.skyblockultimate.api.ui.Tone.WARNING
                                        : io.github.maltenn.skyblockultimate.api.ui.Tone.NEUTRAL))).orElse(Element.EMPTY))
                .build());
        purse.set(2L);
        run(moving, clock, space, 12_000);
        assertEquals(1, moving.drawnRects().size(), "a warning always shows");
        purse.set(0L);
        run(moving, clock, space, 12_000);
        assertEquals(0, moving.drawnRects().size(), "idle without a warning");
        moving.setExpanded(true);
        run(moving, clock, space, 300);
        assertEquals(1, moving.drawnRects().size(), "the details key shows every card");
    }

    @Test
    void cardsShowTwoLinesAndTheDetailsKeyShowsMore() {
        Element card = io.github.maltenn.skyblockultimate.api.ui.Ui.card(
                io.github.maltenn.skyblockultimate.api.ui.Ui.row("One", "1"),
                io.github.maltenn.skyblockultimate.api.ui.Ui.row("Two", "2"),
                io.github.maltenn.skyblockultimate.api.ui.Ui.row("Three", "3", io.github.maltenn.skyblockultimate.api.ui.Tone.WARNING),
                io.github.maltenn.skyblockultimate.api.ui.Ui.row("Four", "4"),
                io.github.maltenn.skyblockultimate.api.ui.Ui.row("Five", "5"));
        hud.add(HudWidget.builder("test.rows").content(v -> card).build());
        String compact = String.join("\n", frame(null));
        assertTrue(compact.contains("One") && compact.contains("Three"), compact);
        assertTrue(!compact.contains("Two") && !compact.contains("Four") && !compact.contains("more"),
                "two lines, the warning kept ahead of a quiet one, no hint: " + compact);
        hud.setExpanded(true);
        String details = String.join("\n", frame(null));
        assertTrue(details.contains("Two") && details.contains("Three") && details.contains("+2 more"), details);
    }

    @Test
    void aCardHiddenByDefaultWaitsForTheEditor() {
        hud.add(HudWidget.builder("test.hidden").hiddenByDefault().content(v -> Element.text("Extra")).build());
        assertEquals(List.of(), frame(null));
        assertTrue(hud.defaultLayout(Id.of("test.hidden")).hidden());
        layout.put(null, Id.of("test.hidden"), WidgetLayout.of(Placement.screen(Anchor.TOP_LEFT, 4, 4)));
        assertTrue(frame(null).stream().anyMatch(c -> c.contains("Extra")));
    }

    @Test
    void aSwitchedOffCardIsNotBuiltUntilItCanBeSeen() {
        var clock = new io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock();
        hud = withClock(clock);
        var purse = values.publish(PURSE);
        purse.set(1L);
        Id id = Id.of("test.off");
        hud.add(HudWidget.builder(id.value()).hiddenByDefault()
                .content(v -> Element.text("Purse " + v.get(PURSE).orElse(0L))).build());
        run(hud, clock, space, 20_000);
        long builds = hud.builds();
        for (long i = 2; i < 10; i++) {
            purse.set(i);
            run(hud, clock, space, 200);
        }
        assertEquals(builds, hud.builds());
        assertTrue(hud.drawnRects().isEmpty());

        layout.put(null, id, hud.defaultLayout(id).withHidden(false));
        run(hud, clock, space, 500);
        assertEquals("Purse 9", hud.text(id));
        assertTrue(hud.drawnRects().containsKey(id), "its value changed a moment ago");
        run(hud, clock, space, 12_000);
        assertTrue(hud.drawnRects().isEmpty(), "and it goes idle like any card");

        layout.put(null, id, hud.defaultLayout(id));
        run(hud, clock, space, 500);
        purse.set(50L);
        run(hud, clock, space, 12_000);
        layout.put(null, id, hud.defaultLayout(id).withHidden(false));
        run(hud, clock, space, 500);
        assertTrue(hud.drawnRects().isEmpty(), "switching it on is not a change of its values");
        assertEquals("Purse 50", hud.text(id));
    }

    @Test
    void aValueThatChangesNothingOnTheCardKeepsItsDrawing() {
        int[] measured = {0};
        var fixed = new FixedWidthMeasurer();
        var measurer = new io.github.maltenn.skyblockultimate.core.ui.TextMeasurer() {
            @Override
            public float width(String text, io.github.maltenn.skyblockultimate.core.ui.TextStyle style) {
                measured[0]++;
                return fixed.width(text, style);
            }

            @Override
            public float lineHeight() {
                return fixed.lineHeight();
            }
        };
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        hud = new HudRuntime(values, layout, measurer, Themes.VANILLA, (owner, during, error) -> errors.add(during), thread);
        var purse = values.publish(PURSE);
        purse.set(1_000L);
        hud.add(HudWidget.builder("test.rounded")
                .content(v -> Element.text("Purse " + v.get(PURSE).orElse(0L) / 1000 + "k")).build());
        frame(null);
        int once = measured[0];
        purse.set(1_500L);
        frame(null);
        assertEquals(once, measured[0]);
        hud.setTheme(Themes.MODERN); // a new look draws the same words again
        frame(null);
        assertTrue(measured[0] > once);
        once = measured[0];
        purse.set(2_000L);
        frame(null);
        assertTrue(measured[0] > once);
        assertEquals("Purse 2k", hud.text(Id.of("test.rounded")));
    }

    @Test
    void focusStacksOnlyTheFocusedCardsInOneColumnWithEveryLine() {
        io.github.maltenn.skyblockultimate.api.ui.Element[] rows = new io.github.maltenn.skyblockultimate.api.ui.Element[6];
        for (int i = 0; i < rows.length; i++) {
            rows[i] = io.github.maltenn.skyblockultimate.api.ui.Ui.line("line" + i);
        }
        hud.add(HudWidget.builder("test.panel").system().show(io.github.maltenn.skyblockultimate.api.hud.Show.ALWAYS)
                .placement(Placement.screen(Anchor.CENTER_LEFT, 4, 0))
                .content(v -> io.github.maltenn.skyblockultimate.api.ui.Ui.card(rows)).build());
        for (String name : List.of("one", "two", "three")) {
            hud.add(HudWidget.builder("test." + name).placement(Placement.screen(Anchor.TOP_LEFT, 0, 0))
                    .content(v -> io.github.maltenn.skyblockultimate.api.ui.Ui.card(
                            io.github.maltenn.skyblockultimate.api.ui.Ui.line(name + " a"),
                            io.github.maltenn.skyblockultimate.api.ui.Ui.line(name + " b"),
                            io.github.maltenn.skyblockultimate.api.ui.Ui.line(name + " c")))
                    .build());
        }
        // A system card is never folded, even without focus.
        assertTrue(String.join("\n", frame(null)).contains("line5"));

        hud.setFocus(List.of(Id.of("test.panel"), Id.of("test.one"), Id.of("test.three")));
        List<String> calls = frame(null);
        String all = String.join("\n", calls);
        assertTrue(all.contains("one c") && all.contains("three c"), all);
        assertFalse(all.contains("two a"), all);
        List<Float> tops = calls.stream().filter(c -> c.startsWith("transform "))
                .map(c -> Float.parseFloat(c.split(" ")[1].split(",")[1])).toList();
        assertEquals(3, tops.size(), calls.toString());
        assertTrue(tops.get(0) < tops.get(1) && tops.get(1) < tops.get(2), tops.toString());
        // In order, below each other: the panel's six lines end before the first card starts.
        assertTrue(tops.get(1) - tops.get(0) > 6 * 8, tops.toString());

        hud.setFocus(null);
        assertTrue(String.join("\n", frame(null)).contains("two a"));
    }

    @Test
    void alertsStillShowInFocusMode() {
        hud.add(HudWidget.builder("sbu.alert").show(io.github.maltenn.skyblockultimate.api.hud.Show.ALWAYS)
                .placement(Placement.screen(Anchor.CENTER, 0, -40))
                .content(v -> Element.text("Water Hydra!")).build());
        hud.add(HudWidget.builder("test.other").placement(Placement.screen(Anchor.TOP_LEFT, 0, 0))
                .content(v -> Element.text("Other")).build());
        hud.setFocus(List.of(Id.of("test.panel")));
        String all = String.join("\n", frame(null));
        assertTrue(all.contains("Water Hydra!"), all);
        assertFalse(all.contains("Other"), all);
    }

    @Test
    void aCardComingBackAfterAnIslandChangeWaitsForSomethingNew() {
        var clock = new io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock();
        HudRuntime moving = withClock(clock);
        HudWidget tracker = HudWidget.builder("test.tracker").activity(PURSE)
                .content(v -> v.get(PURSE).<Element>map(p -> Element.text("Nodes " + p)).orElse(Element.EMPTY))
                .build();
        Subscription card = moving.add(tracker);
        ValuePublisher<Long> purse = values.publish(PURSE);
        purse.set(3L);
        run(moving, clock, space, 300);
        assertTrue(moving.onScreen(tracker.id()), "its first gain shows at once");
        // The island changes: the feature starts again and publishes the session it already had.
        card.close();
        purse.close();
        run(moving, clock, space, 300);
        moving.add(tracker);
        purse = values.publish(PURSE);
        run(moving, clock, space, 1000);
        purse.set(3L);
        run(moving, clock, space, 300);
        assertFalse(moving.onScreen(tracker.id()), "old numbers are not news");
        run(moving, clock, space, HudRuntime.SETTLE_SECONDS * 1000);
        assertFalse(moving.onScreen(tracker.id()));
        purse.set(4L);
        run(moving, clock, space, 300);
        assertTrue(moving.onScreen(tracker.id()), "a real gain wakes it");
    }

    /** Cards that show nothing are left out of the arranging: what is placed against them must not notice. */
    @Test
    void anEmptyCardStillHoldsTheSpotOfTheCardsPlacedAgainstIt() {
        Id top = Id.of("test.top");
        Id low = Id.of("test.low");
        hud.add(HudWidget.builder(top.value()).placement(Placement.screen(Anchor.TOP_LEFT, 60, 80))
                .content(v -> v.get(PURSE).<Element>map(p -> Element.text("Top")).orElse(Element.EMPTY)).build());
        hud.add(HudWidget.builder("test.between").placement(Placement.below(top, 3))
                .content(v -> Element.EMPTY).build());
        hud.add(HudWidget.builder(low.value()).placement(Placement.below(Id.of("test.between"), 3))
                .content(v -> Element.text("Low")).build());
        hud.add(HudWidget.builder("test.alone").placement(Placement.screen(Anchor.TOP_LEFT, 60, 80))
                .content(v -> Element.EMPTY).build());
        frame(null);
        assertEquals(83, hud.drawnRects().get(low).y(), "its own gap, not that of the empty one");
        assertEquals(60, hud.drawnRects().get(low).x());
        values.publish(PURSE).set(1L);
        frame(null);
        var above = hud.drawnRects().get(top);
        assertEquals(above.bottom() + 3, hud.drawnRects().get(low).y());
    }

    @Test
    void anEmptyCardInFocusTakesNoRoom() {
        Id shown = Id.of("test.shown");
        hud.add(HudWidget.builder("test.empty").content(v -> Element.EMPTY).build());
        hud.add(HudWidget.builder(shown.value()).content(v -> Element.text("Shown")).build());
        hud.setFocus(List.of(shown));
        frame(null);
        var alone = hud.drawnRects().get(shown);
        hud.setFocus(List.of(Id.of("test.empty"), shown));
        frame(null);
        assertEquals(alone, hud.drawnRects().get(shown));
    }

    @Test
    void aSharedPlaceMakesRoomForACardOfItsOwn() {
        Id place = Id.of("test.place");
        Id other = Id.of("test.other");
        Placement corner = Placement.screen(Anchor.TOP_LEFT, 4, 4);
        hud.add(HudWidget.builder(place.value()).placement(corner).content(v -> Element.EMPTY).build());
        hud.add(HudWidget.builder("test.turn").placement(corner).takesTurns(place.value(), 10)
                .content(v -> Element.text("Turn")).build());
        hud.add(HudWidget.builder(other.value()).placement(corner).content(v -> Element.text("Other")).build());
        frame(null);
        assertEquals(4, hud.drawnRects().get(other).y());
        assertTrue(hud.drawnRects().get(Id.of("test.turn")).y() > 4);
    }

    /** A card that is off is not built until the held layer asks, and its warning decides which entry counts. */
    @Test
    void aCardThatIsOffAndWarnsDoesNotFlashUpWithTheHeldLayer() {
        hud = withClock(new io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock());
        Id id = Id.of("test.warns");
        List<Boolean> seen = new ArrayList<>();
        hud.add(HudWidget.builder(id.value()).content(v -> io.github.maltenn.skyblockultimate.api.ui.Ui.row(
                "Level", "1", v.get(PURSE).isPresent() ? io.github.maltenn.skyblockultimate.api.ui.Tone.WARNING
                        : io.github.maltenn.skyblockultimate.api.ui.Tone.NEUTRAL)).build(), seen::add);
        WidgetLayout entry = hud.defaultLayout(id);
        layout.put(null, id, entry.withHidden(true));
        layout.put(HeldLayer.GLOBAL, id, entry);
        frame(null);
        values.publish(PURSE).set(1L);
        frame(null);
        hud.setHeld(true, false);
        frame(null);
        frame(null);
        assertEquals(List.of(), seen);
    }
}
