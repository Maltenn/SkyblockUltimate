package io.github.maltenn.skyblockultimate.platform.ui;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.features.dungeons.ChestClose;
import io.github.maltenn.skyblockultimate.platform.SwallowedKey;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

class ChestCloserTest {
    @Test
    void onlyAPlainChest() {
        assertTrue(ChestCloser.secret(Component.literal("Chest")));
        assertTrue(ChestCloser.secret(Component.literal("Large Chest")));
        assertTrue(ChestCloser.secret(Component.translatable("container.chest")));
        assertTrue(ChestCloser.secret(Component.translatable("container.chestDouble")));
        for (String other : new String[] {"Wood Chest", "Obsidian Chest", "Ender Chest", "Spirit Leap", ""}) {
            assertFalse(ChestCloser.secret(Component.literal(other)), other);
        }
        assertFalse(ChestCloser.secret(Component.translatable("container.enderchest")));
    }

    @Test
    void theKeyThatClosedDoesNothingElseWhileHeld() {
        int release = 0, repeat = -1, t = 20, w = 26;
        ChestCloser.closed(t, false);
        assertTrue(SwallowedKey.GAME.repeat(repeat, t), "or it opens the chat");
        assertFalse(SwallowedKey.GAME.repeat(release, t));
        ChestCloser.closed(w, true);
        assertFalse(SwallowedKey.GAME.repeat(repeat, w), "the player walks on");
    }

    @Test
    void aHeldKeyNeverCloses() {
        for (String keys : new String[] {ChestClose.MOVEMENT, ChestClose.ANY}) {
            assertTrue(ChestCloser.closes(keys, false, true, false));
            assertFalse(ChestCloser.closes(keys, true, true, false));
            assertFalse(ChestCloser.closes(keys, false, false, true), "the game keeps its own keys");
        }
        assertFalse(ChestCloser.closes(ChestClose.MOVEMENT, false, false, false));
        assertTrue(ChestCloser.closes(ChestClose.ANY, false, false, false));
    }
}
