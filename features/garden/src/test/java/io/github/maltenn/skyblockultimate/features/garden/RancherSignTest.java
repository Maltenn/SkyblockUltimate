package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RancherSignTest {
    @Test
    void relevantFirst() {
        var provider = new RancherSign(() -> true, () -> "Wheat", Map.of("Wheat", 100),
                name -> SpeedModel.speedFor(SpeedModel.defaultLayout(name).blocksPerStep()));
        for (String example : RancherSign.PROMPT.examples()) {
            var choices = provider.suggestions(List.of("", "^^^^", example));
            assertEquals("100", choices.getFirst().text());
            assertEquals("Tuned for Wheat", choices.getFirst().label());
            assertEquals("93", choices.get(1).text());
            assertEquals("Wheat speed", choices.get(1).label());
            assertEquals("Cocoa Beans, Melon, Pumpkin", choices.get(2).label());
            assertTrue(choices.stream().allMatch(s -> s.text().matches("[0-9]+")));
            assertEquals(6, choices.size());
        }
        assertTrue(provider.suggest(List.of("", "^^^^^^", "Set your", "speed cap!")).isPresent());
        assertTrue(provider.suggest(List.of("Enter price")).isEmpty());
        assertTrue(provider.suggest(List.of("Set your", "speed cap")).isPresent());
        assertTrue(new RancherSign(() -> false, () -> null, Map.of(), name -> 100)
                .suggest(List.of("Enter max speed")).isEmpty());
    }
}
