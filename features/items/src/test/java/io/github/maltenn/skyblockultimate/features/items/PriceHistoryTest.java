package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.ItemKeyPressed;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PriceHistoryTest {
    private ReplayHarness game;
    private Instant now = Instant.EPOCH;
    private final List<Map<String, Object>> opened = new ArrayList<>();
    private final ItemKeyPressed sword = WikiTitlesTest.hover("Hyperion", Map.of("id", "HYPERION"));
    private final ItemKeyPressed history = new ItemKeyPressed("history", sword.item(), sword.name(),
            sword.lore(), sword.menuTitle());

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listen(Id.of("items.price_history_opened"), opened::add);
    }

    private void post(ItemKeyPressed event) {
        game.kernel().events().post(event);
        assertTrue(game.errors().isEmpty(), game.errors()::toString);
    }

    @Test
    void independentKeys() {
        post(sword);
        assertTrue(opened.isEmpty());
        assertEquals("Page", game.links().confirmations().getFirst().label());
        post(history);
        assertEquals(2, game.links().confirmations().size());
        assertEquals("https://sky.coflnet.com/item/HYPERION",
                game.links().confirmations().getLast().uri().toString());
        assertEquals(List.of(Map.of("name", "Hyperion", "id", "HYPERION")), opened);
        assertTrue(game.links().offers().isEmpty());
    }

    @Test
    void chatDebouncesPerAddress() {
        game.kernel().settings().set(PriceHistory.OPEN, "chat");
        post(history);
        now = now.plusMillis(999);
        post(new ItemKeyPressed("history", sword.item(), "Other", List.of(), Optional.empty()));
        post(new ItemKeyPressed("history", Optional.empty(), "Golden Dragon", List.of(), Optional.empty()));
        assertEquals(2, opened.size());
        assertEquals(Map.of("name", "Golden Dragon", "id", ""), opened.getLast());
        assertEquals("Price history: Golden Dragon", game.links().offers().getLast().text());
        now = now.plusMillis(1);
        post(history);
        assertEquals(3, game.links().offers().size());
        assertTrue(game.links().confirmations().isEmpty());
    }

    @Test
    void anEmptyHandSaysWhatToType() {
        post(new ItemKeyPressed("history", Optional.empty(), "", List.of(), Optional.of("Hub Selector")));
        assertTrue(game.alerts().isEmpty(), "a key on an empty slot stays quiet");
        post(new ItemKeyPressed("history", Optional.empty(), "", List.of(), Optional.empty()));
        assertEquals(List.of("chat [SBU] Hold an item or type a name: /sbu history hyperion"), game.alerts());
        assertTrue(opened.isEmpty());
    }

    @Test
    void disabled() {
        game.kernel().settings().set(Setting.toggle("items.price_history.enabled", true), false);
        game.kernel().features().refresh();
        post(history);
        assertTrue(game.links().confirmations().isEmpty());
        assertTrue(game.links().offers().isEmpty());
        assertTrue(opened.isEmpty());
    }
}
