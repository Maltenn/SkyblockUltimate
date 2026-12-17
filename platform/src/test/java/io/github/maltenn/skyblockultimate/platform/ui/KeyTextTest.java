package io.github.maltenn.skyblockultimate.platform.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.input.KeyEvent;
import org.junit.jupiter.api.Test;

class KeyTextTest {
    @Test
    void searchUsesTheLayoutCharacterInsteadOfThePhysicalKey() {
        assertEquals('/', KeyText.typed(new KeyEvent(InputConstants.KEY_MINUS, '/', 0, false)));
        assertEquals('-', KeyText.typed(new KeyEvent(InputConstants.KEY_SLASH, '-', 0, false)));
    }

    @Test
    void lettersDigitsAndMarksType() {
        assertEquals('s', KeyText.typed('s', false));
        assertEquals('S', KeyText.typed('s', true));
        assertEquals('7', KeyText.typed('7', false));
        assertEquals(' ', KeyText.typed(' ', false));
        assertEquals('\'', KeyText.typed('\'', false));
        assertEquals('!', KeyText.typed('1', true));
        assertEquals('é', KeyText.typed('é', false)); // a layout's own letter
    }

    @Test
    void keysWithoutACharacterTypeNothing() {
        assertEquals(0, KeyText.typed(8, false)); // Backspace
        assertEquals(0, KeyText.typed(13, false)); // Enter
        assertEquals(0, KeyText.typed(27, false)); // Escape
        assertEquals(0, KeyText.typed(127, false)); // Delete
        assertEquals(0, KeyText.typed((1 << 30) | 61, false)); // F4
    }
}
