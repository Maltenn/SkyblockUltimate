package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.core.diagnostics.NarratorHint;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.NarratorStatus;
import net.minecraft.client.input.InputQuirks;
import net.minecraft.sounds.SoundSource;

/** Reads the narrator and the two sliders that can mute it. */
final class NarratorLook {
    private NarratorLook() {}

    static Optional<String> muted() {
        var client = Minecraft.getInstance();
        var options = client.options;
        return NarratorHint.of(options.narrator().get() != NarratorStatus.OFF && client.getNarrator().isActive(),
                options.getSoundSourceVolume(SoundSource.VOICE), options.getSoundSourceVolume(SoundSource.MASTER),
                options.narratorHotkey().get(), InputQuirks.REPLACE_CTRL_KEY_WITH_CMD_KEY);
    }
}
