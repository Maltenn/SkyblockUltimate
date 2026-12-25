package io.github.maltenn.skyblockultimate.bench;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.skyblock.PayoutPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.MetalPatterns;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.everyday.ChatFilters;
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
                "Chest · 537 Gemstone Powder", "Jade Crystal · 1/5", "Nucleus run done",
                "Contest rewards · 8 gold · 271 tickets · 2,293 Bits"), summaries);
    }

    private Map<String, List<Map<String, Object>>> replay(Path dir, boolean enabled) {
        now = SkyblockCalendar.startOfDay(400L * 372).plusSeconds(700);
        game = ReplayHarness.withServices(dir, () -> now, Bench.modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1", "dynamic", "Apple", PROFILE);
        var settings = game.kernel().settings();
        settings.set(ChatCompact.CHESTS, enabled);
        settings.set(ChatCompact.RABBITS, enabled);
        settings.set(ChatCompact.EXPERIMENTS, enabled);
        settings.set(ChatCompact.CONTEST, enabled);
        settings.set(ChatCompact.NUCLEUS, enabled);
        settings.set(ChatFilters.METAL_ON, enabled);
        settings.set(ChatFilters.SPADE_ON, enabled);
        var events = new LinkedHashMap<String, List<Map<String, Object>>>();
        for (String id : List.of("items.experiment_claimed", "everyday.rabbit_found", "world.hoppity_egg_found",
                "diana.chain_dug", "garden.contest_claimed", "items.hitman_claimed", "mining.chest_opened", "mining.nucleus_profit_run",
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
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(new Vec3(1, 70, 1)); }
        });
        game.warp("mini7", "hub", "Apple", PROFILE);
        var term = Election.Term.at(now);
        game.election(Optional.of(new Election.Snapshot("Diana", "Diana",
                List.of(new Election.Perk("Mythological Ritual", "")), Optional.empty(),
                term.year(), now, List.of(), term.open(now))));
        assertEquals(true, game.session().values().get(Id.of("mayor.perk.mythological_ritual.active")).orElseThrow());
        var heard = new ArrayList<String>();
        var listener = game.chat().on(Id.of("bench.spade"),
                PayoutPatterns.SPADE, match -> heard.add(match.text()));
        try (listener) {
            for (var line : PayoutPatterns.SPADE.examples()) {
                assertEquals(enabled, game.services().chatFilter().decide(line).hide());
                game.accept(new Facts.Chat(GameText.of(line), false));
            }
            assertEquals(PayoutPatterns.SPADE.examples(), heard);
        }
        send("You dug out a Griffin Burrow! (2/4)");
        advance();
        if (enabled) assertEquals(5L, hidden("spade"));
        game.warp("mini3", "crystal_hollows", "Apple", PROFILE);
        send(EDGE, "  CHEST LOCKPICKED ", "  REWARDS", "    Gemstone Powder x537", EDGE);
        heard.clear();
        String detector = "You found Gemstone Powder x147 with your Metal Detector!";
        var metal = game.chat().on(Id.of("bench.detector"), MetalPatterns.FOUND, match -> heard.add(match.text()));
        try (metal) {
            send(detector, "PICK IT UP!");
            assertEquals(List.of(detector), heard);
        }
        send(EDGE, "  ✦ CRYSTAL FOUND (1/5)", "   Jade Crystal", EDGE);
        send(EDGE, "You've earned a Crystal Loot Bundle!", "Pick it up near the Nucleus Vault!", EDGE);
        send(EDGE, "  CRYSTAL NUCLEUS LOOT BUNDLE", "  REWARDS",
                "    Gemstone Powder x2,500", EDGE);
        advance();
        if (enabled) assertEquals(2L, hidden("metal"));
        send(EDGE, "  ✦ CRYSTAL FOUND (1/5)", "   Jade Crystal");
        game.warp("mini5", "crystal_hollows", "Apple", PROFILE);
        send(EDGE);
        game.warp("mini6", "garden", "Apple", PROFILE);
        send("  FARMING CONTEST REWARDS CLAIMED", "   » Sunflower Contest on Autumn 31st, Year 472",
                "  REWARDS", "    +8 gold medals", "    Jacob's Ticket x271", "    +2,293 Bits");
        advance();
        assertEquals(271L, events.get("garden.contest_claimed").getFirst().get("tickets"));
        game.warp("mini4", "mining_3", "Apple", PROFILE);
        send(EDGE, "  UMBER CORPSE LOOT! ", "    Glacite Powder x5,000", EDGE,
                EDGE, "  EXCAVATION COMPLETE ", "    Tusk Fossil", "    Fossil Dust x12", EDGE);
        advance();
        assertEquals(List.of(), game.errors());
        events.forEach((id, hits) -> assertEquals(id.equals("everyday.rabbit_found") ? 2 : 1, hits.size(), id));
        assertEquals(149000L, events.get("items.experiment_claimed").getFirst().get("xp"));
        return events;
    }

    private long hidden(String category) {
        return game.session().values().get(ValueKey.of("chat_filter.hidden_" + category, Long.class)).orElseThrow();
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
