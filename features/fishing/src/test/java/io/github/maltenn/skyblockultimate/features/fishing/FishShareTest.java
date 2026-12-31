package io.github.maltenn.skyblockultimate.features.fishing;

import static io.github.maltenn.skyblockultimate.features.fishing.FishShare.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.TextInputs;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.command.ShareRegistry.Press;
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

class FishShareTest {
    private static final String THUNDER = "You hear a massive rumble as Thunder emerges.";
    private final List<Map<String, Object>> events = new ArrayList<>();
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private long now;
    private boolean located = true;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), new GeneratedModule().modules().getFirst());
        settings = game.kernel().settings();
        values = game.kernel().services().get(Values.class);
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return located; }
            public Optional<Vec3> feet() { return located ? Optional.of(new Vec3(-1.1, 64.8, 3)) : Optional.empty(); }
        });
        game.services().triggers().listen(FILLED, events::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertTrue(game.alerts().stream().noneMatch(a -> a.startsWith("command ") || a.startsWith("chat /")));
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private Optional<TextInputs.Hint> hint(String text) {
        return game.services().textInputs().hint(new TextInputs.Input(TextInputs.Kind.CHAT, text, List.of(), -1));
    }

    private String line(String text) {
        return hint(text).orElseThrow().replacement().orElseThrow();
    }

    private String blocked(String text) {
        var hint = hint(text).orElseThrow();
        assertEquals(Tone.WARNING, hint.tone());
        assertTrue(hint.replacement().isEmpty());
        return hint.label();
    }

    @Test
    void rareAndChannel() {
        chat(THUNDER);
        chat("A Squid appeared.");
        assertTrue(line("!CATCH").startsWith("/pc Thunder (legendary) at "));
        assertTrue(line("/gc !catch").startsWith("/gc Thunder"));
        assertTrue(line("/cc !catch").startsWith("/cc Thunder"));
        assertTrue(hint("/msg someone !catch").isEmpty());
        assertTrue(hint("!catch now").isEmpty());
        settings.set(MIN_CATCH, "any");
        chat("A Squid appeared.");
        assertTrue(line("!catch").startsWith("/pc Squid (common)"));
    }

    @Test
    void doubleOnlyNext() {
        for (String hook : List.of("Double Hook!", "It's a Double Hook! Woot woot!", "Woah! A Double Hook!")) {
            chat(hook);
            chat(THUNDER);
            assertTrue(line("!catch").startsWith("/pc Double Hook Thunder"));
            chat(hook);
            chat("unrelated");
            chat(THUNDER);
            assertTrue(line("!catch").startsWith("/pc Thunder"));
        }
        chat("Double Hook! " + THUNDER);
        assertTrue(line("!catch").startsWith("/pc Double Hook Thunder"));
    }

    @Test
    void treasureAndTrophy() {
        settings.set(CATCH_TEMPLATE, "{creature} {grade} {tier} {rarity} {count}");
        chat("GREAT CATCH! You caught a [Lvl 1] Squid!");
        chat("GOOD CATCH! You caught 36,064 Coins!");
        chat("TROPHY FISH! You caught a Moldfin SILVER.");
        assertEquals("/pc Squid GREAT great 1", line("!catch"));
        chat("GREAT CATCH! You caught Giant Water Bug Shard x3!");
        assertEquals("/pc 3x Giant Water Bug Shard GREAT great 3", line("!catch"));
        chat("TROPHY FISH! You caught a Moldfin GOLD.");
        assertEquals("/pc Moldfin GOLD gold 1", line("!catch"));
        settings.set(MIN_CATCH, "any");
        chat("GOOD CATCH! You caught 36,064 Coins!");
        assertEquals("/pc 36064x Coins GOOD good 36064", line("!catch"));
    }

    @Test
    void age() {
        assertEquals("No catch to share yet", blocked("!catch"));
        chat(THUNDER);
        now = 12000;
        game.ticks(20);
        assertEquals("Thunder · legendary · 12s ago", values.get(LAST).orElseThrow());
        now = 300001;
        game.ticks(20);
        assertTrue(values.get(LAST).isEmpty());
        assertEquals("No catch to share yet", blocked("!catch"));
    }

    @Test
    void confirmOnceAndGuard() {
        chat(THUNDER);
        String message = line("!catch");
        assertTrue(events.isEmpty());
        hint(message);
        hint(message);
        assertEquals(List.of(Map.of("kind", "catch", "channel", "party", "name", "Thunder")), events);
        assertEquals(1L, values.get(FILLS).orElseThrow());
        now = 1001;
        assertEquals("Wait 2s before sharing again", blocked("!spot"));
        now = 3000;
        var repeat = hint("!catch").orElseThrow();
        assertEquals(Tone.WARNING, repeat.tone());
        assertEquals("Same as last share: Hypixel may refuse it", repeat.label());
        assertEquals(message, repeat.replacement().orElseThrow());
    }

    @Test
    void knowsThePartyFromBeforeItWasTurnedOn() {
        var on = Setting.toggle("fishing.share_key.enabled", true);
        settings.set(on, false);
        game.kernel().features().refresh();
        game.accept(new Facts.PartyInfo(false, List.of()));
        settings.set(on, true);
        game.kernel().features().refresh();
        assertTrue(hint("!spot").orElseThrow().label().endsWith("· not in a party"));
    }

    @Test
    void spot() {
        located = false;
        blocked("!spot");
        located = true;
        game.accept(new Facts.PartyInfo(false, List.of()));
        var spot = hint("!spot").orElseThrow();
        assertEquals(Tone.WARNING, spot.tone());
        assertTrue(spot.label().endsWith("· not in a party"));
        assertTrue(spot.replacement().orElseThrow().startsWith("/pc x: -2, y: 64, z: 3 | "));
        settings.set(CHANNEL, "current");
        settings.set(SPOT_TOKEN, "!catch");
        String message = line("!spot");
        assertTrue(message.startsWith("x: -2"));
        hint(message);
        assertEquals(List.of(Map.of("kind", "spot", "channel", "current", "name", "")), events);
    }

    @Test
    void length() {
        for (String template : List.of("{unknown}", "x".repeat(253))) {
            settings.set(SPOT_TEMPLATE, template);
            assertEquals("Your share text is empty or over 252 characters", blocked("!spot"));
        }
    }

    private final List<String> sent = new ArrayList<>();

    /** The player presses the Share key with its card on screen. */
    private Press share() {
        now += 1000;
        return game.services().shareOffers().press(true, sent::add);
    }

    @Test
    void oneKeySharesAFreshCatch() {
        var shares = game.services().shareOffers();
        shares.setKey("G");
        chat("A Squid appeared.");
        assertTrue(shares.next().isEmpty());
        chat(THUNDER);
        String text = shares.next().orElseThrow().text();
        assertTrue(text.startsWith("Thunder (legendary) at ") && text.endsWith("| x: -2, y: 64, z: 3"), text);
        assertEquals(Press.SENT, share());
        assertEquals(List.of("pc " + text), sent);
        assertEquals(Press.NOTHING, share());
        now += 5000;
        assertEquals("Same as last share: Hypixel may refuse it", hint("!catch").orElseThrow().label());
        chat(THUNDER);
        assertTrue(shares.next().isPresent());
        now += 60000;
        game.ticks(10);
        assertTrue(shares.next().isEmpty());
        assertTrue(hint("!catch").orElseThrow().replacement().isPresent());
        // Nobody can see where the current channel leads, so only the chat box offers it.
        settings.set(CHANNEL, "current");
        chat(THUNDER);
        assertTrue(shares.next().isEmpty());
        settings.set(CHANNEL, "guild");
        chat(THUNDER);
        assertEquals("guild", shares.next().orElseThrow().channel().id());
        game.accept(new Facts.Location("mini2A", "SKYBLOCK", null, "hub", null));
        assertTrue(shares.next().isEmpty());
    }

    @Test
    void aHotspotNeverPushesOutACatch() {
        settings.set(Setting.toggle("fishing.hotspots.enabled", true), false);
        game.kernel().features().refresh();
        var shares = game.services().shareOffers();
        shares.setKey("G");
        game.accept(new Facts.PartyInfo(false, List.of()));
        chat(THUNDER);
        assertTrue(shares.next().isEmpty(), "Nobody to tell yet");
        values.publish(Hotspots.PLACE).set(new Hotspots.Place("Double Hook +4", new Vec3(18.5, 65, -3.2)));
        assertEquals(Press.NOTHING, shares.press(true, line -> true));
        game.accept(new Facts.PartyInfo(true, List.of()));
        assertTrue(shares.next().orElseThrow().text().startsWith("Thunder"));
    }

    @Test
    void hotspotWaitsForThePressThatAsks() {
        settings.set(CHANNEL, "guild");
        settings.set(Setting.toggle("fishing.hotspots.enabled", true), false);
        game.kernel().features().refresh();
        var shares = game.services().shareOffers();
        shares.setKey("G");
        List<String> sent = new ArrayList<>();
        now += 5000;
        assertEquals(Press.NOTHING, shares.press(true, sent::add));
        var place = values.publish(Hotspots.PLACE);
        place.set(new Hotspots.Place("Double Hook +4", new Vec3(18.5, 65, -3.2)));
        assertTrue(shares.next().isEmpty());
        assertEquals(Press.LOOK, shares.press(true, sent::add));
        assertEquals(List.of(), sent);
        now += 2000;
        assertEquals(Press.SENT, shares.press(true, sent::add));
        assertTrue(sent.getFirst().startsWith("gc x: 18, y: 64, z: -4 | Double Hook +4 Hotspot at "), sent.toString());
        settings.set(HOTSPOTS, false);
        now += 5000;
        assertEquals(Press.NOTHING, shares.press(true, sent::add));
        settings.set(HOTSPOTS, true);
        place.clear();
        assertEquals(Press.NOTHING, shares.press(true, sent::add));
    }
}
