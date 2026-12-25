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
import net.minecraft.ChatFormatting;
import io.github.maltenn.skyblockultimate.platform.ui.Narration;
import net.minecraft.client.Minecraft;
import org.lwjgl.sdl.SDLVideo;
import net.minecraft.core.Holder;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ClickEvent;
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
    public void button(String text, String button, String command) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        player.sendSystemMessage(Component.literal(text + " ").append(Component.literal("[" + button + "]")
                .withStyle(style -> style.withColor(ChatFormatting.AQUA)
                        .withClickEvent(new ClickEvent.RunCommand(command))
                        .withHoverEvent(new HoverEvent.ShowText(Component.literal("Click to do it"))))));
    }

    @Override
    public void sound(Alerts.Sound sound) {
        play(SoundChoice.of(sound), 1, null);
    }

    @Override
    public void say(String text) {
        Narration.say(text);
    }

    @Override
    public void attention() {
        var client = Minecraft.getInstance();
        // Minecraft 26.4 windows are SDL's. A system that cannot flash returns false, and nothing is lost.
        if (!client.isWindowActive()) SDLVideo.SDL_FlashWindow(client.getWindow().handle(), SDLVideo.SDL_FLASH_UNTIL_FOCUSED);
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
        if (choice.kind() == SoundChoice.Kind.NONE) return true;
        if (choice.kind() == SoundChoice.Kind.FILE) {
            return files.play(file, uiVolume(client, volume), choice.pitch(), started, failed);
        }
        var instance = instance(choice, volume);
        if (instance == null) return false;
        client.getSoundManager().play(instance);
        started.run();
        return true;
    }

    private SoundInstance preview;

    @Override
    public boolean preview(SoundChoice choice, double volume, Path file, Runnable failed) {
        var client = Minecraft.getInstance();
        if (choice.kind() == SoundChoice.Kind.FILE) {
            return files.preview(file, uiVolume(client, volume), choice.pitch(), failed);
        }
        preview = instance(choice, volume);
        if (preview == null) return false;
        client.getSoundManager().play(preview);
        return true;
    }

    @Override
    public void stopPreview() {
        if (preview != null) Minecraft.getInstance().getSoundManager().stop(preview);
        preview = null;
        files.stopPreview();
    }

    private static double uiVolume(Minecraft client, double volume) {
        return volume * client.options.getFinalSoundSourceVolume(SoundSource.UI);
    }

    /** A game sound or one of our cues; null when the game has no such sound. */
    private static SoundInstance instance(SoundChoice choice, double volume) {
        float pitch = (float) choice.pitch();
        float level = (float) volume;
        if (choice.kind() == SoundChoice.Kind.GAME) {
            Identifier id = Identifier.tryParse(choice.name());
            if (id == null) return null;
            return BuiltInRegistries.SOUND_EVENT.get(id).map(event -> SimpleSoundInstance.forUI(event, pitch, level)).orElse(null);
        }
        return MenuSounds.moments() ? MenuSounds.cue(choice.cue().orElseThrow(), pitch, level)
                    : switch (choice.cue().orElseThrow()) {
                case PING -> SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING, 2 * pitch, level);
                case LEVEL_UP -> SimpleSoundInstance.forUI(Holder.direct(SoundEvents.PLAYER_LEVELUP), pitch, level);
                case BELL -> SimpleSoundInstance.forUI(Holder.direct(SoundEvents.BELL_BLOCK), pitch, level);
                case RARE, HUGE, MOB -> SimpleSoundInstance.forUI(Holder.direct(SoundEvents.BELL_BLOCK), 1.5f * pitch, level);
                case COINS -> SimpleSoundInstance.forUI(Holder.direct(SoundEvents.EXPERIENCE_ORB_PICKUP), pitch, level);
                case WARNING -> SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BASS, 0.6f * pitch, level);
            };
    }
}
