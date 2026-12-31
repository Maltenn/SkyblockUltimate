package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockArea;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.domain.fact.Fact;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.world.AreaFact;
import io.github.maltenn.skyblockultimate.testkit.Recording;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A run as the live server sent it: F5 alone as a Mage, 2026-12-29, twelve minutes. Positions are rounded and blocks worn
 * on heads left out. The timeline is written to {@code build/real-run.txt}: read it after changing what a card says.
 */
class RealRunTest {
    private static final Path LIVE = Path.of("../../testkit/src/test/resources/recordings/live/2026-12-29-f5-solo-mage.jsonl.gz");

    @Test
    void aRealRunAlone(@TempDir Path folder) throws java.io.IOException {
        long[] now = {Instant.parse("2026-12-29T18:00:00Z").toEpochMilli()};
        var motion = new AnimationClock();
        var game = ReplayHarness.withMotion(folder, (InstantSource) () -> Instant.ofEpochMilli(now[0]), motion,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        Map<String, Integer> up = new TreeMap<>();
        List<String> log = new ArrayList<>();
        int found = 0;
        long[] kills = new long[2];
        Map<String, String> before = new TreeMap<>();
        var facts = Recording.read(LIVE).facts();
        long start = facts.getFirst().tick();
        long tick = start;
        for (var timed : facts) {
            for (; tick < timed.tick(); tick++) {
                now[0] += 50;
                game.ticks(1);
                if (tick % 5 == 0) {
                    motion.advanceMillis(250);
                    game.hud().frame(new TextCanvas(1, 1), HudSpace.of(960, 540, 2, game.hud().layout()), Map.of(), null);
                }
                if (tick % 20 != 0) continue;
                Map<String, String> cards = new TreeMap<>();
                for (var id : game.hud().drawnRects().keySet()) {
                    if (game.hud().onScreen(id)) cards.put(id.value(), game.hud().text(id).replace('\n', '|'));
                }
                long second = (tick - start) / 20;
                cards.forEach((id, text) -> {
                    up.merge(id, 1, Integer::sum);
                    if (!shape(text).equals(shape(before.getOrDefault(id, "")))) log.add(second + " " + id + ": " + text);
                });
                before.keySet().stream().filter(id -> !cards.containsKey(id)).forEach(id -> log.add(second + " -" + id));
                before.clear();
                before.putAll(cards);
            }
            int heard = game.said().size();
            game.accept(ceiling(timed.fact(), game));
            found += "found".equals(game.kernel().services().get(Values.class).get(LividFinder.STATE).orElse("")) ? 1 : 0;
            kills[0] = Math.max(kills[0], game.kernel().services().get(Values.class).get(StarredMobs.STARRED_KILLS).orElse(0L));
            kills[1] = Math.max(kills[1], game.kernel().services().get(Values.class).get(StarredMobs.MINIBOSS_KILLS).orElse(0L));
            game.said().stream().skip(heard).forEach(line -> log.add((timed.tick() - start) / 20 + " said " + line));
        }
        java.nio.file.Files.createDirectories(Path.of("build"));
        java.nio.file.Files.write(Path.of("build", "real-run.txt"), log);
        assertEquals(List.of(), game.errors());
        assertEquals(game.said().stream().distinct().toList(), game.said(), "nothing twice");
        assertTrue(found > 100, "the real Livid stood out: " + found);
        assertTrue(kills[0] > 50, "starred mobs are known by the star after the icons: " + kills[0]);
        assertTrue(kills[1] >= 1, "the Lost Adventurer of the run");
        assertFalse(up.containsKey("dungeons.teammates"), "no team to look after: " + up);
        assertTrue(up.getOrDefault("dungeons.score", 0) > 600, up.toString());
        assertTrue(up.getOrDefault("dungeons.copilot", 0) > 400, up.toString());
    }

    /** Recordings hold no blocks. His real one was "Hockey Livid", so the ceiling hung red all along. */
    private static Fact ceiling(Fact fact, ReplayHarness game) {
        if (!(fact instanceof Facts.Entities read)) return fact;
        var rows = new ArrayList<>(read.entities());
        for (var asked : game.session().mobs().areaRequests()) {
            if (LividSignal.CEILING.contains(asked.min())) {
                rows.add(AreaFact.encode(new BlockArea(asked.min(), 1, 1, 1, List.of("minecraft:red_wool"))));
            }
        }
        return new Facts.Entities(read.self(), read.x(), read.y(), read.z(), rows);
    }

    private static String shape(String text) {
        return text.replaceAll("\\d+", "#");
    }
}
