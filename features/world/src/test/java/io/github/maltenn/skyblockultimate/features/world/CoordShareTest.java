package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.CoordShare.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.TextInputs;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.core.command.ShareRegistry.Press;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CoordShareTest {
    private static final Id ID = Id.of("world.coord_share");
    private static final String MESSAGE = "Party > Alice: x: 40, y: 64, z: 0 | vein";
    private static final String REFUSAL = "You cannot say the same message twice!";
    private final List<String> events = new ArrayList<>();
    private final List<Map<String, Object>> fields = new ArrayList<>();
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private long now;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), new GeneratedModule().modules().getFirst());
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().settings();
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(new Vec3(0, 64, 0)); }
        });
        for (String event : List.of("filled", "sent", "refused", "kept"))
            game.services().triggers().listen(Id.of("world.coord_share_" + event), data -> {
                events.add(event);
                fields.add(data);
            });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertTrue(fields.stream().noneMatch(m -> m.containsKey("x") || m.containsKey("y") || m.containsKey("z")));
        assertTrue(game.alerts().stream().noneMatch(a -> a.startsWith("command ") || a.startsWith("chat /")));
    }

    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }

    private Optional<TextInputs.Hint> hint(String text) {
        return game.services().textInputs().hint(new TextInputs.Input(TextInputs.Kind.CHAT, text, List.of(), -1));
    }

    private String replacement(String text) { return hint(text).orElseThrow().replacement().orElseThrow(); }

    private boolean showing() {
        game.hud().setExpanded(true);
        var canvas = new TextCanvas(240, 120);
        game.hud().frame(canvas, new HudSpace(1400, 1000, 1, 1), Map.of(), null);
        return game.hud().happening(ID);
    }

    @Test
    void aLongNoteEndsAtAWord() {
        assertEquals("Minos Inquisitor…", CoordShare.cut("Minos Inquisitor spawned!"));
        assertEquals("jungle temple", CoordShare.cut("jungle temple"));
        assertEquals("abcdefghijklmnopqrs…", CoordShare.cut("abcdefghijklmnopqrstuvwxyz"));
    }

    @Test
    void previewFillEchoRepeat() {
        var hint = hint("/pc !here").orElseThrow();
        assertTrue(hint.label().endsWith("Enter fills it in · party"));
        String line = hint.replacement().orElseThrow();
        assertEquals("/pc x: 0, y: 64, z: 0", line);
        assertTrue(events.isEmpty());
        assertTrue(hint(line).isEmpty());
        assertTrue(hint(line).isEmpty());
        assertEquals(List.of("filled"), events);
        assertEquals(Map.of("kind", "here", "channel", "party", "name", ""), fields.getFirst());
        chat("Party > [MVP+] Me: x: 0, y: 64, z: 0 | Village");
        assertEquals(List.of("filled", "sent"), events);
        assertEquals(0L, values.get(INCOMING).orElseThrow());
        var again = hint("/pc !here").orElseThrow();
        assertEquals(Tone.WARNING, again.tone());
        assertEquals(line, again.replacement().orElseThrow());
        now = 60_001;
        assertEquals(Tone.SUCCESS, hint("/pc !here").orElseThrow().tone());
    }

    private Press press(List<String> sent) {
        now += 1_000;
        return game.services().shareOffers().press(true, sent::add);
    }

    @Test
    void theShareKeyShowsThenSendsYourSpot() {
        var sent = new ArrayList<String>();
        var shares = game.services().shareOffers();
        shares.setKey("G");
        assertTrue(shares.next().isEmpty(), "nothing waits until the key asks");
        assertEquals(Press.LOOK, press(sent));
        assertEquals("x: 0, y: 64, z: 0", shares.next().orElseThrow().text());
        assertEquals(Press.SENT, press(sent));
        assertEquals(List.of("pc x: 0, y: 64, z: 0"), sent);
        assertTrue(events.isEmpty());
        chat("Party > [MVP+] Me: x: 0, y: 64, z: 0");
        assertEquals(List.of("sent"), events);
        assertEquals(0L, values.get(INCOMING).orElseThrow(), "your own echo is no shared spot");

        assertEquals(Press.LOOK, press(sent));
        now += 11_000;
        shares.refresh();
        assertTrue(shares.next().isEmpty(), "and it goes away again");

        settings.set(KEY_CHANNEL, "guild");
        settings.set(KEY_AT_ONCE, true);
        now += 5_000;
        assertEquals(Press.SENT, press(sent));
        assertEquals("gc x: 0, y: 64, z: 0", sent.getLast());
        settings.set(KEY_WHAT, "waypoint");
        now += 5_000;
        assertEquals(Press.SENT, press(sent));
        assertEquals("gc x: 0, y: 64, z: 0", sent.getLast(), "none saved here");
        game.services().waypoints().put("hub", new Waypoint("Camp", 5, 70, 5, 0xFFFFFFFF));
        now += 5_000;
        assertEquals(Press.SENT, press(sent));
        assertEquals("gc x: 5, y: 70, z: 5 | Camp", sent.getLast());
        settings.set(KEY, false);
        now += 5_000;
        assertEquals(Press.NOTHING, press(sent));
        assertEquals(4, sent.size());
    }

    @Test
    void explainsOnlyPendingRefusalOnce() {
        chat(REFUSAL);
        hint(replacement("!here"));
        chat(REFUSAL);
        chat(REFUSAL);
        assertEquals(List.of("filled", "refused"), events);
        assertEquals("Hypixel refused the repeat · add a note and send again",
                values.get(Id.of("sbu.alert.line")).orElseThrow());
        assertEquals(1L, values.get(Id.of("sbu.alert.line_count")).orElseThrow());
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void expiresPendingAndHandlesPublicEcho() {
        hint(replacement("/ac !here"));
        now = 16_000;
        game.ticks(11);
        chat(REFUSAL);
        chat("Me: x: 0, y: 64, z: 0");
        assertEquals(List.of("filled"), events);
        hint(replacement("/ac !here"));
        chat("Me: x: 0, y: 64, z: 0");
        assertEquals(List.of("filled", "filled", "sent"), events);
    }

    @Test
    void savedOnlyAndTokenCollision() {
        var points = game.services().waypoints();
        points.put("hub", new Waypoint("gate", 20, 64, 0, 0));
        points.put("hub", new Waypoint("gem 3", 8, 64, 0, 0));
        assertTrue(replacement("!wp").endsWith("| gem 3"));
        assertTrue(hint("!wp unknown").orElseThrow().replacement().isEmpty());
        hint(replacement("/gc !wp GAT"));
        assertEquals("gate", fields.getFirst().get("name"));
        settings.set(HERE_TOKEN, "!wp");
        assertEquals("x: 0, y: 64, z: 0", replacement("!wp"));
        assertTrue(replacement("!wpt").endsWith("| gem 3"));
    }

    @Test
    void chatOnIslandOnly() {
        assertTrue(game.services().textInputs().hint(new TextInputs.Input(TextInputs.Kind.SIGN, "!here",
                List.of("!here", "", "", ""), 0)).isEmpty());
        game.accept(new Facts.Location("lobby", "LOBBY", null, null, null));
        assertTrue(hint("!here").isEmpty());
        assertTrue(values.get(INCOMING).isEmpty());
    }

    @Test
    void previewAndKeepOnce() {
        chat(MESSAGE);
        assertEquals(1L, values.get(INCOMING).orElseThrow());
        assertEquals("Alice · 40 m E", values.get(NEWEST).orElseThrow());
        assertEquals(40L, values.get(DISTANCE).orElseThrow());
        assertTrue(showing());
        settings.set(KEEP, false);
        game.hud().click(ID);
        assertTrue(game.services().waypoints().savedOn("hub").isEmpty());
        settings.set(KEEP, true);
        assertTrue(game.hud().click(ID));
        game.hud().click(ID);
        assertEquals(List.of(new Waypoint("Alice vein", 40, 64, 0, Channel.PARTY.color)),
                game.services().waypoints().savedOn("hub"));
        assertEquals(List.of("kept"), events);
        assertEquals("Kept Alice vein as a waypoint", values.get(Id.of("sbu.alert.line")).orElseThrow());
        assertEquals(1L, values.get(Id.of("sbu.alert.line_count")).orElseThrow());
    }

    @Test
    void hideThenDisable() {
        settings.set(CARD, false);
        chat(MESSAGE);
        assertFalse(showing());
        assertTrue(values.get(NEWEST).isPresent());
        settings.set(Setting.toggle("world.coord_share.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(values.get(INCOMING).isEmpty());
        assertTrue(values.get(NEWEST).isEmpty());
        assertTrue(values.get(DISTANCE).isEmpty());
    }
}
