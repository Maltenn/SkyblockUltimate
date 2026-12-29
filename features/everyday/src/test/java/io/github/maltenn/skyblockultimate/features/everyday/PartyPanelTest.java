package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.party.PartyRequestGate;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class PartyPanelTest {
    private long now;
    private final PartyRequestGate gate = new PartyRequestGate(() -> Instant.ofEpochMilli(now));
    private final Map<String, String> names = new HashMap<>();
    private final Map<String, Vec3> positions = new HashMap<>();
    private final List<String> events = new ArrayList<>();
    private int requests, reads;
    private ReplayHarness game;

    private static String id(int i) { return new UUID(0, i).toString(); }

    @BeforeEach void setup(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.services().setParty(new Party() {
            public boolean available() { return gate.available(); }
            public boolean refresh() { requests++; return gate.request(); }
            public Optional<String> name(String uuid) { return Optional.ofNullable(names.get(uuid)); }
            public Optional<String> uuid(String name) {
                return names.keySet().stream().filter(k -> name.equalsIgnoreCase(names.get(k))).findFirst();
            }
            public Optional<Vec3> position(String uuid) {
                reads++;
                return Optional.ofNullable(positions.get(uuid));
            }
        });
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(new Vec3(0, 0, 0)); }
        });
        for (String event : List.of("joined", "left", "member_out_of_range", "leader_changed", "ended", "all_in_range")) {
            game.services().triggers().listen(Id.of("party." + event), data -> events.add(event));
        }
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("hub");
        assertTrue(gate.due());
        gate.sent();
        gate.answered();
        requests = 0;
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void island(String name) { game.accept(new Facts.Location("mini1", "SKYBLOCK", null, name, null)); }
    private void line(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }
    private Object value(String key) { return game.session().values().get(Id.of("party." + key)).orElse(null); }
    private Element card() { return PartyCard.widget().content().apply(game.session().values()); }
    private void move(double x) {
        positions.put(id(1), new Vec3(x, 0, 0));
        now += 500;
        game.ticks(10);
    }

    private void packet() {
        names.putAll(Map.of(id(0), "Me", id(1), "Sam", id(2), "Bob", id(3), "Kim"));
        positions.put(id(1), new Vec3(12, 0, 0));
        positions.put(id(2), new Vec3(0, 28, 0));
        game.accept(new Facts.PartyInfo(true, List.of(
                new Facts.PartyInfo.Member(id(0), "LEADER", true),
                new Facts.PartyInfo.Member(id(2), "MODERATOR", false),
                new Facts.PartyInfo.Member(id(1), "MEMBER", false),
                new Facts.PartyInfo.Member(id(3), "MEMBER", false))));
    }

    @Test void rangeWarningsResumeAtTheCooldownBoundary() {
        packet();
        game.kernel().settings().set(PartyPanel.RANGE_ALERT, true);
        move(34);
        move(12);
        move(34);
        assertEquals(1, game.alerts().size());
        move(12);
        now += 13000;
        move(34);
        assertEquals(2, game.alerts().size());
    }

    @Test void marksAndAlerts() {
        packet();
        assertEquals(4L, value("size"));
        assertEquals(true, value("you_lead"));
        assertEquals("mod_api", value("source"));
        assertEquals(Ui.card(Ui.header("Party", Ui.value("4 players")), List.of(Ui.row("Sam", "12 m"),
                Ui.row("Bob · mod", "28 m · edge"), Ui.row("Kim", "here", Tone.NEUTRAL))), card());
        events.clear();
        move(32);
        move(34);
        assertEquals(1L, value("out_of_range"));
        assertEquals(List.of("member_out_of_range"), events);
        assertTrue(game.alerts().isEmpty());
        game.kernel().settings().set(PartyPanel.RANGE_ALERT, true);
        positions.put(id(3), new Vec3(0, 0, 1));
        move(12);
        move(12);
        assertEquals(1, Collections.frequency(events, "all_in_range"));
        move(34);
        move(12);
        move(34);
        assertEquals(List.of("chat [SBU] Sam is too far for loot share · 34 m"), game.alerts());
    }

    private boolean up() {
        return PartyCard.widget().happening().test(game.session().values()) && card() != Element.EMPTY
                || io.github.maltenn.skyblockultimate.core.ui.ElementLayout.warns(card());
    }

    private void pass(int seconds) {
        now += seconds * 1000L;
        game.ticks(10);
    }

    @Test void theCardStaysAwayWhileNobodyNeedsHelp() {
        packet();
        for (double x : List.of(12.0, 29.0, 60.0, 12.0)) {
            move(x);
            assertFalse(up(), "close, at the edge or far: nothing to help with outside a fight");
        }
        names.remove(id(3));
        pass(60);
        assertFalse(up(), "on another server is normal");
        assertNotEquals(Element.EMPTY, card(), "set to Always it still shows the whole party");
    }

    @Test void aLostConnectionBringsTheCardUntilTheyAreBack() {
        packet();
        line("[MVP+] Sam has disconnected, they have 5 minutes to rejoin before they are removed from the party.");
        assertTrue(up());
        assertEquals(1L, value("needs_help"));
        assertTrue(card().toString().indexOf("Sam") < card().toString().indexOf("Bob"), "who needs help stands first");
        assertTrue(card().toString().contains("offline"));
        line("[MVP+] Sam has rejoined.");
        assertFalse(up());
        line("The party leader, Sam has disconnected, they have 5 minutes to rejoin before the party is disbanded.");
        assertTrue(up());
        pass(301);
        assertFalse(up());
        line("Sam has disconnected, they have 5 minutes to rejoin before they are removed from the party.");
        line("Sam was removed from your party because they disconnected.");
        assertFalse(up());
    }

    @Test void whoIsNotInTheKuudraRunIsShownAfterLoading() {
        packet();
        names.remove(id(3));
        island("kuudras_hollow");
        pass(1);
        pass(8);
        assertFalse(up(), "still loading");
        pass(3);
        assertTrue(up());
        assertTrue(card().toString().contains("not here"));
        names.put(id(3), "Kim");
        pass(1);
        assertFalse(up());
    }

    @Test void whoLeavesTheLootRangeOfASlayerBossIsShown() {
        packet();
        move(12);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Slay the boss!"))));
        assertEquals("slayer boss", game.session().values()
                .get(io.github.maltenn.skyblockultimate.api.skyblock.InFight.WHAT).orElse(null));
        pass(1);
        assertFalse(up(), "Kim was never close");
        move(40);
        assertTrue(up());
        assertEquals(1L, value("needs_help"));
        move(12);
        assertFalse(up());
        move(40);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Boss slain!"))));
        pass(1);
        assertFalse(up());
    }

    @Test void chatAndGate() {
        packet();
        events.clear();
        for (int i = 0; i < 5; i++) line("Alex joined the party.");
        assertEquals(1, requests);
        assertEquals(List.of("joined"), events);
        assertFalse(gate.due());
        now = 5000;
        assertTrue(gate.due());
        assertFalse(gate.due());
        line("The party was transferred to [MVP+] Bob by [MVP+] Alex");
        assertEquals("Bob", value("leader"));
        assertTrue(events.contains("leader_changed"));
        line("You left the party.");
        assertEquals("ended", events.getLast());
        assertEquals(0L, value("size"));
        assertNull(value("leader"));
        assertEquals(Element.EMPTY, card());
        assertTrue(game.alerts().isEmpty());
    }

    @Test void burstOfDistinctJoinsAndLateNames() {
        names.put(id(0), "Me");
        game.accept(new Facts.PartyInfo(true, List.of(
                new Facts.PartyInfo.Member(id(0), "LEADER", true),
                new Facts.PartyInfo.Member(id(1), "MEMBER", false))));
        line("Alex joined the party.");
        names.put(id(1), "Alex");
        game.ticks(10);
        assertEquals("Alex", value("members"));
        assertEquals(2L, value("size"));
        names.remove(id(1));
        game.ticks(10);
        assertEquals("Alex", value("members"));
        assertEquals(1L, value("away"));
        for (String name : List.of("Bob", "Kim", "Sam", "Jo")) line(name + " joined the party.");
        assertEquals(5, requests);
        now = 5000;
        assertTrue(gate.due());
        gate.sent();
        now += 5000;
        assertFalse(gate.due());
    }

    @Test void mismatchOnceAndReconnect() {
        packet();
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                List.of(GameText.of("Info"), GameText.of("Party (5)"))));
        now = 3000;
        game.ticks(10);
        assertEquals(0, requests);
        now++;
        game.ticks(10);
        now += 10000;
        game.ticks(10);
        assertEquals(1, requests);
        game.accept(new Facts.Connection(false));
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("hub");
        assertEquals(0L, value("size"));
        assertEquals(Element.EMPTY, card());
    }

    @Test void fallback() {
        gate.error("DISABLED");
        line("Party Members (2)");
        line("Party Leader: [MVP+] CalMWolfs ●");
        assertEquals("chat", value("source"));
        assertEquals(2L, value("size"));
        assertEquals("CalMWolfs", value("leader"));
        assertNotEquals(Element.EMPTY, card());
    }

    @Test void settings() {
        game.kernel().settings().set(PartyPanel.LOOTSHARE, false);
        packet();
        move(40);
        assertEquals(0, reads);
        island("dungeon");
        assertEquals(Element.EMPTY, card());
        assertEquals(4L, value("size"));
        game.kernel().settings().set(PartyPanel.IN_DUNGEONS, true);
        assertNotEquals(Element.EMPTY, card());
    }

    private void warp() {
        game.warp("mini9", "garden", "Lime", "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee");
    }

    private void answer(int... members) {
        var list = new ArrayList<Facts.PartyInfo.Member>();
        for (int i : members) list.add(new Facts.PartyInfo.Member(id(i), i == 2 ? "LEADER" : "MEMBER", i == 0));
        game.accept(new Facts.PartyInfo(!list.isEmpty(), list));
    }

    /** The others are still in the old lobby: only what was learned there names them. */
    @Test void aWarpKeepsNamesAndIsNoNewParty() {
        names.putAll(Map.of(id(0), "Me", id(1), "Sam", id(2), "Bob"));
        answer(0, 1, 2);
        events.clear();
        names.keySet().removeIf(k -> !k.equals(id(0)));
        warp();
        assertEquals(0L, value("size"));
        warp();
        answer(0, 1, 2);
        assertEquals("Bob", value("leader"));
        assertEquals("Sam, Bob", value("members"));
        assertEquals(List.of(), events);
        warp();
        answer(0, 2);
        assertEquals(List.of("left"), events);
        events.clear();
        warp();
        answer();
        assertEquals(List.of("ended"), events);
        events.clear();
        warp();
        answer(0, 1, 2);
        assertEquals(List.of("joined", "joined", "leader_changed"), events);
    }

    @Test void aJoinLineRightAfterAWarpAddsOnlyThatPlayer() {
        names.putAll(Map.of(id(0), "Me", id(1), "Sam", id(2), "Bob"));
        answer(0, 1, 2);
        events.clear();
        warp();
        line("Kim joined the party.");
        assertEquals(4L, value("size"));
        names.put(id(3), "Kim");
        answer(0, 1, 2, 3);
        assertEquals(List.of("joined"), events);
    }
}
