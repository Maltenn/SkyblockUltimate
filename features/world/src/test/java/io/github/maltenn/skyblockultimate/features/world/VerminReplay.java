package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

/** Plays the Rift for the tests of vermin and of McGrubber. In a file of its own: javac refuses it otherwise, depending on the order of the files. */
abstract class VerminReplay {
    ReplayHarness harness;
    Settings settings;
    long now;

    @BeforeEach
    void enter(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        harness.showEveryCard();
        settings = harness.kernel().services().get(Settings.class);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        location("rift");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), harness.errors());
    }

    List<Map<String, Object>> listen(String id) {
        List<Map<String, Object>> events = new ArrayList<>();
        harness.services().triggers().listen(Id.of(id), events::add);
        return events;
    }

    void location(String island) {
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    void chat(String line) {
        harness.accept(new Facts.Chat(GameText.of(line), false));
    }

    void profile(int number) {
        chat("Profile ID: 691d6a3" + number + "-23ea-4541-80b5-771facc73b16");
    }

    void menu(String title, String id, String... lines) {
        harness.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        var slot = new SlotItem(23, "minecraft:player_head", id, 1, GameText.of("Item"),
                Arrays.stream(lines).map(GameText::of).toList());
        harness.accept(new Facts.MenuContents(1, List.of(slot)));
    }

    <T> T get(ValueKey<T> key) {
        return harness.session().values().get(key).orElseThrow();
    }

    @Test
    void sessionGoesOnAtTheNextVisit() {
        harness.warp("mini1A", "rift", "Apple", "00000000-0000-0000-0000-000000000001");
        chat("You vacuumed a Fly!");
        chat("You vacuumed a Fly!");
        harness.warp("mini2B", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        now += 60_000;
        harness.warp("mini3C", "rift", "Apple", "00000000-0000-0000-0000-000000000001");
        chat("You vacuumed a Fly!");
        assertEquals(3L, get(RiftVermin.SESSION));
        harness.warp("mini3C", "rift", "Pear", "00000000-0000-0000-0000-000000000002");
        assertEquals(0L, get(RiftVermin.SESSION));
    }
}
