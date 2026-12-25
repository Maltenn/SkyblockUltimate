package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.command.ShareOffers.Next;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.core.command.ShareRegistry.Press;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class KuudraManaTest {
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private boolean sword = true;
    private final List<String> sent = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.services().setInventory(p -> sword && p.test(DaggerAdviceTest.item("END_STONE_SWORD")));
        game.services().shareOffers().setKey("G");
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("kuudra");
        game.accept(new Facts.PartyInfo(true, List.of()));
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void location(String mode) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
    }

    private void use() {
        game.accept(new Facts.Chat(GameText.of("Used Extreme Focus! (1200 Mana)"), false));
    }

    private void players(double... distances) {
        var rows = new ArrayList<SeenEntity>();
        for (double x : distances) {
            rows.add(new SeenEntity(rows.size() + 1, SeenEntity.BODY, "minecraft:player", x, 64, 0, .6, 1.8, "real", null));
        }
        rows.add(new SeenEntity(90, SeenEntity.BODY, "minecraft:player", 1, 64, 0, .6, 1.8, "npc", null));
        game.accept(new Facts.Entities("Me", 0, 64, 0, rows));
    }

    private Optional<String> offered() {
        return game.services().shareOffers().next().map(Next::text);
    }

    @Test
    void oneUseIsSentOnceByThePlayer() {
        players(3, 6.9, 7, 30);
        use();
        assertEquals(Optional.of("Used 1200 mana (2 players nearby)"), offered());
        assertEquals(List.of(), sent);
        now = now.plusSeconds(1);
        assertEquals(Press.SENT, game.services().shareOffers().press(true, sent::add));
        assertEquals(List.of("pc Used 1200 mana (2 players nearby)"), sent);
        assertTrue(offered().isEmpty());
        players(3);
        use();
        assertEquals(Optional.of("Used 1200 mana (1 player nearby)"), offered());
        now = now.plusSeconds(16);
        game.ticks(20);
        assertTrue(offered().isEmpty());
    }

    @Test
    void nobodyInReachOrNoParty() {
        players(20);
        use();
        assertTrue(offered().isEmpty());
        players(2);
        game.accept(new Facts.PartyInfo(false, List.of()));
        use();
        assertTrue(offered().isEmpty());
    }

    @Test
    void unreadPlayersAreNotCounted() {
        use();
        assertEquals(Optional.of("Used 1200 mana"), offered());
    }

    @Test
    void readsPlayersOnlyWithTheSwordAndOnlyInKuudra() {
        assertTrue(game.session().mobs().watchedBodies().contains("minecraft:player"));
        sword = false;
        game.ticks(40);
        assertFalse(game.session().mobs().watchedBodies().contains("minecraft:player"));
        location("hub");
        use();
        assertTrue(offered().isEmpty());
    }
}
