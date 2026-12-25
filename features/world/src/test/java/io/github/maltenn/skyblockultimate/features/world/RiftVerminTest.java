package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.world.Shape;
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
    void outlinesVerminWithTheVacuumInTheHand() {
        var hand = harness.session().values().publish(SkyblockValues.HELD_ITEM);
        String[] skins = RiftSkins.VERMIN.toArray(String[]::new);
        area("West Village");
        see(head(1, skins[0], 9));
        assertTrue(harness.services().worldShapes().shapes().isEmpty());
        hand.set(RiftMotesTest.stack("TURBOMAX_VACUUM", 1, Map.of()));
        see(head(1, skins[0], 9), head(2, skins[1], 5), head(3, "ab", 2),
                body(4, 3, 8), body(5, 4, 20), head(6, skins[0], 60));
        var boxes = harness.services().worldShapes().shapes().stream().map(Shape.Outline.class::cast).toList();
        assertEquals(3, boxes.size());
        assertTrue(boxes.stream().noneMatch(Shape.Outline::throughWalls));
        assertEquals(3, boxes.getFirst().box().center().x(), "the nearest comes first and stands out");
        assertNotEquals(boxes.get(0).argb(), boxes.get(1).argb());
        assertEquals(boxes.get(1).argb(), boxes.get(2).argb());
        assertEquals(3L, get(VerminMarks.NEAR));
        see();
        assertEquals(0L, get(VerminMarks.NEAR));
        assertTrue(harness.services().worldShapes().shapes().isEmpty());
        see(head(1, skins[0], 9));
        for (Runnable end : List.<Runnable>of(() -> area("Wyld Woods"), hand::clear,
                () -> settings.set(RiftVermin.OUTLINE, false))) {
            assertEquals(1, harness.services().worldShapes().shapes().size());
            end.run();
            assertTrue(harness.services().worldShapes().shapes().isEmpty());
            see(head(1, skins[0], 9));
            assertTrue(harness.services().worldShapes().shapes().isEmpty());
            area("Infested House");
            hand.set(RiftMotesTest.stack("TURBOMAX_VACUUM", 1, Map.of()));
            see(head(1, skins[0], 9));
        }
        assertTrue(harness.services().worldShapes().shapes().isEmpty());
    }

    private void area(String name) {
        harness.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("\u23e3 " + name))));
    }

    private static Facts.SeenEntity head(int id, String skin, double x) {
        return new Facts.SeenEntity(id, Facts.SeenEntity.HEAD, "texture:" + skin, x, 64, 0, .5, 2, 4L);
    }

    private static Facts.SeenEntity body(int id, double x, double health) {
        return new Facts.SeenEntity(id, Facts.SeenEntity.BODY, "minecraft:silverfish", x, 64, 0, .4, .3, "", 1L, health, health);
    }

    private void see(Facts.SeenEntity... seen) {
        harness.accept(new Facts.Entities("Me", 0, 64, 0, List.of(seen)));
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
