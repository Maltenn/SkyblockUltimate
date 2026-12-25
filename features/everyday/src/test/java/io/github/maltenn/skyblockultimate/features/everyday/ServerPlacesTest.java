package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class ServerPlacesTest {
    @Test void modes() {
        assertEquals("The End", ServerPlaces.name("combat_3"));
        assertEquals("The End", ServerPlaces.name("the_end"));
        assertEquals("Spider's Den", ServerPlaces.name("combat_1"));
        assertEquals("Golemforge", ServerPlaces.name("mining_1"));
        assertEquals("Golemforge", ServerPlaces.name("gold_mine"));
        assertEquals("Next Island", ServerPlaces.name("next_island"));
        assertFalse(ServerPlaces.skip("next_island"));
        assertFalse(ServerPlaces.skip("dungeon_hub"));
        for (String mode : new String[]{"garden","dynamic","dungeon","kuudra","mineshaft","private_island",
                "kuudras_hollow","glacite_mineshafts"}) assertTrue(ServerPlaces.skip(mode));
    }
}
