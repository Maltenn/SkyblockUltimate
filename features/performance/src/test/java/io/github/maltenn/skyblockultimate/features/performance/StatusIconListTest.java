package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Set;
import org.junit.jupiter.api.Test;

class StatusIconListTest {
    @Test
    void acceptsNamesAndIdsAndDiscardsJunk() {
        assertEquals(Set.of("mining_fatigue", "night_vision", "mod:a/b"),
                StatusIconList.parse(" Mining Fatigue, night-vision, MOD:a/b, night_vision, ,oops!, :a,a:,a:b:c"));
        assertEquals(Set.of(), StatusIconList.parse(" , ?5, ?, x/y:z, "));
        assertEquals(Set.of(), StatusIconList.parse(null));
    }
}
