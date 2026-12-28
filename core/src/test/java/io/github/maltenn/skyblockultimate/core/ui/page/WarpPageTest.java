package io.github.maltenn.skyblockultimate.core.ui.page;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.command.WarpScreen.Island;
import io.github.maltenn.skyblockultimate.api.command.WarpScreen.Model;
import io.github.maltenn.skyblockultimate.api.command.WarpScreen.Warp;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.keys.WarpHold;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.RecordingPainter;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.WithoutMouse;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.Modifiers;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiRoot;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class WarpPageTest {
    private final List<String> favorites = new ArrayList<>();
    private final List<String> recent = new ArrayList<>(List.of("forge"));
    private final List<String> sent = new ArrayList<>();
    private final List<String> told = new ArrayList<>();
    private final WarpHold hold = new WarpHold();
    private Optional<String> mob = Optional.empty();
    private boolean connected = true;
    private boolean known = true;
    private int closed;
    private String start = "";
    private WarpPage page;
    private UiRoot root;

    private static Warp warp(String words, String label, String name, Boolean open, String note) {
        var all = List.of(words.split(" "));
        return new Warp(all.getFirst(), all, label, name, "minecraft:stone", Optional.ofNullable(open), note);
    }

    private static final List<Island> ISLANDS = List.of(
            new Island("the_end", 1, "The End", "The End", List.of(warp("end", "The End", "The End", true, ""),
                    warp("void sepulture", "Void", "Void Sepulture", false, "recipe at Enderman Slayer 4 · MVP+"))),
            new Island("dwarven_mines", 1, "Dwarven Mines", "Dwarven", List.of(
                    warp("dwarves mines", "Dwarven Mines", "Dwarven Mines", true, ""),
                    warp("forge", "Forge", "Forge", true, ""))),
            new Island("hub", 2, "Hub", "Hub", List.of(warp("hub village", "Hub", "Hub", null, ""),
                    warp("crypt crypts", "Crypts", "Crypts", true, ""), warp("castle", "Castle", "Castle", true, ""),
                    warp("carnival", "Carnival", "Carnival", null, "Only while the Carnival is on"))),
            new Island("garden", 2, "The Garden", "Garden", List.of(warp("garden", "The Garden", "The Garden", false,
                    "Opens at SkyBlock Level 5"))));

    private final Model model = new Model() {
        public List<Island> islands() { return ISLANDS; }
        public boolean accessKnown() { return known; }
        public List<String> favorites() { return List.copyOf(favorites); }
        public void favorite(String word, boolean on) {
            if (on) favorites.add(word);
            else favorites.remove(word);
        }
        public List<String> recent() { return List.copyOf(recent); }
        public String search() { return start; }
        public String here() { return "garden"; }
        public double facing() { return 90; }
        public void sent(String word) { told.add(word); }
    };

    @BeforeEach
    void open() {
        page = new WarpPage(model, (word, ask) -> {
            if (hold.stop("warp " + word, mob, 0)) {
                ask.accept("Yeti cocooned · press again to warp");
                return false;
            }
            sent.add(word);
            return connected;
        });
        page.onSent(() -> closed++);
        var clock = new AnimationClock();
        clock.setReducedMotion(true);
        root = new UiRoot(page, new UiContext(new FixedWidthMeasurer(5, 9), Themes.blocky(Themes.MODERN), clock, new Clipboard.Memory()));
        root.resize(new Rect(0, 0, 480, 270));
        root.focus(page.first());
        draw();
    }

    private List<String> draw() {
        var painter = new RecordingPainter();
        root.render(painter);
        return painter.calls;
    }

    private boolean says(String text) {
        return draw().stream().anyMatch(call -> call.startsWith("text " + text));
    }

    /** The one on the picture, not the shortcut at the top. */
    private Component at(String label) {
        return page.children().stream().filter(c -> c.label().equals(label)).reduce((_, last) -> last).orElseThrow();
    }

    private void click(Component c, int button) {
        draw();
        var event = new PointerEvent(c.bounds().centerX(), c.bounds().centerY(), button, 0);
        root.pointerMove(new PointerEvent(event.x(), event.y(), -1, 0));
        root.pointerDown(event);
        root.pointerUp(event);
        draw();
    }

    private void type(String text) {
        text.codePoints().forEach(root::typed);
        draw();
    }

    private void key(Key key) {
        root.key(new KeyEvent(key, Modifiers.NONE));
        draw();
    }

    @Test
    void oneClickSendsOneWarpAndNothingAfterIt() {
        click(at("Crypts, Hub"), PointerEvent.LEFT);
        assertEquals(List.of("crypt"), sent);
        assertEquals(List.of("crypt"), told);
        assertEquals(1, closed);
        click(at("Crypts, Hub"), PointerEvent.LEFT);
        click(at("Hub"), PointerEvent.LEFT);
        key(Key.ENTER);
        assertEquals(List.of("crypt"), sent, "the screen is on its way out");
    }

    @Test
    void whatDidNotLeaveKeepsTheScreen() {
        connected = false;
        click(at("Hub"), PointerEvent.LEFT);
        assertEquals(List.of("hub"), sent);
        assertEquals(List.of(), told);
        assertEquals(0, closed);
        assertTrue(says("Not sent. Try again in a moment"));
        connected = true;
        click(at("Hub"), PointerEvent.LEFT);
        assertEquals(1, closed);
    }

    @Test
    void aLockedWarpSaysWhyAndGoesOnTheSecondPress() {
        var locked = at("Void Sepulture, The End");
        assertEquals("Locked · recipe at Enderman Slayer 4 · MVP+", locked.valueText());
        root.pointerMove(new PointerEvent(locked.bounds().centerX(), locked.bounds().centerY(), -1, 0));
        assertTrue(says("Locked · recipe at Enderman Slayer 4 · MVP+"));
        click(locked, PointerEvent.LEFT);
        assertEquals(List.of(), sent);
        assertTrue(says("Locked when last seen. Press again to try anyway"));
        click(at("The Garden"), PointerEvent.LEFT);
        assertEquals(List.of(), sent, "another locked one asks for itself");
        click(locked, PointerEvent.LEFT);
        click(locked, PointerEvent.LEFT);
        assertEquals(List.of("void"), sent);
    }

    /** As a screen passes the key on: once for the press, then while it stays down. */
    private void hold(Key key) {
        key(key);
        for (int i = 0; i < 5; i++) if (!root.heldPress(key)) key(key);
    }

    @Test
    void aHeldKeyIsOnePress() {
        for (Key key : List.of(Key.SPACE, Key.ENTER)) {
            root.focus(at("Void Sepulture, The End"));
            hold(key);
            assertEquals(List.of(), sent, key + " held asks and stays there");
            assertTrue(says("Locked when last seen. Press again to try anyway"));
            type("x"); // starts over
        }
        root.focus(at("Void Sepulture, The End"));
        key(Key.SPACE);
        key(Key.SPACE);
        assertEquals(List.of("void"), sent, "pressed twice it goes");
    }

    @Test
    void whatWouldBeLeftBehindIsSaidOnThePage() {
        mob = Optional.of("Yeti");
        click(at("Hub"), PointerEvent.LEFT);
        assertEquals(List.of(), sent);
        assertEquals(0, closed);
        assertTrue(says("Yeti cocooned · press again to warp"));
        assertEquals("Yeti cocooned · press again to warp", at("Hub").valueText());
        click(at("Hub"), PointerEvent.LEFT);
        assertEquals(List.of("hub"), sent);
    }

    @Test
    void aLockedWarpIsNotAskedAboutTwice() {
        mob = Optional.of("Yeti");
        var locked = at("Void Sepulture, The End");
        click(locked, PointerEvent.LEFT);
        assertTrue(says("Locked when last seen. Press again to try anyway"));
        click(locked, PointerEvent.LEFT);
        assertTrue(says("Yeti cocooned · press again to warp"));
        click(locked, PointerEvent.LEFT);
        assertEquals(List.of("void"), sent);
    }

    @Test
    void theAnswerGoesWhenTheKeyboardMovesOn() {
        root.focus(at("Void Sepulture, The End"));
        key(Key.ENTER);
        root.focus(at("Castle, Hub"));
        assertFalse(says("Locked when last seen"));
        assertTrue(says("Castle · Hub"));
    }

    @Test
    void unknownIsNotLocked() {
        assertEquals("Only while the Carnival is on", at("Carnival, Hub").valueText());
        assertEquals("", at("Hub").valueText());
        click(at("Carnival, Hub"), PointerEvent.LEFT);
        assertEquals(List.of("carnival"), sent);
    }

    @Test
    void typingFindsAndEnterTakesTheBestMatch() {
        key(Key.ENTER);
        assertEquals(List.of(), sent, "nothing typed, nothing chosen");
        type("cryp");
        assertEquals("Warps, Enter goes to Crypts, Hub", page.label());
        assertTrue(says("Crypts · Hub"));
        key(Key.ENTER);
        assertEquals(List.of("crypt"), sent);
    }

    @Test
    void aSearchFadesTheIconsButKeepsThem() {
        long before = draw().stream().filter(call -> call.startsWith("item ")).count();
        assertTrue(before >= ISLANDS.size());
        type("cast");
        assertEquals(before, draw().stream().filter(call -> call.startsWith("item ")).count());
    }

    @Test
    void theSearchKnowsEveryNameAndPrefersWhatIsOpen() {
        type("village");
        assertEquals("Warps, Enter goes to Hub", page.label());
        for (int i = 0; i < 7; i++) key(Key.BACKSPACE);
        assertEquals("Warps", page.label());
        type("mines");
        assertEquals("Warps, Enter goes to Dwarven Mines", page.label());
        for (int i = 0; i < 5; i++) key(Key.BACKSPACE);
        type("g");
        assertNotEquals("Warps, Enter goes to The Garden", page.label(), "it is locked, others with that letter are not");
        type("arden");
        assertEquals("Warps, Enter goes to The Garden", page.label(), "typed in full it is what was meant");
        key(Key.ENTER);
        assertTrue(says("Locked when last seen"));
        key(Key.ENTER);
        assertEquals(List.of("garden"), sent);
    }

    @Test
    void nothingFits() {
        type("zzz");
        assertTrue(says("No warp fits"));
        key(Key.ENTER);
        assertEquals(List.of(), sent);
    }

    @Test
    void favoritesStandAtTheTopBeforeTheLastOnes() {
        assertEquals("used before", page.children().get(1).valueText());
        click(at("Castle, Hub"), PointerEvent.RIGHT);
        assertEquals(List.of("castle"), favorites);
        assertEquals(List.of(), sent);
        var top = page.children().subList(1, 3);
        assertEquals(List.of("Castle, Hub", "Forge, Dwarven Mines"), top.stream().map(Component::label).toList());
        assertEquals("favorite", top.getFirst().valueText());
        click(top.getFirst(), PointerEvent.RIGHT);
        assertEquals(List.of(), favorites);
        assertSame(page.first(), root.focused(), "the button is gone, the keyboard is not");
        click(page.children().get(1), PointerEvent.LEFT);
        assertEquals(List.of("forge"), sent);
    }

    @Test
    void theWholePageWorksFromTheKeyboard() {
        key(Key.DOWN);
        assertEquals("The End", root.focused().label());
        key(Key.RIGHT);
        assertEquals("Void Sepulture, The End", root.focused().label());
        key(Key.LEFT);
        key(Key.DOWN);
        assertTrue(root.focused().label().contains("Hub"), root.focused().label());
        key(Key.PLUS);
        assertEquals(1, favorites.size());
        key(Key.MINUS);
        assertEquals(List.of(), favorites);
        type("fo");
        assertSame(page.first(), root.focused(), "typing goes to the search from anywhere");
        key(Key.DOWN);
        assertEquals("Forge, Dwarven Mines", root.focused().label());
        key(Key.SPACE);
        assertEquals(List.of("forge"), sent);
        WithoutMouse.check(root);
    }

    @Test
    void theCommandCanBringTheSearch() {
        start = "castle";
        open();
        assertEquals("Warps, Enter goes to Castle, Hub", page.label());
    }

    @Test
    void saysHowToLearnWhatIsLocked() {
        assertTrue(says("Type to search · right-click keeps a warp at the top"));
        known = false;
        open();
        assertTrue(says("Type to search · open Fast Travel once to see what is locked"));
    }
}
