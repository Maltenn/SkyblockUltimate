package io.github.maltenn.skyblockultimate.testkit;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.core.alert.ClientOutput;
import io.github.maltenn.skyblockultimate.core.custom.RuleSpec;
import io.github.maltenn.skyblockultimate.domain.fact.FactQueue;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** In the game a chat line of the mod goes the same way as one of the server, and is captured with them. */
class OwnChatLineTest {
    @TempDir
    Path folder;

    @Test
    void aRuleThatWritesTheLineItSawRunsOnceAndTryingItStartsNothing() {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH);
        var queue = new FactQueue();
        var written = new ArrayList<String>();
        game.services().alerts().setOutput(new ClientOutput() {
            @Override
            public void chat(String text) {
                written.add(text);
                if (written.size() < 100) queue.offer(new Facts.Chat(GameText.of(text), false));
            }

            @Override
            public void sound(Alerts.Sound sound) {
            }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        var rule = RuleSpec.parse("drop", "chat \"RARE DROP!\" do chat \"{message}\" cooldown 60");
        game.services().custom().putRule(rule);
        game.services().custom().attempt(rule, Map.of("message", "RARE DROP!"), sound -> { });
        queue.drain(game::accept);
        assertEquals(List.of("[SBU] RARE DROP!"), written);
        written.clear();
        // No wait: each line of the server starts it, its own never.
        game.services().custom().putRule(RuleSpec.parse("drop", "chat \"RARE DROP!\" do chat \"{message}\""));
        queue.offer(new Facts.Chat(GameText.of("RARE DROP! Ink Wand"), false));
        queue.drain(game::accept);
        assertEquals(List.of("[SBU] RARE DROP! Ink Wand"), written);
    }
}
