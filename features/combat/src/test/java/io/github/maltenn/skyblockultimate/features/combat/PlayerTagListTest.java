package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PlayerTagListTest {
    @Test
    void addsChangesAndRemoves() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var settings = new SettingsStore(thread);
        var list = new PlayerTagList(settings);
        assertEquals("0", list.add(Map.of("name", "Friend", "note", "carry", "colour", "aqua")));
        assertEquals("1", list.add(Map.of("name", "Other", "note", "", "colour", "yellow")));
        for (var name : new String[] {"friend", "", "no spaces", "x".repeat(17)})
            assertThrows(IllegalArgumentException.class, () -> list.add(Map.of("name", name, "note", "", "colour", "red")), name);
        list.set("0", "note", "owes 2m");
        list.set("1", "colour", "red");
        assertEquals("Friend||aqua|owes 2m\nOther||red|", settings.get(PlayerTags.ENTRIES));
        assertThrows(IllegalArgumentException.class, () -> list.set("0", "note", "x".repeat(25)));
        assertEquals(0xFF55FFFF, list.entries().getFirst().argb());
        // A sighting fills in the UUID and the new name while the editor is open.
        String uuid = "11111111-2222-3333-4444-555555555555";
        settings.set(PlayerTags.ENTRIES, "Renamed|" + uuid + "|aqua|owes 2m\nOther||red|");
        list.set("0", "note", "paid");
        assertTrue(settings.get(PlayerTags.ENTRIES).startsWith("Renamed|" + uuid + "|aqua|paid"));
        list.remove("0");
        assertEquals("Other||red|", settings.get(PlayerTags.ENTRIES));
    }
}
