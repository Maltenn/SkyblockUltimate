package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.DianaShare.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.TextInputs;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.command.ShareRegistry.Press;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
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

class DianaShareTest {
    private static final String BOB = "Party > Bob: x: 84, y: 64, z: 0 | Minos Inquisitor";
    private static final String DIG = "Oi! You dug out a Minos Inquisitor!";
    private final List<String> events = new ArrayList<>();
    private final List<Map<String, Object>> data = new ArrayList<>();
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private long now;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), new GeneratedModule().modules().getFirst());
        settings = game.kernel().settings();
        values = game.kernel().services().get(Values.class);
        // With nothing to say about Diana the key would offer your own spot, which CoordShareTest covers.
        settings.set(CoordShare.KEY, false);
        settings.set(DianaShare.NOTIFY, true);
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(new Vec3(0, 64, 0)); }
        });
        for (String event : List.of("ready", "filled", "sent", "received", "cleared"))
            game.services().triggers().listen(Id.of("diana.share_" + event), fields -> {
                events.add(event);
                data.add(fields);
            });
        DianaHunter.remember(values);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertTrue(data.stream().noneMatch(m -> m.containsKey("x") || m.containsKey("y") || m.containsKey("z")));
        // ReplayHarness exposes local alerts only. No command or coordinate message may appear there.
        assertTrue(game.alerts().stream().noneMatch(a -> a.startsWith("command ") || a.startsWith("chat /")
                || a.contains("x: ") || a.contains("dead!")));
    }

    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }

    private Optional<TextInputs.Hint> hint(String text) {
        return game.services().textInputs().hint(new TextInputs.Input(TextInputs.Kind.CHAT, text, List.of(), -1));
    }

    @Test
    void editableOfferAndEcho() {
        assertTrue(hint("!inq").orElseThrow().replacement().isEmpty());
        chat(DIG);
        assertTrue(game.alerts().contains("chat [SBU] Minos Inquisitor! Type !inq in chat to share it."),
                game.alerts().toString());
        assertEquals(List.of("ready"), events);
        assertTrue(hint("!inq").orElseThrow().label().contains("rough spot"));
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new SeenEntity(1, SeenEntity.MOB, "", 3, 64, 0, .6, 2),
                new SeenEntity(2, SeenEntity.NAME_TAG, "[Lv90] Minos Inquisitor 12.4M/40M❤", 3, 66, 0, .5, 1))));
        assertEquals(3L, values.get(TARGET_DISTANCE).orElseThrow());
        assertEquals("minos_inquisitor", values.get(TARGET).orElseThrow());
        String line = hint("/pc !inq").orElseThrow().replacement().orElseThrow();
        assertEquals("/pc x: 3, y: 64, z: 0 | Minos Inquisitor", line);
        assertTrue(hint(line).isEmpty());
        assertEquals(List.of("ready", "filled"), events);
        assertEquals(Tone.WARNING, hint("/pc !inq").orElseThrow().tone());
        chat("Party > Me: " + line.substring(4));
        chat("Party > Me: " + line.substring(4));
        assertEquals(List.of("ready", "filled", "sent"), events);
        assertEquals(Map.of("kind", "minos_inquisitor", "channel", "party"), data.getLast());
        assertEquals(0L, values.get(RECEIVED).orElseThrow());
        settings.set(SHARE, false);
        assertTrue(hint("!inq").isEmpty());
        assertTrue(values.get(TARGET).isEmpty());
    }

    @Test
    void sharedPointAndCleanup() {
        chat(BOB);
        // The mark for coordinates in chat has a name already.
        assertTrue(game.services().worldShapes().tagged().stream().filter(group -> "diana".equals(group.category()))
                .flatMap(group -> group.shapes().stream()).noneMatch(Shape.Label.class::isInstance));
        settings.set(DianaShare.LABELS, true);
        assertTrue(game.alerts().contains("title Inquisitor from Bob"));
        assertTrue(game.alerts().contains("sound MOB"));
        assertEquals(List.of("received"), events);
        assertEquals(1L, values.get(RECEIVED).orElseThrow());
        assertEquals("Minos Inquisitor · Bob", values.get(NEAREST).orElseThrow());
        assertEquals(84L, values.get(NEAREST_DISTANCE).orElseThrow());
        assertTrue(game.services().worldShapes().tagged().stream().anyMatch(group -> "diana".equals(group.category())));
        assertEquals(60L, values.get(NEAREST_SECONDS).orElseThrow());
        assertTrue(game.services().worldShapes().shapes().stream().anyMatch(s -> s instanceof Shape.Label l
                && l.position().equals(new Vec3(84.5, 66.8, .5)) && l.throughWalls() && !l.showDistance()
                && l.text().equals("Minos Inquisitor · Bob · 1m")));
        var widget = widget();
        assertNotEquals(Element.EMPTY, widget.content().apply(values));
        settings.set(HUD, false);
        assertEquals(Element.EMPTY, widget.content().apply(values));
        assertNotEquals(Element.EMPTY, widget.content().apply(widget.previewReader()));
        assertEquals(1L, values.get(RECEIVED).orElseThrow());
        chat("Party > Bob: Inquisitor dead!");
        assertEquals("dead", data.getLast().get("reason"));
        chat(BOB);
        chat("☠ Bob was killed by Minos Inquisitor.");
        assertEquals("died", data.getLast().get("reason"));
        chat(BOB);
        now = 61000;
        game.ticks(11);
        assertEquals("expired", data.getLast().get("reason"));
        assertTrue(values.get(NEAREST).isEmpty());
        assertEquals(0L, values.get(RECEIVED).orElseThrow());
    }

    @Test
    void formatsAndSenderSpecificRemoval() {
        chat("Party > Alice: [SBO] x: 84, y: 64, z: 0 | Minos Inquisitor");
        chat("Party > Bob: A MINOS INQUISITOR has spawned near [Foraging Island ] at Coords 92 64 0");
        assertEquals("Minos Inquisitor · Alice + Bob", values.get(NEAREST).orElseThrow());
        chat("Party > Alice: [SBO] Sphinx died");
        assertEquals("Minos Inquisitor · Alice + Bob", values.get(NEAREST).orElseThrow());
        chat("Party > Alice: [SBO] Took 1m 12s to kill the Minos Inquisitor!");
        assertEquals("Minos Inquisitor · Bob", values.get(NEAREST).orElseThrow());
        chat("Party > Bob: Rare Diana Mob dead!");
        assertTrue(values.get(NEAREST).isEmpty());
        chat("Party > Bob: 52 64 0 Sphinx");
        assertEquals("Sphinx · Bob", values.get(NEAREST).orElseThrow());
        settings.set(RECEIVE, false);
        chat(BOB);
        assertEquals(0L, values.get(RECEIVED).orElseThrow());
    }

    @Test
    void arrivalUsesActualReads() {
        chat("Party > Bob: x: 15, y: 64, z: 0 | King Minos");
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        now = 5000;
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        assertEquals("not_found", data.getLast().get("reason"));
        assertTrue(values.get(NEAREST).isEmpty());
    }

    @Test
    void scopeAndSettings() {
        var ritual = values.publish(ValueKey.of("mayor.perk.mythological_ritual.active", Boolean.class));
        settings.set(TOKEN, "!rare");
        chat(DIG);
        chat(BOB);
        assertTrue(hint("!inq").isEmpty());
        assertTrue(hint("!rare").orElseThrow().replacement().isPresent());
        ritual.set(false);
        assertEquals("left_island", data.getLast().get("reason"));
        assertTrue(values.get(TARGET).isEmpty());
        assertTrue(values.get(RECEIVED).isEmpty());
        events.clear();
        chat(DIG);
        chat(BOB);
        assertTrue(hint("!rare").isEmpty());
        ritual.set(true);
        game.accept(new Facts.Location("mini2B", "SKYBLOCK", null, "garden", null));
        chat(DIG);
        chat(BOB);
        assertTrue(events.isEmpty());
        assertTrue(values.get(RECEIVED).isEmpty());
        assertTrue(hint("!rare").isEmpty());
    }

    private final List<String> sent = new ArrayList<>();

    /** The player presses the Share key with its card on screen. */
    private Press share() {
        now += 1000;
        return game.services().shareOffers().press(true, sent::add);
    }

    private void inquisitor(int id, double x) {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new SeenEntity(id, SeenEntity.MOB, "", x, 64, 0, .6, 2),
                new SeenEntity(id + 1, SeenEntity.NAME_TAG, "[Lv90] Minos Inquisitor 12.4M/40M❤", x, 66, 0, .5, 1))));
    }

    @Test
    void oneKeyShares() {
        var shares = game.services().shareOffers();
        shares.setKey("G");
        chat(DIG);
        assertTrue(game.alerts().contains("chat [SBU] Minos Inquisitor! Press G to share it, or type !inq in chat."),
                game.alerts().toString());
        assertTrue(widget().content().apply(values).toString().contains("press G"));
        assertEquals("x: 0, y: 64, z: 0 | Minos Inquisitor", shares.next().orElseThrow().text());
        inquisitor(1, 3);
        assertEquals(Press.SENT, share());
        assertEquals(List.of("pc x: 3, y: 64, z: 0 | Minos Inquisitor"), sent);
        assertTrue(widget().content().apply(values).toString().contains("type !inq"));
        chat("Party > Me: x: 3, y: 64, z: 0 | Minos Inquisitor");
        assertEquals(List.of("ready", "sent"), events);
        assertEquals(Tone.WARNING, hint("/pc !inq").orElseThrow().tone());
        inquisitor(1, 5);
        assertEquals(Press.NOTHING, share());
    }

    @Test
    void oneKeyForOthersOnlyWhenNobodyShared() {
        var shares = game.services().shareOffers();
        shares.setKey("G");
        inquisitor(1, 9);
        assertTrue(shares.next().isEmpty());
        settings.set(SHARE_OTHERS, true);
        settings.set(DianaShare.CHANNEL, "all");
        inquisitor(1, 9);
        assertEquals("all", shares.next().orElseThrow().channel().id());
        chat("Party > Bob: x: 9, y: 64, z: 0 | Minos Inquisitor");
        assertTrue(shares.next().isEmpty());
    }

    /** Its name tag stays about a second. Nobody is called to a dead one. */
    @Test
    void theTagOfADeadOneIsNotOffered() {
        settings.set(SHARE_OTHERS, true);
        var shares = game.services().shareOffers();
        shares.setKey("G");
        inquisitor(1, 9);
        assertTrue(shares.next().isPresent());
        for (String health : List.of("40M", "0")) {
            game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                    new SeenEntity(1, SeenEntity.DEAD, null, 9, 64, 0, .6, 2),
                    new SeenEntity(101, SeenEntity.NAME_TAG, "[Lv750] Minos Inquisitor " + health + "/40M❤", 9, 66, 0, .5, .5))));
            assertTrue(shares.next().isEmpty(), health);
        }
    }

    /** Shot from 30 blocks: the empty spot is too far away to count as proof. */
    @Test
    void aKillFromAfarEndsTheOffer() {
        var shares = game.services().shareOffers();
        shares.setKey("G");
        chat(DIG);
        inquisitor(1, 3);
        inquisitor(1, 30);
        assertTrue(shares.next().isPresent());
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new SeenEntity(1, SeenEntity.DEAD, null, 30, 64, 0, .6, 2))));
        assertTrue(shares.next().isEmpty());
        assertEquals(Press.NOTHING, share());
        assertTrue(values.get(TARGET).isEmpty());
        assertTrue(sent.isEmpty());
    }

    @Test
    void aMobOutOfSightIsNotOfferedForever() {
        var shares = game.services().shareOffers();
        shares.setKey("G");
        chat(DIG);
        inquisitor(1, 3);
        inquisitor(1, 30);
        now += 59_000;
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        assertTrue(shares.next().isPresent());
        now += 1_000;
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        assertTrue(shares.next().isEmpty());
        inquisitor(1, 25);
        assertEquals("x: 25, y: 64, z: 0 | Minos Inquisitor", shares.next().orElseThrow().text());
    }

    @Test
    void aWarpOrAnotherProfileTakesTheOfferAway() {
        var shares = game.services().shareOffers();
        shares.setKey("G");
        chat(DIG);
        inquisitor(1, 3);
        assertTrue(shares.next().isPresent());
        game.warp("mini2B", "hub", "Pear", "b");
        assertTrue(shares.next().isEmpty());
        assertEquals(Press.NOTHING, share());
        assertTrue(sent.isEmpty());
    }

    @Test
    void ourOwnKillReportClearsTheSender() {
        chat(BOB);
        chat("Party > Bob: Minos Inquisitor killed in 1m 12s");
        assertEquals("dead", data.getLast().get("reason"));
    }

    @Test
    void lineToTheNearestSharedMob() {
        chat(BOB);
        var line = new Shape.Guide(new Vec3(84.5, 65, .5), false, Channel.PARTY.color, false);
        assertTrue(game.services().worldShapes().shapes().contains(line));
        settings.set(LINE, false);
        assertTrue(game.services().worldShapes().shapes().stream().noneMatch(Shape.Guide.class::isInstance));
    }
}
