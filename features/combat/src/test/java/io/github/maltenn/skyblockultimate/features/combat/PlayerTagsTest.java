package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.PlayerTags.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.*;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlayerTagsTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("combat.player_tags.enabled", false);
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private final List<Map<String, Object>> events = new ArrayList<>();

    @BeforeEach
    void setup(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("combat.player_tags"))).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, only);
        settings = game.kernel().settings();
        values = game.session().values();
        game.services().triggers().listen(JOIN, events::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("hub");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private static String uuid(int id) {
        return new UUID(0x4000, Long.MIN_VALUE + id).toString();
    }

    private Optional<Edit> edit(int id, String name, String text) {
        return game.services().nameTagText().editPlayer(new PlayerTag(id, name, uuid(id), text,
                List.of(new Span(text, 123, true))));
    }

    @Test
    void registrationBoundsAndRelease() {
        var registry = game.services().nameTagText();
        settings.set(ENTRIES, "Name||aqua|carry");
        assertTrue(registry.playersEmpty());
        assertFalse(game.session().mobs().wanted());
        settings.set(ENABLED, true);
        game.kernel().features().refresh();
        assertEquals(1, registry.playerSize());
        assertTrue(registry.empty());
        assertTrue(registry.edit(new Tag(1, "Name", List.of(new Span("Name", 0, false)))).isEmpty());
        assertTrue(edit(1, "Names", "Name").isEmpty());
        assertEquals(List.of(new Span("prefix", 123, true), new Span("  carry", 0x55FFFF, false)),
                edit(1, "NAME", "prefix").orElseThrow().spans());
        assertEquals("  ca…", edit(1, "Name", "x".repeat(59)).orElseThrow().spans().getLast().text());
        assertTrue(edit(1, "Name", "x".repeat(63)).isEmpty());
        assertTrue(registry.editPlayer(new PlayerTag(1, "Name", uuid(1), "x".repeat(16),
                Collections.nCopies(16, new Span("x", 0, false)))).isEmpty());
        long version = registry.version();
        settings.set(ENTRIES, "Name||red|");
        assertTrue(registry.version() > version);
        assertEquals(new Span(" ✦", 0xFF5555, false), edit(1, "Name", "Name").orElseThrow().spans().getLast());
        settings.set(ENTRIES, "");
        cleared();
    }

    @Test
    void marksTheTabRowAndTheChatName() {
        settings.set(ENTRIES, "Name||aqua|carry\nFriend||red|");
        settings.set(ENABLED, true);
        game.kernel().features().refresh();
        var registry = game.services().nameTagText();
        assertEquals(new Span("carry", 0x55FFFF, false), registry.tabMark("[290] Name ♲").orElseThrow());
        assertEquals(new Span("✦", 0xFF5555, false), registry.tabMark("[14] [MVP+] friend").orElseThrow());
        assertTrue(registry.tabMark("[14] Namesake").isEmpty());
        assertTrue(registry.tabMark("Name: 5").isEmpty());
        var filter = game.services().chatFilter();
        var insert = filter.decide("Party > [MVP+] Name: hello").inserts().getFirst();
        assertEquals("Party > [MVP+] Name".length(), insert.at());
        assertEquals("Your tag: carry", insert.hover().orElseThrow());
        // An Ironman's badge stands between the name and the colon.
        assertEquals("[290] [MVP+] Name".length(),
                filter.decide("[290] [MVP+] Name ♲: hello").inserts().getFirst().at());
        assertTrue(filter.decide("[290] Other: Name is here").inserts().isEmpty());
        settings.set(TAB, false);
        settings.set(CHAT, false);
        assertTrue(registry.tabEmpty());
        assertTrue(filter.decide("Party > [MVP+] Name: hello").inserts().isEmpty());
        settings.set(TAB, true);
        settings.set(ENTRIES, "");
        assertTrue(registry.tabEmpty());
        cleared();
    }

    private void cleared() {
        assertTrue(game.services().nameTagText().playersEmpty());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        assertFalse(game.session().mobs().wanted());
        assertTrue(game.session().mobs().watchedBodies().isEmpty());
        assertTrue(values.get(COUNT).isEmpty());
        assertTrue(values.get(NEARBY).isEmpty());
        assertTrue(values.get(NAMES).isEmpty());
    }

    private static void add(List<SeenEntity> rows, int id, String name, String variant) {
        rows.add(new SeenEntity(id, SeenEntity.BODY, "minecraft:player", id, 64, 0, 1, 2, variant, null));
        rows.add(new SeenEntity(id, SeenEntity.PLAYER_PROFILE, name, id, 64, 0, 1, 2, uuid(id), null));
    }

    private void scan(List<SeenEntity> rows) {
        game.accept(new Facts.Entities("Player1", 0, 64, 0, rows));
    }

    @Test
    void learnsOncePerPassFollowsRenameAndSkipsNpcs() {
        settings.set(ENABLED, true);
        game.kernel().features().refresh();
        cleared();
        settings.set(ENTRIES, "Name||gold|carry\nFriend||red|");
        assertEquals(2L, values.get(COUNT).orElseThrow());
        var writes = new ArrayList<String>();
        settings.onChange(ENTRIES, writes::add);
        var rows = new ArrayList<SeenEntity>();
        add(rows, 3, "Friend", "npc");
        add(rows, 2, "Name", "real");
        add(rows, 4, "Player4", "real");
        scan(rows);
        scan(rows);
        assertEquals(1, writes.size());
        assertTrue(writes.getFirst().contains(uuid(2)));
        assertEquals(1L, values.get(NEARBY).orElseThrow());
        var boxes = game.services().worldShapes().shapes();
        assertEquals(1, boxes.size());
        assertEquals(new Shape.Outline(game.session().mobs().bodies().getFirst().box(), 0xAAFFAA00, false, false),
                boxes.getFirst());
        settings.set(HIGHLIGHT, false);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        rows.clear();
        add(rows, 3, "Friend", "real");
        add(rows, 2, "Player2", "real");
        scan(rows);
        assertEquals(2, writes.size());
        assertTrue(writes.getLast().contains("Player2|" + uuid(2)));
        assertTrue(writes.getLast().contains("Friend|" + uuid(3)));
        assertTrue(edit(4, "Name", "Name").isEmpty());
        assertTrue(edit(2, "Player2", "Player2").isPresent());
        assertEquals("Player2, Friend", values.get(NAMES).orElseThrow());
        scan(List.of());
        assertTrue(values.get(NEARBY).isEmpty());
        assertTrue(values.get(NAMES).isEmpty());
        assertTrue(game.alerts().isEmpty());
        settings.set(ENABLED, false);
        game.kernel().features().refresh();
        cleared();
    }

    @Test
    void nearestThirtyOnly() {
        var saved = new StringJoiner("\n");
        var rows = new ArrayList<SeenEntity>();
        for (int i = 32; i >= 2; i--) {
            saved.add("Player" + i + "||red|");
            add(rows, i, "Player" + i, "real");
        }
        settings.set(ENTRIES, saved.toString());
        settings.set(ENABLED, true);
        game.kernel().features().refresh();
        scan(rows);
        assertEquals(30, game.services().worldShapes().shapes().size());
        assertEquals(30L, values.get(NEARBY).orElseThrow());
        assertTrue(values.get(NAMES).orElseThrow().endsWith("Player31"));
        settings.set(ENABLED, false);
        game.kernel().features().refresh();
        cleared();
    }

    private void tab(String... names) {
        var rows = new ArrayList<GameText>();
        rows.add(GameText.of("Players (" + names.length + ")"));
        for (String name : names) rows.add(GameText.of("[218] " + name));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, rows)).ticks(10);
    }

    @Test
    void onlyLaterJoinsOncePerLobby() {
        settings.set(ENTRIES, "Name||yellow|\nFriend||aqua|carry");
        settings.set(LOBBY_ALERT, true);
        settings.set(ENABLED, true);
        game.kernel().features().refresh();
        tab("Name");
        assertTrue(game.alerts().isEmpty());
        tab("Name", "Friend");
        tab("Name");
        tab("Name", "Friend");
        assertEquals(List.of("chat [SBU] Friend is in your lobby"), game.alerts());
        assertEquals(List.of("carry"), game.hovers());
        assertEquals(List.of(Map.of("name", "Friend")), events);
        location("dynamic");
        game.ticks(10);
        tab("Name", "Friend");
        assertEquals(1, events.size());
        location("dungeon");
        tab("Name");
        tab("Friend");
        assertEquals(2, events.size());
        settings.set(LOBBY_ALERT, false);
        location("hub");
        tab("Name");
        tab("Friend");
        assertEquals(2, events.size());
        settings.set(ENABLED, false);
        game.kernel().features().refresh();
        cleared();
    }

    @Test
    void aListThatStartsWithOnlyYouIsNotTheWholeLobby() {
        settings.set(ENTRIES, "Name||yellow|\nFriend||red|");
        settings.set(LOBBY_ALERT, true);
        settings.set(ENABLED, true);
        game.kernel().features().refresh();
        scan(new ArrayList<>());
        game.accept(new Facts.Location("mini2A", "SKYBLOCK", null, "hub", null));
        tab("Player1");
        game.ticks(10);
        tab("Player1", "Name");
        assertTrue(events.isEmpty());
        game.accept(new Facts.Location("mini3A", "SKYBLOCK", null, "hub", null));
        tab("Player1");
        game.ticks(60);
        tab("Player1", "Friend");
        assertEquals(List.of(Map.of("name", "Friend")), events);
    }

    @Test
    void afterAWarpAFriendAlreadyThereIsNoArrival() {
        settings.set(ENTRIES, "Name||yellow|\nFriend||red|");
        settings.set(LOBBY_ALERT, true);
        settings.set(ENABLED, true);
        game.kernel().features().refresh();
        // Every feature starts again, and the list comes before the first look around says who you are.
        game.warp("mini2A", "hub", "Apple", uuid(9));
        tab("Player1");
        scan(new ArrayList<>());
        tab("Player1", "Name");
        assertTrue(events.isEmpty());
        assertTrue(game.alerts().isEmpty());
        tab("Player1", "Name", "Friend");
        assertEquals(List.of(Map.of("name", "Friend")), events);
    }

    @Test
    void taggingSomeonePresentAndTransferringWithinTheHubStayQuiet() {
        settings.set(ENTRIES, "Name||yellow|");
        settings.set(LOBBY_ALERT, true);
        settings.set(ENABLED, true);
        game.kernel().features().refresh();
        tab("Player1", "Friend");
        settings.set(ENTRIES, "Name||yellow|\nFriend||red|");
        tab("Friend", "Player1");
        assertTrue(events.isEmpty());
        game.accept(new Facts.Location("mini2A", "SKYBLOCK", null, "hub", null));
        game.ticks(10);
        tab("Player1", "Name");
        assertTrue(events.isEmpty());
        tab("Player1", "Name", "Friend");
        assertEquals(List.of(Map.of("name", "Friend")), events);
    }

    @Test
    void saysOnceWhenOneLeavesButNotWhenYouDo() {
        settings.set(ENTRIES, "Name||yellow|\nFriend||aqua|carry");
        settings.set(LEAVE_ALERT, true);
        settings.set(ENABLED, true);
        game.kernel().features().refresh();
        scan(new ArrayList<>());
        tab("Player1", "Name", "Friend");
        game.ticks(80);
        tab("Player1", "Name");
        game.ticks(80);
        tab("Player1", "Name");
        assertEquals(1, game.alerts().stream().filter(a -> a.contains("Friend left")).count(),
                game.alerts().toString());
        game.accept(new Facts.Location("mini2A", "SKYBLOCK", null, "hub", null));
        tab("Player1", "Other");
        game.ticks(80);
        tab("Player1", "Other");
        assertFalse(game.alerts().stream().anyMatch(a -> a.contains("Name left")), game.alerts().toString());
    }
}
