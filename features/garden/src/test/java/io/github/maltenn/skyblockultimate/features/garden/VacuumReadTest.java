package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.List;
import java.util.Map;
import java.util.Optional;

class VacuumReadTest {
    static SkyblockItem item(String id, String type, String uuid, String... lore) {
        return new SkyblockItem(id, Optional.ofNullable(uuid), id, List.of(lore), 1, Optional.empty(), type,
                false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    static SkyblockItem bag(String uuid, int count) {
        return item("SKYMART_VACUUM", "", uuid, "Vacuum Bag: " + count + " Pests");
    }

    @Test
    void readsVacuumIdsAndType() {
        for (String id : List.of("SKYMART_VACUUM", "TURBO_VACUUM", "HYPER_VACUUM", "INFINI_VACUUM", "HOOVERIUS")) {
            assertEquals(2161, VacuumRead.pests(item(id, "", null, "Other", "Vacuum Bag: 2,161 \uE07F Pests")).orElseThrow());
        }
        assertEquals(1, VacuumRead.pests(item("OTHER", "VACUUM", null, "Vacuum Bag: 1 Pest")).orElseThrow());
        // 2026-12-14 capture: the icon kept (held item) or removed by cleaning (two spaces left).
        assertEquals(205, VacuumRead.pests(item("INFINI_VACUUM", "", null, "Vacuum Bag: 205 \uE07F Pests ")).orElseThrow());
        assertEquals(205, VacuumRead.pests(item("INFINI_VACUUM", "", null, "Vacuum Bag: 205  Pests")).orElseThrow());
    }

    @Test
    void noInventedReadings() {
        assertTrue(VacuumRead.pests(item("HOE", "HOE", null, "Vacuum Bag: 444 Pests")).isEmpty());
        assertTrue(VacuumRead.pests(item("TURBOMAX_VACUUM", "", null, "Vermin Bin: 19 Flies")).isEmpty());
        assertTrue(VacuumRead.pests(item("HOOVERIUS", "", null)).isEmpty());
        for (String n : List.of("1,,2", "1.4", "9223372036854775808")) {
            assertTrue(VacuumRead.pests(item("HOOVERIUS", "", null, "Vacuum Bag: " + n + " Pests")).isEmpty());
        }
    }
}
