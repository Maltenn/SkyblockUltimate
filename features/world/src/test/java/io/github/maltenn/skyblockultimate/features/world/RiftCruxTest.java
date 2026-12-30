package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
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

class RiftCruxTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private long now = 1000;

    @BeforeEach
    void boot(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        game.showEveryCard();
        settings = game.kernel().settings();
        values = game.kernel().services().get(Values.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("rift");
        profile(1);
    }

    private void island(String name) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, name, null));
    }

    private void profile(int id) {
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: " + (id == 1 ? "Apple" : "Banana")), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-00000000000" + id), false));
    }

    private List<Map<String, Object>> listen(Id id) {
        List<Map<String, Object>> events = new ArrayList<>();
        game.services().triggers().listen(id, events::add);
        return events;
    }

    @AfterEach
    void clean() { assertEquals(List.of(), game.errors()); }

    private void snapshot(String line) {
        var item = new SkyblockItem("CRUX_RING", Optional.empty(), "Crux Ring", List.of(line), 1,
                Optional.empty(), "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(),
                Optional.empty(), Map.of());
        game.kernel().events().post(new InventorySnapshot(Map.of(23, item)));
    }

    @Test
    void inventoryAndMenu() {
        var tiers = listen(RiftCrux.TIER_UP);
        var maxed = listen(RiftCrux.COMPLETE);
        snapshot("I Volt: 42/50");
        assertEquals(84.0, values.get(RiftCrux.OVERALL).orElseThrow());
        assertEquals(8, values.get(RiftCrux.NEXT_LEFT).orElseThrow());
        assertEquals("Volt", values.get(RiftCrux.NEXT).orElseThrow());
        assertTrue(tiers.isEmpty());
        snapshot("II Volt: 1/80");
        snapshot("II Volt: 1/80");
        assertEquals(List.of(Map.of("kind", "Volt", "tier", 2L, "left_next", 79L)), tiers);
        assertEquals("Crux: Volt tier 2", values.get(ValueKey.of("sbu.alert.line", String.class)).orElseThrow());
        game.accept(new Facts.MenuOpened(1, GameText.of("Storage"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(3, "minecraft:player_head", null, 1,
                GameText.of("Crux Artifact"), List.of(GameText.of("III Volt: MAXED!"))))));
        assertEquals(1L, values.get(RiftCrux.MAXED).orElseThrow());
        assertEquals(2, tiers.size());
        assertEquals(List.of(Map.of("kinds", 1L)), maxed);
        island("hub");
        snapshot("I Volt: 4/5");
        assertTrue(values.get(RiftCrux.KINDS).isEmpty());
        assertFalse(game.hud().widgets().contains(Id.of("world.rift_crux")));
    }

    @Test
    void estimatesStayLocal() {
        var likely = listen(RiftCrux.LIKELY);
        snapshot("II Volt: 8/10");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ Dreadfarm"))));
        game.kernel().events().post(new MobDied(1, "Volt", OptionalLong.empty(), List.of(), false));
        assertTrue(values.get(RiftCrux.HERE_LEFT).isEmpty());
        var kill = new MobDied(2, "Volt", OptionalLong.empty(), List.of(), true);
        game.kernel().events().post(kill);
        assertEquals(1L, values.get(RiftCrux.HERE_LEFT).orElseThrow());
        game.hud().setExpanded(true);
        var canvas = new TextCanvas(200, 100);
        game.hud().frame(canvas, new HudSpace(1200, 900, 1, 1), Map.of(), null);
        assertTrue(canvas.toString().contains("~9/10"), canvas.toString());
        snapshot("II Volt: 8/10");
        game.kernel().events().post(kill);
        game.kernel().events().post(kill);
        assertEquals(List.of(Map.of("kind", "Volt", "tier", 3L)), likely);
        settings.set(RiftCrux.ESTIMATE, false);
        assertEquals(2L, values.get(RiftCrux.HERE_LEFT).orElseThrow());
        profile(2);
        assertTrue(values.get(RiftCrux.KINDS).isEmpty());
        snapshot("III Shy: 1/6");
        profile(1);
        assertEquals("Volt", values.get(RiftCrux.NEXT).orElseThrow());
    }
}
