package io.github.maltenn.skyblockultimate.bench;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.features.everyday.ChatCompact;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class PayoutChatTest {
    private static final String EDGE = "▬".repeat(64);
    private static final String PROFILE = "00000000-0000-0000-0000-000000000001";
    private Instant now;
    private ReplayHarness game;
    private final List<String> summaries = new ArrayList<>();

    @Test void displayOnlyAcrossModules(@TempDir Path dir) {
        var plain = replay(dir.resolve("plain"), false);
        assertTrue(summaries.isEmpty());
        assertEquals(plain, replay(dir.resolve("compact"), true));
        assertEquals(List.of("Superpairs · 149k XP", "Superpairs · Thunderlord V · 149k XP",
                "Lunch egg · New: Arnie (Common) · +2, +0.003x", "Hitman egg · Solomon again · +6.76M chocolate",
                "Chest · 537 Gemstone Powder"), summaries);
    }

    private Map<String, List<Map<String, Object>>> replay(Path dir, boolean enabled) {
        now = SkyblockCalendar.startOfDay(400L * 372).plusSeconds(700);
        game = ReplayHarness.withServices(dir, () -> now, Bench.modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1", "dynamic", "Apple", PROFILE);
        var settings = game.kernel().settings();
        settings.set(ChatCompact.CHESTS, enabled);
        settings.set(ChatCompact.RABBITS, enabled);
        settings.set(ChatCompact.EXPERIMENTS, enabled);
        var events = new LinkedHashMap<String, List<Map<String, Object>>>();
        for (String id : List.of("items.experiment_claimed", "everyday.rabbit_found", "world.hoppity_egg_found",
                "items.hitman_claimed", "mining.chest_opened", "mining.nucleus_profit_run",
                "mining.corpse_looted", "mining.fossil_profit_dig")) events.put(id, new ArrayList<>());
        game.services().triggers().listenAll((id, fields) -> {
            var hits = events.get(id.value());
            if (hits != null) hits.add(fields);
        });
        game.accept(new Facts.MenuOpened(1, GameText.of("Experimentation Table"), 54));
        game.accept(new Facts.MenuClosed(1));
        send("You claimed the Superpairs rewards!", " +149k Enchanting Exp", " +Thunderlord V");
        advance();
        game.warp("mini2", "hub", "Apple", PROFILE);
        send("HOPPITY'S HUNT You found a Chocolate Lunch Egg near the Diamond Essence Shop!",
                "HOPPITY'S HUNT You found Arnie (COMMON)!", "NEW RABBIT! +2 Chocolate and +0.003x Chocolate per second!",
                "HOPPITY'S HUNT You found a Hitman Egg!", "HOPPITY'S HUNT You found Solomon (LEGENDARY)!",
                "DUPLICATE RABBIT! +6,759,912 Chocolate");
        advance();
        game.warp("mini3", "crystal_hollows", "Apple", PROFILE);
        send(EDGE, "  CHEST LOCKPICKED ", "  REWARDS", "    Gemstone Powder x537", EDGE);
        send("You've earned a Crystal Loot Bundle!", EDGE, "  CRYSTAL NUCLEUS LOOT BUNDLE", "  REWARDS",
                "    Gemstone Powder x2,500", EDGE);
        advance();
        game.warp("mini4", "mining_3", "Apple", PROFILE);
        send(EDGE, "  UMBER CORPSE LOOT! ", "    Glacite Powder x5,000", EDGE,
                EDGE, "  EXCAVATION COMPLETE ", "    Tusk Fossil", "    Fossil Dust x12", EDGE);
        advance();
        assertEquals(List.of(), game.errors());
        events.forEach((id, hits) -> assertEquals(id.equals("everyday.rabbit_found") ? 2 : 1, hits.size(), id));
        assertEquals(149000L, events.get("items.experiment_claimed").getFirst().get("xp"));
        return events;
    }

    private void advance() {
        now = now.plusSeconds(6);
        game.ticks(25);
    }

    private void send(String... lines) {
        for (String line : lines) {
            game.accept(new Facts.Chat(GameText.of(line), false));
            var result = game.services().chatFilter().decide(line);
            if (!result.block().isEmpty()) {
                summaries.add(result.replacement().orElseThrow());
                result.onHoverCompact().orElseThrow().run();
            }
        }
    }
}
