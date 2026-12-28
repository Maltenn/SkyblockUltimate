package io.github.maltenn.skyblockultimate.core.item;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuKeys.Key;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MenuKeyRegistryTest {
    private static final Id OWNER = Id.of("test.owner");
    private static final Menu MENU = new Menu("unknown", "(1/2) Pets", Optional.empty(), 54, List.of());
    private final ClientThread thread = new ClientThread();
    private final List<String> failures = new ArrayList<>();
    private final MenuKeyRegistry keys = new MenuKeyRegistry(thread, (owner, what, error) -> failures.add(what));

    @BeforeEach
    void bind() {
        thread.bindToCurrentThread();
    }

    private static OptionalInt nextOnly(Key key, int slot) {
        return key == Key.NEXT_PAGE ? OptionalInt.of(slot) : OptionalInt.empty();
    }

    @Test
    void nobodyAnswersNoKeyIsOurs() {
        assertFalse(keys.choose(Key.NEXT_PAGE, MENU).ours());
        keys.answer(OWNER, (key, menu) -> OptionalInt.empty());
        assertFalse(keys.choose(Key.NEXT_PAGE, MENU).ours());
    }

    /** On the last page the key for "next" has nothing to click, and still must not start the game's own stepping. */
    @Test
    void theLastPageKeepsTheKey() {
        var handle = keys.answer(OWNER, (key, menu) -> nextOnly(key, 53));
        assertEquals(new MenuKeyRegistry.Choice(true, OptionalInt.of(53)), keys.choose(Key.NEXT_PAGE, MENU));
        assertEquals(new MenuKeyRegistry.Choice(true, OptionalInt.empty()), keys.choose(Key.PREVIOUS_PAGE, MENU));
        handle.close();
        handle.close();
        assertTrue(keys.isEmpty());
        assertFalse(keys.choose(Key.NEXT_PAGE, MENU).ours());
    }

    /** One press can never be two clicks: two answers count only when they are the same slot. */
    @Test
    void twoFeaturesMustAgree() {
        keys.answer(OWNER, (key, menu) -> nextOnly(key, 53));
        var same = keys.answer(OWNER, (key, menu) -> nextOnly(key, 53));
        assertEquals(OptionalInt.of(53), keys.choose(Key.NEXT_PAGE, MENU).slot());
        same.close();
        keys.answer(OWNER, (key, menu) -> nextOnly(key, 44));
        keys.answer(OWNER, (key, menu) -> nextOnly(key, 44));
        assertEquals(new MenuKeyRegistry.Choice(true, OptionalInt.empty()), keys.choose(Key.NEXT_PAGE, MENU));
    }

    @Test
    void aBrokenAnswerIsDropped() {
        keys.answer(OWNER, (key, menu) -> {
            throw new IllegalStateException("made up");
        });
        keys.answer(OWNER, (key, menu) -> nextOnly(key, 8));
        assertEquals(OptionalInt.of(8), keys.choose(Key.NEXT_PAGE, MENU).slot());
        assertEquals(OptionalInt.of(8), keys.choose(Key.NEXT_PAGE, MENU).slot());
        assertEquals(List.of("menu key"), failures);
    }
}
