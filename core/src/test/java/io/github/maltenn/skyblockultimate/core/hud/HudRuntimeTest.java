package io.github.maltenn.skyblockultimate.core.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ui.ElementText;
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
    void defaultsKeepOutOfReservedPlacesButCardsDockedToTheBarsStay() {
        Id corner = Id.of("test.corner");
        Id docked = Id.of("test.docked");
        Id moved = Id.of("test.moved");
        hud.add(HudWidget.builder(corner.value()).placement(Placement.screen(Anchor.BOTTOM_LEFT, 8, -8))
                .content(v -> Element.text("Card")).build());
        hud.add(HudWidget.builder(docked.value()).placement(new Placement(
                new Placement.Target.Vanilla(VanillaElement.HOTBAR), Anchor.TOP_LEFT, Anchor.TOP_LEFT, 0, 0, 1))
                .content(v -> Element.text("Bar")).build());
        hud.add(HudWidget.builder(moved.value()).content(v -> Element.text("Mine")).build());
        layout.put(null, moved, WidgetLayout.of(Placement.screen(Anchor.BOTTOM_LEFT, 20, -2)));
        var bars = new Rect(100, 220, 200, 80);
        var chat = new Rect(0, 240, 90, 60);
        hud.setReserved(List.of(bars, chat));
        hud.frame(new RecordingPainter(), space, Map.of(VanillaElement.HOTBAR, new Rect(110, 270, 180, 22)), null);
        var drawn = hud.drawnRects();
        assertFalse(drawn.get(corner).intersects(chat) || drawn.get(corner).intersects(bars), drawn.toString());
        assertEquals(110, drawn.get(docked).x());
        assertEquals(270, drawn.get(docked).y());
        assertTrue(drawn.get(moved).intersects(chat), "a card the player placed stays");
    }

    @Test
    void defaultsShareOneMarginAndAPlacedCardStaysToThePixel() {
        hud.setCardLook(CardLook.BADGE);
        Id badge = Id.of("everyday.pet");
        Id plain = Id.of("test.plain");
        Id mine = Id.of("test.mine");
        Id right = Id.of("test.right");
        for (Id id : List.of(badge, plain, mine)) {
            hud.add(HudWidget.builder(id.value()).placement(Placement.screen(Anchor.TOP_LEFT, 4, id.equals(plain) ? 60 : 4))
                    .content(v -> id.equals(plain) ? Element.text("Plain") : io.github.maltenn.skyblockultimate.api.ui.Ui.card(
                            io.github.maltenn.skyblockultimate.api.ui.Ui.row("Word", "1"))).build());
        }
        hud.add(HudWidget.builder(right.value()).placement(Placement.screen(Anchor.TOP_RIGHT, -4, 60))
                .content(v -> Element.text("Right")).build());
        layout.put(null, mine, WidgetLayout.of(Placement.screen(Anchor.TOP_LEFT, 5, 120)));
        frame(null);
        var drawn = hud.drawnRects();
        // The badge hangs 5 into the margin, so both panels start at 8.
        assertEquals(3, drawn.get(badge).x());
        assertEquals(3, drawn.get(badge).y());
        assertEquals(8, drawn.get(plain).x());
        assertEquals(392, drawn.get(right).right());
        assertEquals(5, drawn.get(mine).x());
        assertEquals(120, drawn.get(mine).y());
    }

    @Test
    void aCardUnderTheOpenChatFadesOutAndComesBackWithoutCountingAsHidden() {
        var clock = new io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock();
        hud = withClock(clock);
        Id under = Id.of("test.under");
        Id beside = Id.of("test.beside");
        List<Boolean> told = new ArrayList<>();
        hud.add(HudWidget.builder(under.value()).content(v -> Element.text("Under")).build(), told::add);
        hud.add(HudWidget.builder(beside.value()).placement(Placement.screen(Anchor.TOP_RIGHT, -4, 4))
                .content(v -> Element.text("Beside")).build());
        run(hud, clock, space, 500);
        Rect card = hud.drawn(under);
        hud.setCovers(List.of(card));
        run(hud, clock, space, 500);
        assertFalse(hud.drawnRects().containsKey(under));
        assertEquals(java.util.Optional.empty(), hud.cardAt(card.centerX(), card.centerY()));
        assertTrue(hud.drawnRects().containsKey(beside));
        hud.setCovers(List.of());
        run(hud, clock, space, 500);
        assertEquals(card, hud.drawn(under));
        assertEquals(List.of(true), told);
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
        assertEquals(List.of("transform 338,8 x1", "text Purse 100 0,0 #FFFFFFFF", "untransform"), calls);
        long builds = hud.builds();
        for (int i = 0; i < 100; i++) {
            frame(null);
        }
        bits.set(5L); // not read by the widget
        frame(null);
        assertEquals(builds, hud.builds());
        purse.set(1_000L);
        assertEquals("transform 332,8 x1", frame(null).get(0), "wider text, still right-aligned");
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
        assertEquals(8f, y, 0.001f, "slides sideways, no rise: " + transform);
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
    void aCardIsSwitchedOnUntilThePlayerHidesItWhateverItShows() {
        Id id = Id.of("test.empty");
        hud.add(HudWidget.builder(id.value()).content(v -> Element.EMPTY).build());
        frame(null);
        assertTrue(hud.switchedOn(id));
        layout.put(null, id, hud.defaultLayout(id).withHidden(true));
        frame(null);
        assertFalse(hud.switchedOn(id));
        hud.setFocus(List.of(id));
        frame(null);
        assertTrue(hud.switchedOn(id), "the playtest shows it");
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
        Rect first = hud.drawnRects().get(other);
        assertEquals(CardFlow.MARGIN, first.y(), "at the HUD's margin");
        assertEquals(first.bottom() + CardFlow.GAP, hud.drawnRects().get(Id.of("test.turn")).y());
    }

    @Test
    void aCardThePlayerMovedLeavesTheTurn() {
        Id place = Id.of("test.place");
        Id turn = Id.of("test.turn");
        Placement corner = Placement.screen(Anchor.TOP_LEFT, 8, 8);
        hud.add(HudWidget.builder(place.value()).placement(corner).content(v -> Element.text("Base")).build());
        hud.add(HudWidget.builder(turn.value()).placement(corner).takesTurns(place.value(), 10)
                .content(v -> Element.text("Turn")).build());
        frame(null);
        assertFalse(hud.drawnRects().containsKey(place), "one card for both");
        layout.put(null, turn, hud.defaultLayout(turn).withHidden(false));
        frame(null);
        assertFalse(hud.drawnRects().containsKey(place), "switching it on is not moving it");
        layout.put(null, turn, hud.defaultLayout(turn).withPlacement(Placement.screen(Anchor.TOP_LEFT, 90, 40)));
        frame(null);
        assertEquals(90, hud.drawnRects().get(turn).x());
        assertEquals(8, hud.drawnRects().get(place).x());
        assertEquals(turn, hud.place(turn));
        layout.put(null, turn, null);
        frame(null);
        assertFalse(hud.drawnRects().containsKey(place), "and back in the turn");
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

    /** Defaults hang on other cards, also on ones of an island the player is not on or that are switched off. */
    @Test
    void aCardUnderOneThatIsAwayStaysInItsColumn() {
        Id top = Id.of("test.top");
        Id gone = Id.of("test.gone");
        Id under = Id.of("test.under");
        hud.add(text(top, Placement.screen(Anchor.TOP_LEFT, 8, 8)).build());
        var handle = hud.add(text(gone, Placement.below(top, 4)).build());
        hud.add(text(under, Placement.below(gone, 4)).build());
        frame(null);
        io.github.maltenn.skyblockultimate.api.ui.Rect first = hud.drawnRects().get(top);
        assertEquals(first.bottom() + 2 * 4 + first.height(), hud.drawnRects().get(under).y());
        handle.close();
        frame(null);
        assertEquals(8, hud.drawnRects().get(under).x());
        assertEquals(first.bottom() + 4, hud.drawnRects().get(under).y());
        layout.put(null, gone, WidgetLayout.of(Placement.screen(Anchor.TOP_LEFT, 90, 40)));
        frame(null);
        assertEquals(90, hud.drawnRects().get(under).x(), "it hangs on where the player put that card");
    }

    @Test
    void aCardUnderOneThatTakesTurnsHangsUnderTheSharedPlace() {
        Id place = Id.of("test.run");
        Id under = Id.of("test.under");
        hud.add(text(place, Placement.screen(Anchor.TOP_LEFT, 8, 8)).build());
        hud.add(text(Id.of("test.boss"), Placement.screen(Anchor.TOP_LEFT, 8, 8)).takesTurns("test.run", 9).build());
        hud.add(text(under, Placement.below(Id.of("test.boss"), 4)).build());
        frame(null);
        assertEquals(8 + hud.drawnRects().get(under).height() + 4, hud.drawnRects().get(under).y());
        assertEquals(8, hud.drawnRects().get(under).x());
    }

    private static HudWidget.Builder text(Id id, Placement at) {
        return HudWidget.builder(id.value()).placement(at).show(io.github.maltenn.skyblockultimate.api.hud.Show.ALWAYS)
                .content(v -> Element.text("Card"));
    }

    /** Shown or hidden is all the player chose: a later version may give the card another place. */
    @Test
    void aSwitchedCardFollowsItsDefaultPlace() {
        Id id = Id.of("test.moved");
        var old = hud.add(text(id, Placement.screen(Anchor.TOP_LEFT, 8, 8)).hiddenByDefault().build());
        layout.put(null, id, hud.defaultLayout(id).withHidden(false));
        frame(null);
        assertEquals(8, hud.drawnRects().get(id).x());
        old.close();
        hud.add(text(id, Placement.screen(Anchor.TOP_LEFT, 90, 40)).hiddenByDefault().build());
        frame(null);
        assertEquals(90, hud.drawnRects().get(id).x());
    }

    /** With the first card of the right column away the next one keeps the column's margin. */
    @Test
    void aCardUnderAHiddenFirstOneKeepsTheRightMargin() {
        Id top = Id.of("test.top");
        Id under = Id.of("test.under");
        hud.add(text(top, Placement.screen(Anchor.TOP_RIGHT, -8, 8)).build());
        hud.add(text(under, Placement.below(top, 4)).build());
        frame(null);
        float edge = hud.drawnRects().get(top).right();
        assertEquals(edge, hud.drawnRects().get(under).right());
        layout.put(null, top, hud.defaultLayout(top).withHidden(true));
        frame(null);
        assertEquals(edge, hud.drawnRects().get(under).right());
        // The same when the player placed the hidden one.
        layout.put(null, top, WidgetLayout.of(Placement.screen(Anchor.TOP_RIGHT, -20, 30)).withHidden(true));
        frame(null);
        assertEquals(380, hud.drawnRects().get(under).right());
    }

    private static HudWidget words(String id, String words) {
        return HudWidget.builder(id).name(words).placement(Placement.screen(Anchor.TOP_LEFT, 10, 10))
                .content(v -> Element.text(words)).build();
    }

    @Test
    void aClickThatFailsIsReportedAndCountsAsAClick() {
        hud.add(HudWidget.builder("test.broken").content(v -> Element.text("x"))
                .onClick(() -> { throw new IllegalStateException("no page"); }).build());
        hud.add(words("test.plain", "y"));
        frame(null);
        assertTrue(hud.click(Id.of("test.broken")));
        assertEquals(List.of("test.broken: no page"), errors);
        assertFalse(hud.click(Id.of("test.plain")));
        assertFalse(hud.click(Id.of("test.gone")));
        assertTrue(frame(null).toString().contains("text x"), "the card stays");
    }

    @Test
    void anActivitySignalThatFailsIsReportedAndTheCardStillWorks() {
        hud.add(HudWidget.builder("test.signal").content(v -> Element.text("x"))
                .happening(v -> { throw new IllegalStateException("no signal"); }).build());
        assertTrue(frame(null).toString().contains("text x"));
        assertEquals(List.of("test.signal: no signal"), errors);
        assertFalse(hud.happening(Id.of("test.signal")));
    }

    @Test
    void whoAsksToKnowIsToldWhenACardComesAndGoes() {
        var seen = new ArrayList<Boolean>();
        var purse = values.publish(PURSE);
        hud.add(purseWidget(), seen::add);
        hud.add(words("test.deaf", "x"), shown -> { throw new IllegalStateException("not now"); });
        frame(null);
        assertEquals(List.of(), seen, "nothing to show yet");
        purse.set(5L);
        frame(null);
        frame(null);
        layout.put(null, Id.of("test.purse"), hud.defaultLayout(Id.of("test.purse")).withHidden(true));
        frame(null);
        assertEquals(List.of(true, false), seen);
        assertEquals(List.of("test.deaf: not now"), errors, "told once, and its failure stops nobody");
    }

    @Test
    void sampleValuesLieOverTheRealOnesOnlyForTheCardsOnShow() {
        values.publish(PURSE).set(7L);
        hud.add(purseWidget());
        hud.add(HudWidget.builder("test.other").content(v -> Element.text("Other " + v.get(PURSE).orElseThrow()))
                .preview(PURSE, 99L).build());
        hud.preview(java.util.Set.of(Id.of("test.purse")));
        String calls = frame(null).toString();
        assertTrue(calls.contains("Purse 12345") && calls.contains("Other 7"), calls);
        hud.preview(java.util.Set.of());
        assertTrue(frame(null).toString().contains("Purse 7"));
    }

    @Test
    void wakingBringsAnIdleCardBack() {
        var clock = new io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock();
        clock.setReducedMotion(true);
        hud = withClock(clock);
        Id one = Id.of("test.one");
        Id two = Id.of("test.two");
        hud.add(words("test.one", "one"));
        hud.add(words("test.two", "two"));
        run(hud, clock, space, (HudWidget.IDLE_SECONDS + 1) * 1000);
        assertTrue(hud.drawnRects().isEmpty());
        hud.wake(java.util.Set.of(two));
        frame(null);
        assertEquals(java.util.Set.of(two), hud.drawnRects().keySet());
        hud.wake();
        frame(null);
        assertEquals(java.util.Set.of(one, two), hud.drawnRects().keySet());
    }

    @Test
    void theShareOfTheScreenCountsEachCardAtItsSize() {
        assertEquals(0, hud.coverage(), "before the first frame");
        hud.add(words("test.ten", "0123456789"));
        frame(null);
        assertEquals(60 * 9 / (400f * 300), hud.coverage(), 1e-6);
        layout.put(null, Id.of("test.ten"), WidgetLayout.of(Placement.screen(Anchor.TOP_LEFT, 10, 10).withScale(2)));
        frame(null);
        assertEquals(4 * 60 * 9 / (400f * 300), hud.coverage(), 1e-6);
    }

    @Test
    void aCardStartsOnTheNextColumnWhenThePlaytestListIsFull() {
        var ids = new ArrayList<Id>();
        for (int i = 0; i < 5; i++) {
            ids.add(Id.of("test.c" + i));
            hud.add(HudWidget.builder("test.c" + i).content(v -> Element.column(0, java.util.Collections.nCopies(10,
                    (Element) Element.text("line")).toArray(new Element[0]))).build());
        }
        hud.setFocus(ids);
        frame(null);
        var at = hud.drawnRects();
        for (Id id : ids) {
            assertTrue(at.get(id).bottom() <= 300, id + " " + at.get(id));
            for (Id other : ids) {
                assertTrue(id.equals(other) || !at.get(id).intersects(at.get(other)), id + " on " + other);
            }
        }
        assertTrue(at.get(ids.getLast()).x() > at.get(ids.getFirst()).x());
        assertEquals(at.get(ids.getFirst()).y(), at.values().stream().filter(r -> r.x() > at.get(ids.getFirst()).x())
                .findFirst().orElseThrow().y(), "at the top again");
    }

    @Test
    void cardsAtTheirOwnPlaceKeepOffTheGamesElements() {
        Id card = Id.of("test.card");
        hud.add(words("test.card", "0123456789"));
        var boss = new io.github.maltenn.skyblockultimate.api.ui.Rect(0, 0, 200, 40);
        var painter = new RecordingPainter();
        var vanilla = Map.of(io.github.maltenn.skyblockultimate.api.hud.VanillaElement.BOSS_BAR, boss);
        hud.frame(painter, space, vanilla, null);
        assertTrue(hud.drawnRects().get(card).intersects(boss), "nothing is showing there");
        hud.setKeepClear(vanilla.keySet());
        hud.frame(painter, space, vanilla, null);
        assertFalse(hud.drawnRects().get(card).intersects(boss), hud.drawnRects().toString());
    }

    @Test
    void newsStepsUnderABossBarItWouldLieOn() {
        Id news = Id.of("sbu.alert.toast");
        hud.add(HudWidget.builder("sbu.alert.toast").placement(Placement.screen(Anchor.TOP_RIGHT, -8, 8))
                .content(v -> Element.text("Jacob's Contest in 1m 00s, and a few words more")).build());
        var boss = new Rect(109, 3, 182, 14);
        var painter = new RecordingPainter();
        var vanilla = Map.of(VanillaElement.BOSS_BAR, boss);
        hud.frame(painter, space, vanilla, null);
        assertTrue(hud.drawnRects().get(news).intersects(boss), "no bar is showing: " + hud.drawnRects());
        hud.setKeepClear(vanilla.keySet());
        hud.frame(painter, space, vanilla, null);
        var at = hud.drawnRects().get(news);
        assertFalse(at.intersects(boss), at.toString());
        assertEquals(boss.bottom() + 4, at.y(), "right under the bar");
        assertEquals(392, at.right(), 0.01, "still at the right edge");
    }

    @Test
    void aPreviewCanBeAsWideAsItsStack() {
        Id id = Id.of("test.card");
        hud.add(HudWidget.builder("test.card").name("Card").content(v -> io.github.maltenn.skyblockultimate.api.ui.Ui.card(
                io.github.maltenn.skyblockultimate.api.ui.Ui.row("a", "1"))).build());
        float own = hud.previewSize(id).width();
        for (float width : new float[] {own - 10, own, own + 50}) {
            var out = new io.github.maltenn.skyblockultimate.core.ui.DrawList();
            hud.paintPreview(id, width, out);
            var painter = new RecordingPainter();
            out.replay(painter);
            float widest = 0;
            for (String c : painter.calls) if (c.startsWith("fill ")) widest = Math.max(widest, Float.parseFloat(c.split(" ")[2].split("x")[0]));
            assertEquals(Math.max(own, width), widest, 0.01, "asked for " + width);
        }
    }

    @Test
    void aContentThatCannotBePreviewedIsStillACardToGrab() {
        hud.add(HudWidget.builder("test.bad").name("Bad card").content(v -> { throw new IllegalStateException("no sample"); }).build());
        assertTrue(hud.previewSize(Id.of("test.bad")).width() >= 8 * 6);
        assertEquals(List.of("test.bad: no sample"), errors);
    }

    @Test
    void theOutlineOfThePlayersChoiceReachesEveryWord() {
        Element card = Element.column(0, Element.text("one"), new Element.Flow(true, List.of(Element.flex(Element.text("two")),
                new Element.Stack(List.of(Element.text("three")), Anchor.CENTER)), 0,
                io.github.maltenn.skyblockultimate.api.ui.Align.CENTER), new Element.Box(Element.text("four"),
                io.github.maltenn.skyblockultimate.api.ui.BoxStyle.NONE), Element.bar(0.5f, 10, 2));
        WidgetStyle outline = new WidgetStyle(null, null, null, TextShadow.OUTLINE);
        var node = new io.github.maltenn.skyblockultimate.core.ui.ElementLayout(new FixedWidthMeasurer());
        var out = new io.github.maltenn.skyblockultimate.core.ui.DrawList();
        node.paint(node.layout(HudRuntime.styled(card, outline), io.github.maltenn.skyblockultimate.core.ui.Constraints.UNBOUNDED), 0, 0,
                Themes.MODERN, out);
        var shadows = new java.util.LinkedHashMap<String, TextShadow>();
        out.replay(new io.github.maltenn.skyblockultimate.core.ui.Painter() {
            @Override public void fillRect(float x, float y, float w, float h, float r, int argb) { }
            @Override public void strokeRect(float x, float y, float w, float h, float line, float r, int argb) { }
            @Override public void text(String text, float x, float y, io.github.maltenn.skyblockultimate.core.ui.TextStyle style,
                    int argb, TextShadow shadow) { shadows.put(text, shadow); }
            @Override public void item(String item, float x, float y, float size) { }
            @Override public void pushClip(float x, float y, float w, float h) { }
            @Override public void popClip() { }
            @Override public void pushTransform(float x, float y, float scale) { }
            @Override public void popTransform() { }
        });
        assertEquals(java.util.Set.of("one", "two", "three", "four"), shadows.keySet());
        assertEquals(java.util.Set.of(TextShadow.OUTLINE), java.util.Set.copyOf(shadows.values()));
    }

    @Test
    void theLooksKeepEveryWordOfACard() {
        Id coins = Id.of("everyday.skill_tracker");
        Element.Box card = panel(io.github.maltenn.skyblockultimate.api.ui.Ui.row("Farming", "42"),
                Element.column(0, io.github.maltenn.skyblockultimate.api.ui.Ui.row("Per hour", "1.2M"),
                        io.github.maltenn.skyblockultimate.api.ui.Ui.line("Double drops")),
                Element.bar(0.5f, 60, 2));
        for (String name : List.of("ring", "number", "tiles", "bare", "line", "badge", "from an older version")) {
            CardLook look = CardLook.of(name);
            String open = ElementText.of(look.apply(card, coins, true));
            for (String word : List.of("Farming", "42", "Per hour", "1.2M", "Double drops")) {
                assertTrue(open.contains(word), name + " lost " + word + ": " + open);
            }
        }
        assertEquals(CardLook.BADGE, CardLook.of("from an older version"));
        String slim = ElementText.of(CardLook.of("line").apply(card, coins, false));
        assertTrue(slim.contains("Farming") && !slim.contains("Per hour"), slim);
    }

    @Test
    void aPlaceWhoseOwnCardIsOffStillStandsForTheCardsThere() {
        Id place = Id.of("test.run");
        Id boss = Id.of("test.boss");
        values.publish(BITS).set(1L);
        var run = hud.add(turn(place.value(), 0, PURSE, Placement.screen(Anchor.TOP_LEFT, 8, 8)));
        hud.add(turn(boss.value(), 9, BITS, Placement.screen(Anchor.TOP_LEFT, 8, 8)));
        run.close(); // its feature is switched off in the settings
        frame(null);
        assertEquals(List.of(boss, place), hud.widgets());
        assertEquals(place, hud.place(boss));
        var editor = new io.github.maltenn.skyblockultimate.core.hud.editor.HudEditor(layout, hud, id -> { });
        editor.setScreen(400, 300, 2, Map.of());
        assertTrue(editor.onCanvas(place));
        editor.select(boss);
        editor.nudge(50, 0);
        frame(null);
        assertEquals(58, hud.drawnRects().get(boss).x(), "the card moves with its place");
    }
}
