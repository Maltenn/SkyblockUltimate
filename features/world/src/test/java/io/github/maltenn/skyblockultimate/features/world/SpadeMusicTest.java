package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import org.junit.jupiter.api.Test;

class SpadeMusicTest {
    @Test
    void exactMusicAndOptionalDiscIdsOnly() {
        var music = SpadeMusic.rules(false);
        var all = SpadeMusic.rules(true);
        assertEquals(32, music.size());
        assertEquals(55, all.size());
        assertTrue(all.entrySet().containsAll(music.entrySet()));
        assertTrue(music.keySet().stream().allMatch(id -> id.startsWith("minecraft:music.")));
        var discs = new HashSet<>(all.keySet());
        discs.removeAll(music.keySet());
        assertEquals(23, discs.size());
        assertTrue(discs.stream().allMatch(id -> id.startsWith("minecraft:music_disc.")));
        assertTrue(all.values().stream().allMatch(gap -> gap == 0));
    }
}
