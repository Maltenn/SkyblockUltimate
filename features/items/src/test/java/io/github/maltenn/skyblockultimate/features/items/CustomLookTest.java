package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.api.item.ItemLooks.Glint;
import io.github.maltenn.skyblockultimate.api.item.ItemLooks.Look;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.item.ItemLookRegistry;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CustomLookTest {
    private final UUID account = UUID.randomUUID();
    private ReplayHarness game;
    private ItemLookRegistry looks;
    private ValuePublisher<SkyblockItem> held;

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        looks = game.services().itemLooks();
        install(looks, account);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        held = game.kernel().services().get(Values.class).publish(SkyblockValues.HELD_ITEM);
        hold("one");
    }

    private static void install(ItemLookRegistry registry, UUID id) {
        registry.install(id, "stick"::equals, prefix -> List.of("stick"));
    }

    private void hold(String key) {
        held.set(ItemReader.read(Map.of("id", "SWORD", "uuid", key), "Real", List.of(), 1).orElseThrow());
    }

    private String run(String input) {
        return game.services().modCommands().run("look " + input).text();
    }

    @Test void onlyTheHeldUuidAndRealFacts() {
        hold("");
        assertTrue(run("name Fake").contains("UUID"));
        assertTrue(looks.empty());
        hold("one");
        run("name Fake");
        run("model stick");
        hold("two");
        assertNull(looks.find("two"));
        run("undo");
        assertEquals("stick", looks.find("one").model());
        hold("one");
        var real = game.kernel().services().get(Values.class).get(SkyblockValues.HELD_ITEM).orElseThrow();
        assertEquals("Real", real.name());
        game.prices().lowestBin("SWORD", 5000000);
        assertEquals(5000000, game.prices().value(real).orElseThrow());
        assertTrue(game.services().itemGuard().check(real, Action.DROP).orElseThrow().contains("worth"));
    }

    @Test void colorsLimitsAndBadInput() {
        run("name Rare&b&lBlue&rBack");
        var spans = looks.find("one").name();
        assertEquals(-1, spans.getFirst().rgb());
        assertEquals(0x55ffff, spans.get(1).rgb());
        assertTrue(spans.get(1).bold());
        assertFalse(spans.getLast().bold());
        assertEquals(-1, spans.getLast().rgb());
        run("name &6" + "A".repeat(48));
        var saved = looks.saved();
        for (var bad : List.of("&Khidden", "\u00a7khidden", "&b", "A".repeat(49))) {
            run("name " + bad);
            assertEquals(saved, looks.saved());
        }
        assertTrue(run("model nonsense").contains("Unknown"));
        assertEquals(saved, looks.saved());
        assertEquals(List.of("look model stick"), game.services().modCommands().suggest("look model st"));
    }

    @Test void undoResetWarpAndOff() {
        run("glint on");
        run("glint off");
        assertEquals(Glint.OFF, looks.find("one").glint());
        run("undo");
        assertEquals(Glint.ON, looks.find("one").glint());
        run("glint normal");
        assertTrue(looks.empty());
        run("name Blade");
        run("reset");
        assertTrue(looks.empty());
        run("undo");
        assertTrue(run("list").contains("Blade"));
        try (var stream = game.kernel().services().get(Values.class)
                .publish(io.github.maltenn.skyblockultimate.api.text.DisplayMasks.STREAMER)) {
            stream.set(true);
            assertFalse(run("list").contains("Blade"));
        }
        run("glint off");
        game.warp("mini2B", "hub", "Apple", "apple");
        assertEquals("Blade", looks.find("one").name().getFirst().text());
        hold("one");
        run("undo");
        assertEquals(Glint.NORMAL, looks.find("one").glint());
        game.kernel().settings().set(Setting.toggle("items.custom_look.enabled", true), false);
        game.kernel().features().refresh();
        assertNull(looks.find("one"));
        assertFalse(looks.saved().isEmpty());
    }

    @Test void seenItemsSurviveEviction() {
        for (int i = 0; i < 200; i++) {
            hold("item" + i);
            run("glint on");
        }
        assertNotNull(looks.find("item0"));
        hold("new");
        run("glint off");
        assertEquals(200, looks.saved().size());
        assertNull(looks.find("item1"));
        assertNotNull(looks.find("item0"));
        run("undo");
        assertNotNull(looks.find("item1"));
    }

    @Test void restartAccountAndDamage(@TempDir Path dir) throws Exception {
        var registry = new ItemLookRegistry(dir, Runnable::run, ignored -> {});
        install(registry, account);
        var data = Map.of("one", new Look(CustomLook.parse("&bBlade"), Glint.ON, "stick"));
        registry.show().set(data);
        install(registry, UUID.randomUUID());
        assertTrue(registry.saved().isEmpty());
        install(registry, account);
        assertEquals(data, registry.saved());
        Files.writeString(dir.resolve(account + ".json"), "{broken");
        install(registry, account);
        assertTrue(registry.saved().isEmpty());
    }

    @Test void aDamagedFileFallsBackToThePreviousSave(@TempDir Path dir) throws Exception {
        var registry = new ItemLookRegistry(dir, Runnable::run, ignored -> {});
        install(registry, account);
        var first = Map.of("one", new Look(CustomLook.parse("Blade"), Glint.ON, ""));
        var file = dir.resolve(account + ".json");
        for (var bad : List.of("{broken", "", "{\"version\":1}",
                "{\"version\":1,\"looks\":{\"one\":{\"name\":[],\"glint\":\"NORMAL\",\"model\":\"\"}}}")) {
            registry.show().set(first);
            registry.show().set(Map.of("two", new Look(List.of(), Glint.OFF, "")));
            Files.writeString(file, bad);
            install(registry, account);
            assertEquals(first, registry.saved(), bad);
        }
    }
}
