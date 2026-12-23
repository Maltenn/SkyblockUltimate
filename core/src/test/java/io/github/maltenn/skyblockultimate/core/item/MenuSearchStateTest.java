package io.github.maltenn.skyblockultimate.core.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MenuSearchStateTest {
    @Test
    void typingNeedsFocusAndBackspaceRemovesWords() {
        MenuSearchState state = new MenuSearchState();
        assertFalse(state.type('a'));
        state.focus(true);
        "hyperion sword".codePoints().forEach(state::type);
        assertEquals("hyperion sword", state.text());
        assertFalse(state.search().isEmpty());
        state.backspace(true);
        assertEquals("hyperion ", state.text());
        state.backspace(false);
        assertEquals("hyperion", state.text());
        assertFalse(state.type('\n'));
    }

    @Test
    void queryKeptBetweenMenusThenCleared() {
        MenuSearchState state = new MenuSearchState();
        state.focus(true);
        state.set("cake");
        state.menuClosed(0, 10);
        assertFalse(state.focused());
        state.menuClosed(5_000_000_000L, 10);
        assertEquals("cake", state.text());
        state.menuOpen();
        state.menuClosed(20_000_000_000L, 10);
        assertEquals("cake", state.text(), "the timer restarts after a menu was open");
        state.menuClosed(30_000_000_000L, 10);
        assertTrue(state.text().isEmpty());
    }

    @Test
    void shownWordsWaitForTheirMenuEvenWhenNoneAreKept() {
        MenuSearchState state = new MenuSearchState();
        state.show("aotv");
        state.menuClosed(0, 0);
        state.menuClosed(1_000_000_000L, 0);
        assertEquals("aotv", state.text(), "the page is still on its way");
        state.menuOpen();
        state.menuClosed(2_000_000_000L, 0);
        assertTrue(state.text().isEmpty());
        state.show("aotv");
        state.menuClosed(10_000_000_000L, 0);
        state.menuClosed(15_000_000_000L, 0);
        assertTrue(state.text().isEmpty(), "no menu came");
    }
}
