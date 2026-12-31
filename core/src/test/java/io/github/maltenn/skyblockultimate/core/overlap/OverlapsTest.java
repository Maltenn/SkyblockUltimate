package io.github.maltenn.skyblockultimate.core.overlap;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OverlapsTest {
    @TempDir Path config;

    private static Optional<Boolean> on(String json, String switches) {
        return Overlaps.on((JsonObject) JsonParser.parseString(json), switches);
    }

    @Test
    void readsSwitchesThatHangTogether() {
        String json = "{a:{on:true,off:false,mode:'EVENT',none:'OFF',list:[1]}}";
        assertEquals(Optional.of(true), on(json, "a.on"));
        assertEquals(Optional.of(false), on(json, "a.off"));
        assertEquals(Optional.of(true), on(json, "a.mode"));
        assertEquals(Optional.of(false), on(json, "a.none"));
        assertEquals(Optional.empty(), on(json, "a.list"));
        assertEquals(Optional.empty(), on(json, "a.gone.deeper"));
        assertEquals(Optional.of(true), on(json, "a.off|a.on"));
        assertEquals(Optional.of(false), on(json, "a.off+a.on"));
        assertEquals(Optional.of(false), on(json, "a.off+a.gone"), "one off decides it");
        assertEquals(Optional.empty(), on(json, "a.off|a.gone"));
        assertEquals(Optional.of(true), on(json, "a.gone|a.on"));
    }

    @Test
    void sboGroupsThatAreOffTakeTheirSwitchesWithThem() {
        String json = "{'Rare Mobs':{'sbo:disabledSubs':['Sphinx'],sphinxSolver:true,shareRareMob:true}}";
        assertEquals(Optional.of(false), on(json, "Rare Mobs[Sphinx].sphinxSolver"));
        assertEquals(Optional.of(true), on(json, "Rare Mobs[Sharing].shareRareMob"));
    }

    @Test
    void readsOnlyInstalledModsAndSurvivesABrokenFile() throws IOException {
        Files.createDirectories(config.resolve("sbo"));
        Files.createDirectories(config.resolve("skyhanni"));
        Files.writeString(config.resolve("sbo/config.jsonc"), """
                {
                  // The Diana settings
                  "Rare Mobs": {
                    // Subs switched off
                    "sbo:disabledSubs": [],
                    "sphinxSolver": true
                  }
                }
                """);
        Files.writeString(config.resolve("skyhanni/config.json"), "{\"event\": {");
        Files.writeString(config.resolve("skyblocker.json"), "{\"helpers\": {\"enableAnvilHelper\": true}}");
        var found = Overlaps.read(config, id -> !id.equals("skyblocker"));
        assertEquals(List.of(OtherMod.SKYHANNI, OtherMod.SBO), found.mods());
        assertEquals(Optional.of(true), found.does(OtherMod.SBO, "world.diana_sphinx"));
        assertEquals(Optional.empty(), found.does(OtherMod.SBO, "world.diana_loot"), "not in the file");
        assertEquals(Optional.empty(), found.does(OtherMod.SKYHANNI, "world.diana_loot"), "unreadable");
        assertEquals(Optional.of(false), found.does(OtherMod.SKYBLOCKER, "items.anvil"), "not installed");
    }

    @Test
    void theTableNamesEachPairOnce() {
        var seen = new HashSet<String>();
        for (var row : Overlaps.table()) {
            assertTrue(seen.add(row.mod().id + " " + row.feature()), row.toString());
            assertFalse(row.name().isBlank() || row.theirs().isBlank(), row.toString());
        }
        assertTrue(seen.size() > 300);
    }
}
