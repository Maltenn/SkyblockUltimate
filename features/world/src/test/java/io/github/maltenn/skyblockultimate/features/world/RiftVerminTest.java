package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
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

class RiftVerminTest extends VerminReplay {
    @Test
    void recentActivityExpiresAndTheCardFollowsTheVacuum() {
        assertFalse(showing());
        for (int i = 0; i < 3; i++) {
            chat("You vacuumed a Fly!");
            now += 10000;
        }
        assertTrue(showing());
        assertEquals(360L, get(RiftVermin.RATE));
        now += 600000;
        harness.ticks(20);
        assertFalse(showing());
        assertTrue(harness.session().values().get(RiftVermin.RATE).isEmpty());
        vacuum(3);
        assertTrue(showing());
        harness.kernel().events().post(new InventorySnapshot(Map.of()));
        assertFalse(showing());
        settings.set(RiftVermin.EVERYWHERE, true);
        assertTrue(showing());
    }

    private boolean showing() {
        harness.hud().frame(new TextCanvas(240, 120), new HudSpace(1400, 1000, 1, 1), Map.of(), null);
        return harness.hud().happening(Id.of("world.rift_vermin"));
    }

    @Test
    void chatBinAndGoal() {
        var kills = listen("world.vermin_vacuumed");
        var goals = listen("world.vermin_goal_reached");
        settings.set(RiftVermin.GOAL, 2L);
        harness.accept(new Facts.Chat(new GameText("You vacuumed a Fly!", "§eYou vacuumed a §r§aFly§r§e!"), false));
        assertEquals(1L, get(RiftVermin.FLY));
        assertEquals(1L, get(RiftVermin.LEFT));
        assertEquals(Map.of("kind", "Fly", "kind_total", 1L, "total", 1L, "session", 1L), kills.getFirst());
        chat("You vacuumed a Silverfish!");
        chat("You vacuumed a Spider!");
        assertEquals(1, goals.size());
        assertEquals(0L, get(RiftVermin.LEFT));
        assertEquals(3L, get(RiftVermin.SESSION));
        menu("Vermin Bin", null, "Vermin Bin: 1,247 Spiders", "Vermin Bin: 2 Flies", "Vermin Bin: 50 Rats");
        assertEquals(1249L, get(RiftVermin.BIN));
        assertEquals(3L, get(RiftVermin.TOTAL));
    }

    @Test
    void itemAndProfileIsolation() {
        profile(1);
        vacuum(17);
        assertEquals(22L, get(RiftVermin.TOTAL));
        assertEquals(0L, get(RiftVermin.SESSION));
        assertEquals(2L, get(RiftVermin.FLY));
        vacuum(18);
        assertEquals(18L, get(RiftVermin.SILVERFISH));
        profile(2);
        assertEquals(0L, get(RiftVermin.TOTAL));
        chat("You vacuumed a Spider!");
        profile(1);
        assertEquals(23L, get(RiftVermin.TOTAL));
        location("hub");
        chat("You vacuumed a Spider!");
        vacuum(99);
        assertTrue(harness.session().values().get(RiftVermin.TOTAL).isEmpty());
        location("rift");
        assertEquals(23L, get(RiftVermin.TOTAL));
        settings.set(Setting.toggle("world.rift_vermin.enabled", true), false);
        harness.kernel().features().refresh();
        assertTrue(harness.session().values().get(RiftVermin.TOTAL).isEmpty());
    }

    @Test
    void aReachedGoalIsAnnouncedOnce() {
        String id = "00000000-0000-0000-0000-000000000001";
        var goals = listen("world.vermin_goal_reached");
        var enabled = Setting.toggle("world.rift_vermin.enabled", true);
        settings.set(RiftVermin.GOAL, 7L);
        harness.warp("mini1A", "rift", "Apple", id);
        vacuum(1);
        chat("You vacuumed a Silverfish!");
        vacuum(2);
        assertEquals(1, goals.size());
        harness.warp("mini2B", "hub", "Apple", id);
        harness.warp("mini3C", "rift", "Apple", id);
        vacuum(2);
        chat("You vacuumed a Fly!");
        assertEquals(1, goals.size());
        settings.set(enabled, false);
        harness.kernel().features().refresh();
        settings.set(enabled, true);
        harness.kernel().features().refresh();
        chat("You vacuumed a Fly!");
        assertEquals(1, goals.size());
    }

    @Test
    void aVacuumReadBeforeTheProfileIdIsNoReachedGoal() {
        var goals = listen("world.vermin_goal_reached");
        settings.set(RiftVermin.GOAL, 10L);
        harness.accept(new Facts.Location("mini4D", "SKYBLOCK", null, "rift", null));
        vacuum(20);
        profile(1);
        vacuum(20);
        assertEquals(0, goals.size());
    }

    @Test
    void theKillThatReachesTheGoalStillSpeaks() {
        var goals = listen("world.vermin_goal_reached");
        settings.set(RiftVermin.GOAL, 7L);
        profile(1);
        vacuum(1);
        assertEquals(0, goals.size());
        chat("You vacuumed a Fly!");
        assertEquals(1, goals.size());
    }

    private void vacuum(int n) {
        var item = RiftMotesTest.stack("TURBOMAX_VACUUM", 1, Map.of(
                "vacuumed_silverfish", n, "vacuumed_spider", 3, "vacuumed_mosquito", 2));
        harness.kernel().events().post(new InventorySnapshot(Map.of(4, item)));
    }
}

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
