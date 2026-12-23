package io.github.maltenn.skyblockultimate.bench;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.features.everyday.ChatConfirm;
import io.github.maltenn.skyblockultimate.features.world.HoppityCall;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HoppityPromptTest {
    @Test void onePingInEitherOrder(@TempDir Path folder) {
        String header = "✆ Hoppity ✆ ";
        String ring = "✆ RING...  [PICK UP]";
        for (var order : List.of(List.of(header, ring), List.of(ring, header))) {
            var modules = Stream.concat(new io.github.maltenn.skyblockultimate.features.everyday.GeneratedModule().modules().stream(),
                    new io.github.maltenn.skyblockultimate.features.world.GeneratedModule().modules().stream()).toArray(ModuleDescriptor[]::new);
            var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                    feature -> List.of("everyday.chat_confirm", "world.hoppity_call").contains(feature.id().value()), modules);
            game.kernel().settings().set(HoppityCall.SOUND, true);
            game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
            for (String line : order) game.accept(new Facts.Chat(GameText.of(line), false));
            game.accept(new Facts.Chat(GameText.of("✆ RING... RING...  [PICK UP]"), false));
            assertEquals("Hoppity", game.session().values().get(ChatConfirm.SUBJECT).orElseThrow());
            assertEquals(List.of("sound PING"), game.alerts());
            assertEquals(List.of(), game.errors());
        }
    }
}
