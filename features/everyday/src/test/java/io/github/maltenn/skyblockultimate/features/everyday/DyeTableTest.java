package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.everyday.DyeTable.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.jupiter.api.Test;

class DyeTableTest {
    @Test void everyDyeSaysHowToGetIt() {
        assertEquals(70, DyeTable.ALL.size());
        var keys = new HashSet<String>();
        for (Dye dye : DyeTable.ALL) {
            boolean played = dye.way() == Way.PLAY || dye.way() == Way.COINS;
            assertEquals(played, !dye.sources().isEmpty(), dye.name());
            assertEquals(dye.way() == Way.BUY, dye.cost() > 0, dye.name());
            assertFalse(dye.from().isEmpty(), dye.name());
            if (played) assertFalse(dye.unit().isEmpty(), dye.name());
            if (dye.mix()) {
                assertTrue(dye.perHour() > 0, dye.name());
                assertEquals(100, dye.sources().stream().mapToDouble(Source::per).sum(), 1.5, dye.name());
            }
            for (Source source : dye.sources()) {
                assertTrue(keys.add(source.key()), source.key());
                assertTrue(source.oneIn() >= 400, source.key());
                assertEquals(dye.meter().isPresent(), source.xp() > 0, source.key());
            }
        }
    }

    @Test void everyChanceNamesAUsableSource() throws Exception {
        try (var in = DyeTable.class.getResourceAsStream("/data/everyday/dye_sources.tsv")) {
            for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().filter(l -> !l.startsWith("#")).toList()) {
                String source = line.split("\t", -1)[7];
                assertTrue(source.startsWith("NotEnoughUpdates-REPO ") || source.startsWith("Hypixel, patch notes ")
                        || source.startsWith("DyeAddons ") || source.startsWith("Fandom, "), line);
            }
        }
    }
}
