package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.core.command.CommandAliasRegistry;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PartyCommandsTest {
    @TempDir Path folder;
    private ReplayHarness game;
    private CommandAliasRegistry aliases;

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, Instant::now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        aliases = game.services().commandAliases();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private String sent(String name, String rest) {
        return aliases.replace(name, rest).orElse("");
    }

    @Test
    void oneShortCommandIsOneFullCommand() {
        assertEquals("party kick Steve", sent("pk", " Steve"));
        assertEquals("party promote Steve", sent("pp", " Steve"));
        assertEquals("party transfer Steve", sent("pt", "  Steve "));
        assertEquals("party warp", sent("pw", ""));
        assertEquals("party kickoffline", sent("pko", ""));
        assertEquals("party disband", sent("pd", ""));
    }

    @Test
    void anythingElseStaysAsTyped() {
        assertEquals("", sent("pt", ""), "Hypixel's playtime");
        assertEquals("", sent("pk", ""));
        assertEquals("", sent("pk", " Steve too slow"), "a reason would be a second message");
        assertEquals("", sent("pk", " not-a-name"));
        assertEquals("", sent("pw", " now"));
        assertEquals("", sent("pd", " Steve"));
        assertEquals("party kick <player>", aliases.names().get("pk"));
    }

    @Test
    void theLastLeaderGetsThePartyBack() {
        assertEquals("", sent("rpt", ""));
        assertEquals("Nobody gave you this party", game.session().values()
                .get(io.github.maltenn.skyblockultimate.api.Id.of("sbu.alert.line")).orElseThrow());
        chat("The party was transferred to [MVP+] Throwpo by [MVP+] CalMWolfs");
        assertEquals("party transfer CalMWolfs", sent("rpt", ""));
        game.warp("mini2", "garden", "Apple", "id-1");
        assertEquals("party transfer CalMWolfs", sent("rpt", ""));
        chat("[MVP+] CalMWolfs has left the party.");
        assertEquals("", sent("rpt", ""));
    }

    @Test
    void aPartyThatEndsForgetsIt() {
        chat("[MVP+] Alex has promoted [VIP] Bob to Party Leader");
        assertEquals("party transfer Alex", sent("rpt", ""));
        chat("The party was transferred to [MVP+] CalMWolfs because [MVP+] Throwpo left");
        assertEquals("", sent("rpt", ""));
        chat("The party was transferred to Bob by Alex");
        chat("[MVP+] Throwpo has disbanded the party!");
        assertEquals("", sent("rpt", ""));
    }
}
