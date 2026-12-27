package io.github.maltenn.skyblockultimate.testkit;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.HelpOffers;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.core.alert.ChatLine;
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

    /** The two ways to a line with a button go around the alerts of the feature. */
    @Test
    void aLineWithAButtonSaysWhoOffersIt() {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH);
        var lines = new ArrayList<ChatLine>();
        game.services().alerts().setOutput(new ClientOutput() {
            @Override
            public void chat(String text) {
                throw new AssertionError("nobody wrote " + text);
            }

            @Override
            public void write(ChatLine line) {
                lines.add(line);
            }

            @Override
            public void sound(Alerts.Sound sound) {
            }
        });
        var owner = Id.of("garden.pests");
        var services = game.kernel().services();
        services.get(HelpOffers.class).open(owner).set(new HelpOffers.Fetch("COAL", 3), "3 Coal missing", 60_000);
        var commands = services.get(ModCommands.class);
        commands.add(owner, "kettle", input -> "");
        commands.offer(owner, "Kettle is hot", "Pour", "kettle", "now");
        game.services().custom().attempt(RuleSpec.parse("My drops", "chat \"x\" do chat \"Nice\""), Map.of(), sound -> { });
        assertEquals(List.of("garden.pests", "garden.pests", ""), lines.stream().map(ChatLine::feature).toList());
        assertEquals(List.of("", "", "My drops"), lines.stream().map(ChatLine::rule).toList());
        assertEquals("/sbu kettle now", lines.get(1).command());
    }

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
