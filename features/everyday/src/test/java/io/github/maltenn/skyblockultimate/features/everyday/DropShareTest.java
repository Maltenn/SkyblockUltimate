package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.text.TextInputs;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.Test;

class DropShareTest {
    @Test
    void rejectsSignsPartialTokensExpiredAndLongMessages(@TempDir Path dir) {
        var game = ReplayHarness.withServices(dir, () -> Instant.EPOCH, new ModuleDescriptor[0]);
        var settings = game.kernel().settings();
        var share = new DropShare(settings, () -> Instant.EPOCH, game.services().triggers());
        var token = new TextInputs.Input(TextInputs.Kind.CHAT, "!drop", List.of(), -1);
        share.remember(Map.of("item", "Rat"), -300001);
        assertTrue(share.hint(token).orElseThrow().replacement().isEmpty());
        share.remember(Map.of("item", "Rat"), 0);
        assertTrue(share.hint(new TextInputs.Input(TextInputs.Kind.SIGN, "!drop", List.of(), 0)).isEmpty());
        assertTrue(share.hint(new TextInputs.Input(TextInputs.Kind.CHAT, "!drop now", List.of(), -1)).isEmpty());
        settings.set(ChatAlerts.SHARE_TEXT, "{item}".repeat(85));
        assertTrue(share.hint(token).orElseThrow().replacement().isEmpty());
    }
}
