package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GreatSpookTest {
    private static final String QUESTION = "QUICK MATHS! Solve: (10*2)+12*5";
    private static final String SPAWN = "FEAR. A Primal Fear has been summoned!";
    private static final String SPEAK = "[FEAR] Public Speaking Demon: Speak Steve!";
    private Instant now = Instant.parse("2026-10-25T00:00:00Z");
    private ReplayHarness game;
    private Values values;
    private final List<String> events = new ArrayList<>();
    private final List<Map<String, Object>> fields = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        island("hub");
        game.services().triggers().listenAll((id, data) -> {
            if (id.value().startsWith("everyday.great_spook_")) {
                events.add(id.value());
                fields.add(data);
            }
        });
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void island(String name) {
        game.accept(new Facts.Location("mini12", "SKYBLOCK", null, name, null));
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void tab(String text) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                List.of(GameText.of("Info"), GameText.of("Stats:"), GameText.of(" " + text))));
    }

    private ChatFilter.Decision filter(String line) {
        return game.services().chatFilter().decide(line);
    }

    @Test
    void insertsArePure() {
        var insert = filter(QUESTION).inserts().getFirst();
        assertEquals(QUESTION.length(), insert.at());
        assertEquals(" = 80", insert.spans().getFirst().text() + insert.spans().getLast().text());
        assertTrue(insert.spans().getLast().bold());
        assertEquals("Type this in chat. Nothing was sent.", insert.hover().orElseThrow());
        assertTrue(events.isEmpty());
        chat(QUESTION);
        assertEquals(List.of("everyday.great_spook_math"), events);
        assertEquals(Map.of("expression", "(10*2)+12*5", "answer", "80"), fields.getFirst());
        assertEquals(1L, values.get(GreatSpook.MATH_ANSWERED).orElseThrow());
        assertEquals("80", values.get(GreatSpook.MATH_ANSWER).orElseThrow());
        assertTrue(filter("QUICK MATHS! Solve: 1+a").inserts().isEmpty());
        assertEquals(" Say anything in chat", filter("  " + SPEAK).inserts().getFirst().spans().getFirst().text());
        game.kernel().settings().set(GreatSpook.SPEAKING_HINT, false);
        game.kernel().settings().set(GreatSpook.MATH, false);
        assertTrue(filter(SPEAK).inserts().isEmpty());
        assertTrue(filter(QUESTION).inserts().isEmpty());
        chat(QUESTION);
        assertEquals(1, events.size());
    }

    @Test
    void oneNoticeAcrossIslands() {
        chat(SPAWN);
        tab("Fear: 20");
        assertEquals(300L, values.get(GreatSpook.NEXT_FEAR_SECONDS).orElseThrow());
        now = now.plusSeconds(301);
        game.ticks(20);
        assertEquals(List.of("title Primal Fear ready"), game.alerts());
        island("dynamic");
        tab("Speed: 200");
        island("hub");
        game.ticks(20);
        assertEquals(1, game.alerts().size());
        assertEquals(List.of("everyday.great_spook_fear", "everyday.great_spook_ready"), events);
        assertTrue(values.get(GreatSpook.CARD).orElseThrow().toString().contains("Ready"));
        assertEquals(1L, values.get(GreatSpook.FEARS).orElseThrow());
    }

    @Test
    void profileAndReactivation() {
        chat(SPAWN);
        chat("You are playing on profile: Apple");
        chat("Profile ID: 00000000-0000-0000-0000-000000000001");
        assertEquals(1L, values.get(GreatSpook.FEARS_TOTAL).orElseThrow());
        var enabled = io.github.maltenn.skyblockultimate.api.setting.Setting.toggle("everyday.great_spook.enabled", true);
        game.kernel().settings().set(enabled, false);
        game.kernel().features().refresh();
        now = now.plusSeconds(370);
        game.kernel().settings().set(enabled, true);
        game.kernel().features().refresh();
        assertTrue(values.get(GreatSpook.FEAR_READY).orElseThrow());
        assertTrue(game.alerts().isEmpty());
        chat("You are playing on profile: Banana");
        chat("Profile ID: 00000000-0000-0000-0000-000000000002");
        assertTrue(values.get(GreatSpook.ACTIVE).isEmpty());
        assertTrue(values.get(GreatSpook.FEARS_TOTAL).isEmpty());
    }

    @Test
    void statAloneExpiresAndShortestReadyRespectsSettings() {
        tab("Fear: 20");
        assertTrue(values.get(GreatSpook.CARD).isPresent());
        now = now.plusSeconds(900);
        game.ticks(18000);
        assertTrue(values.get(GreatSpook.CARD).isEmpty());
        assertTrue(values.get(GreatSpook.ACTIVE).orElseThrow());
        game.kernel().settings().set(GreatSpook.BASE_SECONDS, 60L);
        game.kernel().settings().set(GreatSpook.READY_NOTICE, false);
        game.kernel().settings().set(GreatSpook.SOUND, "ping");
        chat(SPAWN);
        assertEquals(Map.of("fear", 20L), fields.getFirst());
        now = now.plusSeconds(14);
        game.ticks(280);
        assertEquals(List.of(), game.alerts());
        now = now.plusSeconds(1);
        game.ticks(20);
        assertEquals(List.of("sound PING"), game.alerts());
    }

    @Test
    void quiet() {
        tab("Speed: 200");
        tab("Fear: 0");
        String spoof = "[MVP+] Steve: " + QUESTION;
        assertTrue(filter(spoof).inserts().isEmpty());
        chat(spoof);
        assertFalse(game.hud().happening(Id.of("everyday.great_spook")));
        assertTrue(values.get(GreatSpook.ACTIVE).isEmpty());
        assertTrue(values.get(GreatSpook.FEAR).isEmpty());
        game.accept(new Facts.Location("mini13", "BEDWARS", null, null, null));
        assertTrue(filter(QUESTION).inserts().isEmpty());
        chat(SPAWN);
        assertTrue(events.isEmpty());
        assertTrue(values.get(GreatSpook.CARD).isEmpty());
    }

    @Test
    void unrelatedChatBelowBusyChatBudget() {
        String line = "Guild > Steve: hello!";
        long start = System.nanoTime();
        for (int i = 0; i < 1000; i++) assertTrue(filter(line).inserts().isEmpty());
        assertTrue(System.nanoTime() - start < 400_000_000L);
    }

    @Test
    void sameFearAfterAWarpIsNotActivity() {
        tab("Fear: 20");
        assertTrue(values.get(GreatSpook.CARD).isPresent());
        now = now.plusSeconds(1000);
        game.ticks(18000);
        assertTrue(values.get(GreatSpook.CARD).isEmpty());
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("dynamic");
        tab("Fear: 20");
        assertTrue(values.get(GreatSpook.CARD).isEmpty());
        assertEquals(20L, values.get(GreatSpook.FEAR).orElseThrow());
        tab("Fear: 21");
        assertTrue(values.get(GreatSpook.CARD).isPresent());
    }
}
