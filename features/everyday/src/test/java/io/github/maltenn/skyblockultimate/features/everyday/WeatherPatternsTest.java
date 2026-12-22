package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class WeatherPatternsTest {
    @Test
    void examplesAndNearMisses() {
        for (var pattern : List.of(WeatherPatterns.WIDGET, WeatherPatterns.CURRENT, WeatherPatterns.ENDS,
                WeatherPatterns.NEXT, WeatherPatterns.CYCLE)) {
            for (var example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
            for (var bad : List.of("Weather Ability: 3s", "Rain Slime", "Thunder Bottle 45%", "Next: Rain Slime in 5s",
                    "Remaining: 4 coins", "Thunder: 3 kills")) assertFalse(pattern.compiled().matcher(bad).matches());
        }
        assertTrue(WeatherPatterns.read(List.of("garbage", "Rain Slime", "Rain: 9999999999999999999m")).isEmpty());
    }

    @Test
    void fields() {
        var reading = WeatherPatterns.read(List.of("Tropical Rain (Heavy) - 12m 3s", "Next: Blizzard IV in 22m",
                "Next: Clear in 1h 2m 3s")).orElseThrow();
        assertEquals("tropical_rain", reading.type());
        assertEquals(3, reading.intensity().orElseThrow());
        assertEquals(723L, reading.secondsLeft().orElseThrow());
        assertEquals(4, reading.next().orElseThrow().intensity().orElseThrow());
        assertEquals(3723, reading.forecasts().getLast().seconds());
        var storm = WeatherPatterns.read(List.of("Thunderstorm 5", "Remaining: 18:40")).orElseThrow();
        assertEquals(5, storm.intensity().orElseThrow());
        assertEquals(1120L, storm.secondsLeft().orElseThrow());
        assertEquals("clear", WeatherPatterns.read(List.of("Clear")).orElseThrow().type());
        var dry = WeatherPatterns.read(List.of(" Rain: No rain!")).orElseThrow();
        assertEquals("clear", dry.type());
        assertTrue(dry.secondsLeft().isEmpty() && dry.forecasts().isEmpty());
        assertEquals("thunderstorm", WeatherPatterns.read(List.of("Rain: No rain!", "Thunderstorm: for 5s"))
                .orElseThrow().type());
    }
}
