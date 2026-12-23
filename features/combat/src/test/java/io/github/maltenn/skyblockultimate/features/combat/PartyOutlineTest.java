package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.PlayerTags.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class PartyOutlineTest {
    private ReplayHarness game;
    private Settings settings;
    private int requests;
    private boolean available = true;

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("combat.player_tags"))).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, only);
        game.services().setParty(new Party() {
            public boolean available() { return available; }
            public boolean refresh() { requests++; return true; }
            public Optional<String> name(String uuid) { throw new AssertionError(); }
            public Optional<String> uuid(String name) { throw new AssertionError(); }
            public Optional<Vec3> position(String uuid) { throw new AssertionError(); }
        });
        settings = game.kernel().settings();
        settings.set(Setting.toggle("combat.player_tags.enabled", false), true);
        settings.set(PARTY, true);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("hub");
    }

    private void location(String mode) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, mode, null));
    }

    private static String uuid(int id) {
        return new UUID(0x4000, Long.MIN_VALUE + id).toString();
    }

    private void roster(int size) {
        var members = new ArrayList<Facts.PartyInfo.Member>();
        for (int i = 1; i <= size; i++) members.add(new Facts.PartyInfo.Member(uuid(i), "MEMBER", i == 1));
        game.accept(new Facts.PartyInfo(size > 0, members));
    }

    private void scan(int size) {
        var rows = new ArrayList<SeenEntity>();
        for (int i = 1; i <= size; i++) {
            String name = i == 3 ? "Player2" : "Player" + i;
            rows.add(new SeenEntity(i, SeenEntity.BODY, "minecraft:player", i, 64, 0, 1, 2, i == 3 ? "npc" : "real", null));
            rows.add(new SeenEntity(i, SeenEntity.PLAYER_PROFILE, name, i, 64, 0, 1, 2, uuid(i), null));
        }
        game.accept(new Facts.Entities("Player1", 0, 64, 0, rows));
    }

    private void idle() {
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        assertTrue(game.services().nameTagText().playersEmpty());
        assertFalse(game.session().mobs().wanted());
        assertTrue(game.session().mobs().watchedBodies().isEmpty());
        assertTrue(game.session().values().get(PARTY_NEARBY).isEmpty());
    }

    @Test
    void answersAndWidgetInvalidation() {
        idle();
        assertEquals(1, requests);
        roster(4);
        scan(5);
        var values = game.session().values();
        assertEquals(2L, values.get(PARTY_NEARBY).orElseThrow());
        assertTrue(values.get(COUNT).isEmpty() && values.get(NEARBY).isEmpty() && values.get(NAMES).isEmpty());
        assertTrue(game.services().nameTagText().playersEmpty());
        roster(2);
        assertEquals(1, game.services().worldShapes().shapes().size());
        settings.set(PARTY_COLOUR, "green");
        var box = game.session().mobs().bodies().stream().filter(b -> b.id() == 2).findFirst().orElseThrow().box();
        assertEquals(List.of(new Shape.Outline(box, 0xAA55FF55, false, false)), game.services().worldShapes().shapes());
        settings.set(ENTRIES, "Player2||red|");
        assertEquals(List.of(new Shape.Outline(box, 0xAAFF5555, false, false)), game.services().worldShapes().shapes());
        assertEquals(1L, values.get(NEARBY).orElseThrow());
        settings.set(ENTRIES, "damaged");
        game.ticks(200);
        assertEquals(1, requests);
        game.kernel().events().post(new TabWidgetChanged("Party", Optional.empty()));
        assertEquals(2, requests);
        idle();
        roster(2);
        scan(2);
        roster(0);
        idle();
        roster(2);
        scan(2);
        settings.set(PARTY, false);
        idle();
    }

    @Test
    void capWarpDungeonAndUnavailable() {
        roster(40);
        scan(40);
        assertEquals(30, game.services().worldShapes().shapes().size());
        game.warp("mini2", "hub", "Apple", uuid(1));
        idle();
        available = false;
        roster(2);
        scan(2);
        idle();
        available = true;
        location("dungeon");
        roster(2);
        scan(2);
        idle();
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }
}
