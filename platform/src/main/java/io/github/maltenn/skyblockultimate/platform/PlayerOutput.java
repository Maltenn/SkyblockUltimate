package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import java.nio.file.Path;
import javax.sound.sampled.AudioSystem;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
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
        play(SoundChoice.of(sound), 1, null);
    }

    private final FilePlayer files = new FilePlayer(FabricLoader.getInstance().getConfigDir()
            .resolve(SkyblockUltimateClient.MOD_ID).resolve("sounds"),
            task -> Minecraft.getInstance().execute(task), AudioSystem::getClip);

    @Override public boolean filesAvailable() { return files.available(); }

    @Override
    public boolean play(SoundChoice choice, double volume, Path file) {
        return play(choice, volume, file, () -> {}, () -> {});
    }

    @Override
    public boolean play(SoundChoice choice, double volume, Path file, Runnable started, Runnable failed) {
        var client = Minecraft.getInstance();
        float pitch = (float) choice.pitch();
        float level = (float) volume;
        var manager = client.getSoundManager();
        switch (choice.kind()) {
            case NONE -> { return true; }
            case FILE -> {
                return files.play(file, volume * client.options.getFinalSoundSourceVolume(SoundSource.UI), pitch, started, failed);
            }
            case GAME -> {
                Identifier id = Identifier.tryParse(choice.name());
                if (id == null) return false;
                var event = BuiltInRegistries.SOUND_EVENT.get(id);
                if (event.isEmpty()) return false;
                manager.play(SimpleSoundInstance.forUI(event.get(), pitch, level));
            }
            case CUE -> manager.play(MenuSounds.moments() ? MenuSounds.cue(choice.cue().orElseThrow(), pitch, level)
                    : switch (choice.cue().orElseThrow()) {
                case PING -> SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING, 2 * pitch, level);
                case LEVEL_UP -> SimpleSoundInstance.forUI(Holder.direct(SoundEvents.PLAYER_LEVELUP), pitch, level);
                case BELL -> SimpleSoundInstance.forUI(Holder.direct(SoundEvents.BELL_BLOCK), pitch, level);
                case RARE, HUGE, MOB -> SimpleSoundInstance.forUI(Holder.direct(SoundEvents.BELL_BLOCK), 1.5f * pitch, level);
                case COINS -> SimpleSoundInstance.forUI(Holder.direct(SoundEvents.EXPERIENCE_ORB_PICKUP), pitch, level);
                case WARNING -> SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASS, 0.6f * pitch, level);
            });
        }
        started.run();
        return true;
    }
}
