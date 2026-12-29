package io.github.maltenn.skyblockultimate.core.keys;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.core.keys.ToolKeyPlan.Use;
import io.github.maltenn.skyblockultimate.core.keys.ToolKeyPresses.Action;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

class ToolKeyPressesTest {
    private static final Map<String, Action> BOUND = Map.of("a", Action.LEFT, "space", Action.BREAK);
    private final ToolKeyPresses<String> keys = new ToolKeyPresses<>();
    private boolean open = true;

    private boolean press(String key) {
        keys.pressed(key);
        return keys.take(key, BOUND, () -> open);
    }

    private boolean repeat(String key) {
        keys.repeated();
        return keys.take(key, BOUND, () -> open);
    }

    @Test
    void oneKeyIsOneActionForAsLongAsItIsHeld() {
        assertTrue(press("a"));
        assertTrue(keys.down(Action.LEFT));
        assertFalse(keys.down(Action.BREAK));
        assertTrue(repeat("a"));
        assertTrue(keys.down(Action.LEFT));
        keys.released("a");
        assertFalse(keys.down(Action.LEFT));
        assertTrue(keys.idle());
    }

    @Test
    void theKeyboardsRepeatsAreNoClicks() {
        press("space");
        for (int i = 0; i < 30; i++) assertTrue(repeat("space"));
        assertTrue(keys.click());
        assertFalse(keys.click());
        assertTrue(keys.down(Action.BREAK), "still held, as the game's own key would be");
    }

    @Test
    void otherKeysAndClosedGatesBelongToTheGame() {
        assertFalse(press("w"));
        open = false;
        assertFalse(press("a"));
        assertTrue(keys.idle());
        // Taking the tool up while the key is down does not change what it means.
        open = true;
        assertFalse(repeat("a"));
        assertFalse(keys.down(Action.LEFT));
        keys.released("a");
        assertTrue(press("a"));
    }

    /** Putting the tool away ends the action, and the held key does not fall back to its usual job. */
    @Test
    void anEndNeedsANewPress() {
        press("a");
        press("space");
        keys.end();
        assertFalse(keys.down(Action.LEFT));
        assertFalse(keys.click());
        open = false;
        assertTrue(repeat("a"), "kept from the game until it is let go");
        open = true;
        assertTrue(repeat("a"));
        assertFalse(keys.down(Action.LEFT));
        keys.released("a");
        assertFalse(keys.taken("a"));
        assertEquals(Set.of("space"), keys.taken());
        open = false;
        assertFalse(press("space"), "a new press is the game's again");
    }

    /** A combination that used the press up never lets it act a second time, not even through a repeat. */
    @Test
    void aPressUsedUpBeforeDoesNothing() {
        keys.pressed("a");
        assertFalse(repeat("a"));
        assertTrue(keys.idle());
    }

    @Test
    void aReleaseNobodyToldAboutIsNoticed() {
        press("a");
        press("space");
        keys.check(key -> key.equals("space"));
        assertFalse(keys.down(Action.LEFT));
        assertTrue(keys.down(Action.BREAK));
        assertFalse(keys.taken("a"));
    }

    /** Any order of events: nothing is down without a key that is down, and there is at most one click for each press. */
    @Test
    void nothingStaysDownWhateverHappens() {
        var random = new Random(7);
        var down = new TreeSet<String>();
        int presses = 0, clicks = 0;
        for (int i = 0; i < 200_000; i++) {
            String key = List.of("a", "space", "w").get(random.nextInt(3));
            switch (random.nextInt(6)) {
                case 0 -> {
                    if (down.add(key)) {
                        if (press(key) && key.equals("space")) presses++;
                    } else {
                        repeat(key);
                    }
                }
                case 1 -> {
                    down.remove(key);
                    keys.released(key);
                }
                case 2 -> {
                    open = !open;
                    if (!open) keys.end();
                }
                case 3 -> keys.end();
                case 4 -> keys.check(down::contains);
                default -> {
                    if (keys.click()) clicks++;
                }
            }
            assertTrue(!keys.down(Action.LEFT) || down.contains("a"));
            assertTrue(!keys.down(Action.BREAK) || down.contains("space"));
            assertTrue(down.containsAll(keys.taken()));
            assertTrue(clicks <= presses);
        }
        down.forEach(keys::released);
        while (keys.click()) clicks++;
        assertTrue(keys.idle() && clicks <= presses && clicks > 100);
    }

    @Test
    void conflictsAreNamed() {
        var plan = ToolKeyPlan.of(Map.of(Action.JUMP, "x", Action.BREAK, "x", Action.LEFT, "space", Action.RIGHT, "d"));
        assertEquals(Map.of("space", Action.LEFT, "d", Action.RIGHT), plan.bound());
        assertEquals(Optional.of("Farming keys: X is set for jump and break. Such a key does nothing. Pick another one in Controls"),
                plan.clash(String::toUpperCase));
        assertEquals(Optional.of("With a farming tool in hand: Space walks left (not Jump, My key)"),
                plan.instead(List.of(new Use<>("space", "Jump"), new Use<>("space", "My key"), new Use<>("x", "Drop")),
                        key -> key.equals("space") ? "Space" : key));
        var quiet = ToolKeyPlan.of(Map.of(Action.LEFT, "a"));
        assertTrue(quiet.clash(Function.identity()).isEmpty());
        assertTrue(quiet.instead(List.of(), Function.identity()).isEmpty());
    }
}
