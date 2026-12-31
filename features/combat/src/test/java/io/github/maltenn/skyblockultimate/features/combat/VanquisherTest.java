package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.TextInputs;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.SoundHeard;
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
import java.util.OptionalLong;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VanquisherTest {
    private final List<Map<String, Object>> spawned = new ArrayList<>();
    private final List<Map<String, Object>> filled = new ArrayList<>();
    private final List<Map<String, Object>> received = new ArrayList<>();
    private final List<Map<String, Object>> killed = new ArrayList<>();
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private List<String> lines;
    private Values values;
    private Settings settings;
    private Tracker tracker;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        lines = Lines.of(game);
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        tracker = game.services().trackers().tracker(Id.of("combat.vanquisher"));
        settings.set(Setting.toggle("combat.health.enabled", true), false);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        visit("mini1A", "crimson_isle");
        var triggers = game.services().triggers();
        triggers.listen(Id.of("vanquisher.spawned"), spawned::add);
        triggers.listen(Id.of("vanquisher.killed"), killed::add);
        triggers.listen(Id.of("vanquisher.share_filled"), filled::add);
        triggers.listen(Id.of("vanquisher.share_received"), received::add);
    }

    @AfterEach
    void localOnly() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        // The harness has no outbound gateway. Only local alerts may appear, never a share payload.
        for (String alert : game.alerts()) {
            assertTrue(alert.startsWith("chat [SBU] ") || alert.startsWith("sound ") || alert.startsWith("title ") || alert.startsWith("card "), alert);
            assertFalse(alert.contains("x:") || alert.contains("y:") || alert.contains("z:") || alert.contains("/pc"), alert);
        }
        for (var events : List.of(spawned, killed, filled, received)) {
            for (var event : events) assertTrue(event.keySet().stream().noneMatch(List.of("x", "y", "z")::contains));
        }
    }

    private void visit(String server, String island) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, island, null));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/14/26 " + server))));
    }

    private Object value(String key) {
        return values.get(Id.of("vanquisher." + key)).orElse(null);
    }

    private List<Shape> shapes() {
        return game.services().worldShapes().shapes();
    }

    private void line() {
        game.accept(new Facts.Chat(GameText.of("A Vanquisher is spawning nearby!"), false));
    }

    private void read() {
        read(-4.5);
    }

    private void read(double x) {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new Facts.SeenEntity(1, Facts.SeenEntity.MOB, null, x, 64, 0, 0.6, 2.9),
                new Facts.SeenEntity(101, Facts.SeenEntity.NAME_TAG, "[Lv100] Vanquisher 3.2M/5M❤",
                        x, 66.5, 0, 0.1, 0.1))));
    }

    private Optional<TextInputs.Hint> hint(String text) {
        return game.services().textInputs().hint(new TextInputs.Input(TextInputs.Kind.CHAT, text, List.of(), -1));
    }

    @Test
    void theOutlineFollowsAMobWithinOneBlock() {
        line();
        read(-4.9);
        read(-4.9);
        read(-4.1);
        var outline = assertInstanceOf(Shape.Outline.class, shapes().getFirst());
        assertEquals(-4.1, outline.box().center().x(), 0.001);
    }

    @Test
    void ownSpawnFillAndDeath() {
        line();
        read();
        read();
        assertEquals("yours", value("state"));
        assertEquals(4.5, value("distance"));
        assertEquals(3200000L, value("health"));
        assertEquals(1L, value("spawned_session"));
        assertEquals(1L, value("spawned_total"));
        assertEquals(1, spawned.size());
        assertEquals("yours", spawned.getFirst().get("owner"));
        assertTrue(game.alerts().contains("card Vanquisher: You spawned it"));
        assertEquals(1, shapes().size(), "its own name tag stands over it");
        game.kernel().settings().set(Vanquisher.MARK, "name");
        assertEquals(2, shapes().size());
        var outline = assertInstanceOf(Shape.Outline.class, shapes().getFirst());
        var label = assertInstanceOf(Shape.Label.class, shapes().getLast());
        assertFalse(outline.throughWalls());
        assertFalse(outline.filled());
        assertFalse(label.throughWalls());
        assertFalse(label.showDistance());
        assertEquals("Your Vanquisher · 3.2M", label.text());
        settings.set(Vanquisher.OUTLINE, false);
        assertEquals(List.of(label), shapes());
        var offer = hint("/pc !vq").orElseThrow();
        assertTrue(offer.label().contains("party"));
        String text = offer.replacement().orElseThrow();
        assertEquals("/pc x: -5, y: 64, z: 0 | Vanquisher", text);
        assertTrue(filled.isEmpty());
        hint(text);
        hint(text);
        assertEquals(List.of(Map.of("owner", "yours", "channel", "party")), filled);
        now = now.plusSeconds(8);
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new Facts.SeenEntity(1, Facts.SeenEntity.DEAD, null, -4.5, 64, 0, 0.6, 2.9))));
        assertEquals(List.of(Map.of("owner", "yours", "seconds_alive", 8L)), killed);
        assertEquals(1.0, tracker.session("killed"));
        assertEquals("none", value("state"));
        assertNull(value("health"));
        assertNull(value("distance"));
        assertTrue(shapes().isEmpty());
    }

    @Test
    void nearbyAndControls() {
        var warning = hint("!vq").orElseThrow();
        assertEquals(Tone.WARNING, warning.tone());
        assertTrue(warning.replacement().isEmpty());
        assertTrue(hint("/warp !vq").isEmpty());
        game.kernel().events().post(new SoundHeard("minecraft:entity.wither.spawn", 1, 1,
                new Vec3(0, 64, 0), false, 0));
        read();
        assertEquals("nearby", value("state"));
        assertTrue(game.alerts().stream().noneMatch(a -> a.startsWith("title")));
        assertTrue(hint("!vq").orElseThrow().replacement().isPresent());
        settings.set(Vanquisher.SHARE_OTHERS, false);
        assertTrue(hint("!vq").orElseThrow().replacement().isEmpty());
        settings.set(Vanquisher.SHARE, false);
        assertTrue(hint("!vq").isEmpty());
        settings.set(Setting.toggle("combat.vanquisher.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(shapes().isEmpty());
        assertNull(value("state"));
        assertNull(value("kills_since"));
    }

    @Test
    void tagAloneNeverDrawsAndCustomTokenIncludesServer() {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new Facts.SeenEntity(101, Facts.SeenEntity.NAME_TAG, "[Lv100] Vanquisher 3.2M/5M❤",
                        -4.5, 66.5, 0, 0.1, 0.1))));
        assertEquals("nearby", value("state"));
        assertTrue(shapes().isEmpty());
        settings.set(Vanquisher.TOKEN, "!star");
        settings.set(Vanquisher.SHARE_SERVER, true);
        assertTrue(hint("!vq").isEmpty());
        assertTrue(hint("/gc !STAR").orElseThrow().replacement().orElseThrow().endsWith("| Vanquisher mini1A"));
        assertEquals(Tone.WARNING, hint("a".repeat(245) + " !star").orElseThrow().tone());
    }

    @Test
    void savesAtTwentyFiveAndOnLeave() {
        for (int i = 0; i < 26; i++) {
            Deaths.post(game, new MobDied(i, "Blaze", OptionalLong.empty(), List.of(), true));
        }
        assertEquals(Optional.of("25"), tracker.label("kills_since"));
        visit("mini2A", "hub");
        assertEquals(Optional.of("26"), tracker.label("kills_since"));
        visit("mini1A", "crimson_isle");
        assertEquals(26L, value("kills_since"));
    }

    @Test
    void bowKillsRaiseTheEstimateButAVanquisherDoesNot() {
        for (String name : List.of("Blaze", "Vanquisher")) {
            var death = new MobDied(3, name, OptionalLong.empty(), List.of(), false);
            Deaths.post(game, death);
            Deaths.creditLate(game, death);
        }
        assertEquals(1L, value("kills_since"));
    }

    @Test
    void attributedKillsOnlyAndImmediateSaveOnSpawn() {
        for (int i = 0; i < 21; i++) {
            Deaths.post(game, new MobDied(i + 2, "Blaze", OptionalLong.empty(), List.of(), i < 20));
        }
        assertEquals(20L, value("kills_since"));
        line();
        read();
        assertEquals(20L, spawned.getFirst().get("kills_since"));
        assertEquals(0L, value("kills_since"));
        assertEquals(Optional.of("0"), tracker.label("kills_since"));
    }

    private void marker(String sender, String note) {
        game.services().triggers().fire(Id.of("world.chat_marker_added"),
                Map.of("sender", sender, "channel", "party", "note", note, "distance", 30.0));
    }

    @Test
    void trustedShareOnlyAndIslandExit() {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        settings.set(Vanquisher.KILLS_SINCE, false);
        marker("Me", "Vanquisher");
        marker("Alice", "Fishing");
        assertTrue(received.isEmpty());
        marker("Alice", "VANQUISHER mini1A");
        marker("Alice", "Vanquisher");
        assertEquals(1, received.size());
        assertTrue(lines.contains("Vanquisher from Alice"));
        assertTrue(shapes().isEmpty());
        assertNotEquals(Element.EMPTY, Vanquisher.content(values));
        now = now.plusSeconds(61);
        game.ticks(21);
        assertEquals(Element.EMPTY, Vanquisher.content(values));
        read();
        visit("mini2A", "hub");
        marker("Bob", "Vanquisher");
        line();
        read();
        assertTrue(shapes().isEmpty());
        assertNull(value("state"));
        assertEquals(1, received.size());
        assertTrue(hint("!vq").isEmpty());
    }

    @Test
    void unseenAndServerReset() {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        line();
        now = now.plusSeconds(11);
        game.ticks(21);
        assertEquals(true, spawned.getFirst().get("approximate"));
        assertTrue(hint("!vq").orElseThrow().label().contains("approx."));
        visit("mini2A", "crimson_isle");
        assertEquals("none", value("state"));
        assertTrue(hint("!vq").orElseThrow().replacement().isEmpty());
    }

    private final List<String> sent = new ArrayList<>();

    /** The player presses the Share key with its card on screen. */
    private Press share() {
        now = now.plusSeconds(1);
        return game.services().shareOffers().press(true, sent::add);
    }

    @Test
    void oneKeyShares() {
        settings.set(Vanquisher.CHAT, true);
        var shares = game.services().shareOffers();
        shares.setKey("G");
        game.accept(new Facts.PartyInfo(true, List.of()));
        assertEquals(Press.NOTHING, share());
        line();
        read();
        assertTrue(game.alerts().contains("chat [SBU] Your Vanquisher spawned. Press G to share it, or type !vq in chat."),
                game.alerts().toString());
        assertEquals("Vanquisher", shares.next().orElseThrow().label());
        assertEquals(Press.SENT, share());
        assertEquals(List.of("pc x: -5, y: 64, z: 0 | Vanquisher"), sent);
        read();
        assertEquals(Press.NOTHING, share());
        assertTrue(hint("/pc !vq").isPresent());
        // Dead mobs are not offered, another server starts over.
        visit("mini2A", "crimson_isle");
        read();
        assertTrue(shares.next().isPresent());
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new Facts.SeenEntity(1, Facts.SeenEntity.DEAD, null, -4.5, 64, 0, 0.6, 2.9))));
        assertTrue(shares.next().isEmpty());
    }

    @Test
    void shareKeySettings() {
        var shares = game.services().shareOffers();
        shares.setKey("G");
        settings.set(Vanquisher.SHARE_CHANNEL, "guild");
        settings.set(Vanquisher.SHARE_SERVER, true);
        read();
        assertEquals("x: -5, y: 64, z: 0 | Vanquisher mini1A", shares.next().orElseThrow().text());
        assertEquals("guild", shares.next().orElseThrow().channel().id());
        settings.set(Vanquisher.SHARE_OTHERS, false);
        assertTrue(shares.next().isEmpty());
        settings.set(Vanquisher.SHARE_OTHERS, true);
        assertTrue(shares.next().isPresent());
        // Somebody else's Vanquisher that your party already knows about needs no second report.
        game.services().triggers().fire(Id.of("world.chat_marker_added"), Map.of("sender", "Bob", "channel", "party",
                "note", "Vanquisher", "x", 0, "y", 64, "z", 0, "distance", 1L));
        assertTrue(shares.next().isEmpty());
        settings.set(Vanquisher.SHARE, false);
        assertTrue(shares.next().isEmpty());
    }

    private String card() {
        return io.github.maltenn.skyblockultimate.core.ui.ElementText.of(Vanquisher.content(values));
    }

    @Test
    void aVanquisherThatLeavesIsGoneNotKilled() {
        var gone = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("vanquisher.gone"), gone::add);
        read();
        now = now.plusSeconds(4);
        read();
        now = now.plusSeconds(16);
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        assertEquals(List.of(Map.of("owner", "nearby", "seconds_seen", 4L)), gone);
        assertTrue(killed.isEmpty());
        assertEquals("none", value("state"));
        assertEquals(0L, value("kills_since"), "leaving is no kill");
    }

    @Test
    void theAlertsFollowTheirSwitches() {
        settings.set(Vanquisher.NEARBY_ALERT, false);
        read();
        assertTrue(lines.isEmpty() && game.alerts().isEmpty(), lines + " " + game.alerts());
        visit("mini2A", "crimson_isle");
        settings.set(Vanquisher.SHARE, false);
        settings.set(Vanquisher.TITLE, false);
        settings.set(Vanquisher.SOUND, false);
        settings.set(Vanquisher.CHAT, true);
        line();
        read();
        assertEquals("yours", value("state"));
        assertEquals(List.of("chat [SBU] Your Vanquisher spawned."), game.alerts());
        assertFalse(card().isEmpty());
    }
}
