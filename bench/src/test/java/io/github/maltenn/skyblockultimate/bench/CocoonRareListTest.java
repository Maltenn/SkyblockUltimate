package io.github.maltenn.skyblockultimate.bench;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.features.combat.Cocoons;
import io.github.maltenn.skyblockultimate.features.world.RarePatterns;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The mobs that hold our warp keys are the ones fishing and Diana call rare. */
class CocoonRareListTest {
    private Instant now = Instant.EPOCH;

    @Test void everyRareMobIsKnown(@TempDir Path dir) throws IOException {
        var game = ReplayHarness.withServices(dir, () -> now, Bench.modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        var values = game.session().values();
        var rare = new ArrayList<>(RarePatterns.MOB.examples());
        var common = new ArrayList<String>();
        try (var in = Cocoons.class.getResourceAsStream("/data/fishing/sea_creatures.csv")) {
            for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().skip(1).toList()) {
                String[] fields = line.split(",", 6);
                (fields[4].equals("true") ? rare : common).add(fields[1]);
            }
        }
        assertTrue(rare.size() > 20 && common.size() > 20);
        for (var list : List.of(rare, common)) {
            for (String mob : list) {
                game.accept(new Facts.Chat(GameText.of("CAUGHT! You cocooned a " + mob + "!"), false));
                assertEquals(list == rare, values.get(Cocoons.RARE).isPresent(), mob);
                now = now.plusSeconds(30);
                game.ticks(20);
            }
        }
        assertEquals(List.of(), game.errors());
    }
}
