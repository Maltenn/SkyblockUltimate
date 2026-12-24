package io.github.maltenn.skyblockultimate.testkit;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** A Fairy Soul hunt and a Hideyho search on the Safari: two modules that do not know each other, and always one line. */
class SafariLinesTest {
    private static final int SOUL = 0xE08CFF, HIDEYHO = 0x75CFFF;
    private static final String HIDE = "[MOB] Hideyho: No peeking!", FOUND = "[MOB] Hideyho: Aah! You found me!";
    private static final Set<String> FEATURES = Set.of("foraging.safari", "world.fairy_souls", "world.walked_paths");

    private ReplayHarness game;
    private Vec3 feet = new Vec3(-49.5, 68, 22.5);
    private long now;

    @BeforeEach
    void start(@TempDir Path folder) throws Exception {
        var modules = Stream.of(new io.github.maltenn.skyblockultimate.features.world.GeneratedModule(),
                        new io.github.maltenn.skyblockultimate.features.foraging.GeneratedModule())
                .flatMap(provider -> provider.modules().stream()).map(module -> new ModuleDescriptor(module.id(), module.dependsOn(),
                        module.features().stream().filter(f -> FEATURES.contains(f.id().value())).toList()))
                .toArray(ModuleDescriptor[]::new);
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), modules);
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(feet); }
        });
        warp("safari");
        // The list of souls loads in the background.
        var total = ValueKey.of("world.fairy_souls_island_total", Long.class);
        for (int i = 0; i < 500 && game.kernel().services().get(Values.class).get(total).isEmpty(); i++) {
            Thread.sleep(10);
            game.ticks(1);
        }
    }

    @AfterEach
    void healthy() { assertEquals(List.of(), game.errors()); }

    private void warp(String mode) {
        game.warp("mini" + now, mode, "Apple", "00000000-0000-0000-0000-000000000001");
        seconds(2);
    }

    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }

    private void hunt(String count) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Fairy Souls Guide"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(1, "minecraft:player_head", null, 1,
                GameText.of("Critter Safari"), List.of(GameText.of("Fairy Souls: " + count))))));
        game.accept(new Facts.MenuClosed(1));
    }

    /** Colours of the lines in the world. */
    private Set<Integer> lines() {
        var colours = new java.util.HashSet<Integer>();
        for (Shape shape : game.services().worldShapes().shapes()) {
            if (shape instanceof Shape.Line line) colours.add(line.argb() & 0xFFFFFF);
            if (shape instanceof Shape.Guide guide) colours.add(guide.argb() & 0xFFFFFF);
        }
        return colours;
    }

    private void seconds(int count) {
        for (int i = 0; i < count; i++) {
            now += 1000;
            game.accept(new Facts.Entities("Me", feet.x(), feet.y(), feet.z(), List.of()));
            game.ticks(20);
        }
    }

    /** This line and no other, at once and on every tick after that. */
    private void only(int colour) {
        for (int i = 0; i < 100; i++) {
            assertEquals(Set.of(colour), lines(), "tick " + i);
            if (i % 20 == 0) game.accept(new Facts.Entities("Me", feet.x(), feet.y(), feet.z(), List.of()));
            game.ticks(1);
        }
    }

    @Test
    void theSearchFirstAndTheHuntAgainAfterIt() {
        assertEquals(Set.of(), lines(), "quiet before either");
        hunt("0/4");
        seconds(1);
        only(SOUL);
        chat(HIDE);
        only(HIDEYHO);
        chat(FOUND);
        only(SOUL);
        chat(HIDE);
        only(HIDEYHO);
        // The hunt ends first.
        hunt("4/4");
        only(HIDEYHO);
        chat(FOUND);
        assertEquals(Set.of(), lines());
    }

    @Test
    void aHuntThatStartsDuringASearchWaits() {
        chat(HIDE);
        seconds(1);
        only(HIDEYHO);
        hunt("0/4");
        only(HIDEYHO);
        // Nobody finds him: the search runs out after five minutes.
        seconds(290);
        assertEquals(Set.of(HIDEYHO), lines());
        seconds(12);
        only(SOUL);
    }

    @Test
    void aWarpEndsTheSearchAndNotTheHunt() {
        hunt("0/4");
        chat(HIDE);
        seconds(1);
        only(HIDEYHO);
        warp("safari");
        only(SOUL);
        chat(HIDE);
        only(HIDEYHO);
        warp("hub");
        assertFalse(lines().contains(HIDEYHO));
        warp("safari");
        only(SOUL);
    }
}
