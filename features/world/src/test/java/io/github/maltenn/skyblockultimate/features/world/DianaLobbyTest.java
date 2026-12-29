package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.DianaLobby.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class DianaLobbyTest {
    private long now = 1750000000000L;
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private ValuePublisher<Boolean> ritual;
    private final List<Map<String, Object>> events = new ArrayList<>();
    private final Map<String, String> ids = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private int requests, lookups;
    private boolean available = true;

    @BeforeEach
    void setup(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("world.diana_lobby"))).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), only);
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().settings();
        ritual = values.publish(RITUAL);
        assertFalse(settings.get(DianaLobby.SOUND), "silent until the player turns the sound on");
        settings.set(DianaLobby.SOUND, true);
        game.services().setParty(new Party() {
            public boolean available() { return available; }
            public boolean refresh() { requests++; return available; }
            public Optional<String> uuid(String name) { lookups++; return Optional.ofNullable(ids.get(name)); }
            public Optional<String> name(String uuid) {
                return ids.keySet().stream().filter(n -> ids.get(n).equals(uuid)).findFirst();
            }
            public Optional<Vec3> position(String uuid) { return Optional.empty(); }
        });
        game.services().triggers().listen(FILLING, events::add);
        DianaHunter.remember(values);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("hub");
        server("mini1A");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
        assertTrue(game.alerts().stream().noneMatch(a -> a.startsWith("command ") || a.startsWith("chat /")
                || a.startsWith("chat [SBU] /")));
    }

    private void location(String mode) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
    }

    private void server(String id) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/17/26 " + id))));
    }

    private void tab(long ms, String... names) {
        now += ms;
        var rows = new ArrayList<GameText>();
        rows.add(GameText.of("Players (" + names.length + ")"));
        for (String name : names) rows.add(GameText.of("[218] " + name));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, rows)).ticks(20);
    }

    private void baseline() {
        ritual.set(true);
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        tab(0, "Me", "Old");
        assertEquals(0L, values.get(NEW).orElseThrow());
        assertEquals(1L, values.get(OUTSIDE).orElseThrow());
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void localBurstAndExpiryWithoutTabChange() {
        baseline();
        tab(5000, "Me", "Old", "Amy");
        tab(40000, "Me", "Old", "Amy", "Bob", "Cam", "Dan", "Eve");
        assertEquals(List.of("title Lobby filling up", "sound WARNING", "chat [SBU] 5 strangers joined your Hub in 40 seconds"),
                game.alerts());
        assertEquals(List.of("Eve\nDan\nCam\nBob\nAmy"), game.hovers());
        assertEquals(List.of(Map.of("new", 5L, "seconds", 40L, "players", 7L, "strangers", 6L)), events);
        tab(1000, "Me", "Old", "Amy", "Bob", "Cam", "Dan", "Eve", "Fred");
        assertEquals(1, events.size());
        now += 61000;
        game.ticks(20);
        assertEquals(0L, values.get(NEW).orElseThrow());
        assertEquals(1, requests);
        settings.set(Setting.toggle("world.diana_lobby.enabled", true), false);
        game.kernel().features().refresh();
        inactive();
    }

    private void inactive() {
        for (var key : List.of(NEW, PLAYERS, OUTSIDE)) assertTrue(values.get(key).isEmpty());
        assertTrue(values.get(DianaLobbyCard.CARD).isEmpty());
    }

    @Test
    void profileChangeRestartsBaselineInSameLobby() {
        baseline();
        tab(5000, "Me", "Old", "Amy", "Bob");
        assertEquals(2L, values.get(NEW).orElseThrow());
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Apple"), false));
        tab(6000, "Me", "Old", "Amy", "Bob", "Cam", "Dan");
        assertEquals(0L, values.get(NEW).orElseThrow());
        assertEquals(1, requests);
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void scopeAndResets() {
        tab(0, "Me");
        inactive();
        ritual.set(false);
        inactive();
        settings.set(ALWAYS, true);
        tab(0, "Me");
        tab(5000, "Me", "Bob");
        assertEquals(1L, values.get(NEW).orElseThrow());
        server("mini2B");
        tab(6000, "Me", "Amy", "Bob", "Cam", "Dan", "Eve");
        assertEquals(0L, values.get(NEW).orElseThrow());
        assertEquals(2, requests);
        settings.set(ALWAYS, false);
        inactive();
        ritual.set(true);
        for (String mode : List.of("dynamic", "combat_3")) {
            location(mode);
            tab(6000, "Me", "Amy", "Bob", "Cam", "Dan", "Eve");
            inactive();
        }
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void unknownRosterAndSettings() {
        available = false;
        baseline();
        assertTrue(values.get(DianaLobbyCard.CARD).isEmpty());
        settings.set(HUD, true);
        assertFalse(values.get(DianaLobbyCard.CARD).orElseThrow().known());
        tab(5000, "Me", "Old", "Amy", "Bob");
        settings.set(STRANGERS, 2L);
        settings.set(WINDOW, 15L);
        settings.set(COOLDOWN, 30L);
        assertTrue(game.alerts().isEmpty());
        settings.set(TITLE, false);
        tab(1000, "Me", "Old", "Amy", "Bob", "Cam");
        assertEquals(List.of("sound WARNING", "chat [SBU] 3 strangers joined your Hub in 1 second"), game.alerts());
        settings.set(SOUND, false);
        settings.set(NAMES, false);
        tab(31000, "Me", "Old", "Dan", "Eve");
        assertEquals(3, game.alerts().size());
        assertEquals("chat [SBU] 2 strangers joined your Hub in 0 seconds", game.alerts().getLast());
        assertEquals(1, game.hovers().size(), "without names the line has no hover text, not an empty one");
        assertEquals(1, requests);
        settings.set(HUD, false);
        assertTrue(values.get(DianaLobbyCard.CARD).isEmpty());
    }

    @Test
    void latePartyLookupAndIdleTab() {
        baseline();
        settings.set(STRANGERS, 2L);
        var members = new ArrayList<Facts.PartyInfo.Member>();
        for (String name : List.of("Me", "Amy", "Bob", "Cam")) {
            String id = new UUID(0, members.size() + 1).toString();
            ids.put(name, id);
            boolean self = name.equals("Me");
            members.add(new Facts.PartyInfo.Member(id, self ? "LEADER" : "MEMBER", self));
        }
        game.accept(new Facts.PartyInfo(true, members));
        String late = ids.remove("Cam");
        tab(5000, "Me", "Old", "Amy", "Bob", "Cam");
        ids.put("Cam", late);
        now += 2000;
        game.ticks(20);
        int reads = lookups;
        now += 2000;
        game.ticks(40);
        assertEquals(reads, lookups);
        assertEquals(1L, values.get(OUTSIDE).orElseThrow());
        assertEquals(0L, values.get(NEW).orElseThrow());
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void hoverLimit() {
        baseline();
        tab(5000, "Me", "Old", "a", "b", "c", "d", "e", "f", "g", "h", "i", "j", "k", "l", "m");
        assertEquals("m\nl\nk\nj\ni\nh\ng\nf\ne\nd\n+3 more", game.hovers().getFirst());
    }

    @Test
    void trustedPlayersAreNoStrangers() {
        settings.set(TRUSTED, "amy, BOB;Cam");
        baseline();
        tab(5000, "Me", "Old", "Amy", "Bob", "Cam", "Dan", "Eve", "Fred");
        assertTrue(game.alerts().isEmpty());
        assertEquals(3L, values.get(NEW).orElseThrow());
        assertEquals(8L, values.get(PLAYERS).orElseThrow());
        assertEquals(4L, values.get(OUTSIDE).orElseThrow());
        tab(1000, "Me", "Old", "Amy", "Bob", "Cam", "Dan", "Eve", "Fred", "Gus");
        assertEquals(1, events.size());
    }
}
