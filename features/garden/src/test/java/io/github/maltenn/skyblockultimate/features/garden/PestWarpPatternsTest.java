package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class PestWarpPatternsTest {
    @Test
    void spawnLinesAndQuotes() {
        for (var pattern : List.of(PestWarpPatterns.SPAWN, PestWarpPatterns.OFFLINE)) {
            for (String example : pattern.examples()) {
                for (String icon : List.of("", "\uE018", "\uE07F")) {
                    String line = example.replace("  Pest", " " + icon + " Pest");
                    var regex = pattern.compiled();
                    assertTrue(regex.matcher(line).matches());
                    assertTrue(regex.matcher(line.replace("Pest ", "Pests ").replace("GROSS!", "EEK!")).matches());
                    assertFalse(regex.matcher("From [MVP+] ThePleader: " + line).matches());
                    assertFalse(regex.matcher("Party > Marc: " + line).matches());
                }
            }
        }
    }
}
