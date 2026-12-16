package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.core.alert.ClientOutput;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.sounds.SoundEvents;

/**
 * Alert output to the player only: a line in their own chat, a sound played on their client.
 * Nothing is sent to the server.
 */
final class PlayerOutput implements ClientOutput {
    @Override
    public void chat(String text) {
        var player = Minecraft.getInstance().player;
        if (player != null) {
            player.sendSystemMessage(Component.literal(text));
        }
    }

    @Override
    public void chat(String text, String hover) {
        var player = Minecraft.getInstance().player;
        if (player != null) {
            player.sendSystemMessage(Component.literal(text).withStyle(style ->
                    style.withHoverEvent(new HoverEvent.ShowText(Component.literal(hover)))));
        }
    }

    @Override
    public void sound(Alerts.Sound sound) {
        // 26.4: forUI takes a sound holder, pitch and volume.
        var manager = Minecraft.getInstance().getSoundManager();
        switch (sound) {
            case PING -> manager.play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING, 2.0f, 1.0f));
            case LEVEL_UP -> manager.play(SimpleSoundInstance.forUI(Holder.direct(SoundEvents.PLAYER_LEVELUP), 1.0f, 1.0f));
            case BELL -> manager.play(SimpleSoundInstance.forUI(Holder.direct(SoundEvents.BELL_BLOCK), 1.0f, 1.0f));
            case RARE -> manager.play(SimpleSoundInstance.forUI(Holder.direct(SoundEvents.BELL_BLOCK), 1.5f, 1.0f));
            case WARNING -> manager.play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASS, 0.6f, 1.0f));
        }
    }
}
