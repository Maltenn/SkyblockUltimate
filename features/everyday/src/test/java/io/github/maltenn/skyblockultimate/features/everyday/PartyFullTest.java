package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PartyFullTest {
    private static final String DUNGEON = "Party Finder > Your party has been queued in the dungeon finder!";
    private static final String KUUDRA = "Party Finder > Your party has been queued in the party finder!";
    private Instant now = Instant.ofEpochMilli(1_800_000_000_000L);
    private ReplayHarness game;
    private int asked;

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> now, new ModuleDescriptor(module.id(), module.dependsOn(),
                module.features().stream().filter(f -> f.id().value().equals("everyday.party_full")).toList()));
        game.services().setParty(new Party() {
            @Override public boolean available() { return true; }
            @Override public boolean refresh() { asked++; return true; }
            @Override public Optional<String> name(String uuid) { return Optional.empty(); }
            @Override public Optional<String> uuid(String name) { return Optional.empty(); }
            @Override public Optional<Vec3> position(String uuid) { return Optional.empty(); }
        });
        go("dungeon_hub");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void go(String island) {
        game.warp("mini1", island, "Banana", "691d6a3b-23ea-4541-80b5-771facc73b11");
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void roster(int players) {
        var members = new ArrayList<Facts.PartyInfo.Member>();
        for (int i = 0; i < players; i++) {
            members.add(new Facts.PartyInfo.Member(new UUID(0, i).toString(), i == 0 ? "LEADER" : "MEMBER", i == 0));
        }
        game.accept(new Facts.PartyInfo(players > 0, members));
    }

    private List<String> said() {
        return game.said().stream().map(s -> s.substring(s.indexOf(": ") + 2)).toList();
    }

    @Test
    void onceWhenTheFifthPlayerIsThere() {
        roster(5);
        assertEquals(List.of(), said(), "no group was open");
        roster(1);
        chat(DUNGEON);
        roster(4);
        assertEquals(List.of(), said());
        chat("Party Finder > Alex joined the dungeon group! (Archer Level 9)");
        assertEquals(2, asked);
        roster(5);
        roster(5);
        assertEquals(List.of("Party full · 5 of 5"), said());
        assertEquals(List.of("sound BELL"), game.alerts().stream().filter(s -> s.startsWith("sound")).toList());
        go("hub");
        roster(5);
        assertEquals(1, said().size(), "the same group after a warp");
    }

    @Test
    void aFreePlaceMakesItNewsAgain() {
        chat(KUUDRA);
        roster(4);
        chat("Alex has left the party.");
        roster(3);
        roster(4);
        assertEquals(List.of("Party full · 4 of 4", "Party full · 4 of 4"), said());
    }

    @Test
    void joiningAGroupCountsToo() {
        chat("Party Finder > Sam joined the group! (Combat Level 30)");
        roster(4);
        assertEquals(List.of("Party full · 4 of 4"), said());
    }

    @Test
    void closedGroupsAndRunsAreQuiet() {
        chat(DUNGEON);
        chat("Party Finder > Your group has been de-listed!");
        roster(5);
        chat(DUNGEON);
        roster(4);
        go("dungeon");
        roster(5);
        go("dungeon_hub");
        roster(5);
        assertEquals(List.of(), said(), "the run ended the wait");
        go("dungeon");
        chat(DUNGEON);
        roster(5);
        assertEquals(List.of(), said(), "never in a run");
        go("dungeon_hub");
        chat("The party was disbanded because all invites expired and the party was empty.");
        roster(5);
        now = now.plusSeconds(1);
        assertEquals(List.of(), said());
        chat(DUNGEON);
        now = now.plusMillis(PartyFull.OPEN_MILLIS + 1);
        roster(5);
        assertEquals(List.of(), said(), "nobody waits any more");
    }

    @Test
    void theTaskbarFlashesOnlyWhenAsked() {
        chat(DUNGEON);
        roster(5);
        assertEquals(0, game.alerts().stream().filter("attention"::equals).count());
        game.kernel().settings().set(SoundBoard.FLASH, true);
        roster(4);
        roster(5);
        assertEquals(1, game.alerts().stream().filter("attention"::equals).count());
    }
}
