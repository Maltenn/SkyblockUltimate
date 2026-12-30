package io.github.maltenn.skyblockultimate.platform.capture;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

class GameTextsLeadColorTest {
    @Test
    void firstVisibleCharacterWins() {
        var red = Component.literal("Livid").withStyle(ChatFormatting.RED);
        assertEquals(0xff5555, GameTexts.leadColor(Component.literal(" ").append(red)).orElseThrow());
        assertTrue(GameTexts.leadColor(Component.literal("x").append(red)).isEmpty());
        assertEquals(0x55ffff, GameTexts.leadColor(Component.literal(" §B§l Livid")).orElseThrow());
        assertTrue(GameTexts.leadColor(Component.literal("§c§rLivid")).isEmpty());
        assertEquals(0x5555ff, GameTexts.leadColor(Component.literal("§e\ue07b§9\ue073 §9§lLivid")).orElseThrow());
        assertTrue(GameTexts.leadColor(Component.literal(" §")).isEmpty());
        assertTrue(GameTexts.leadColor(null).isEmpty());
    }
}
