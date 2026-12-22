package io.github.maltenn.skyblockultimate.features.everyday.profile;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class ProfileSheetCodecTest {
    @Test void rejectsDamagedOrNewerRecords() {
        var sheet = ProfileSheet.empty("Apple", "Apple");
        String json = ProfileSheetCodec.save(sheet);
        assertEquals(sheet, ProfileSheetCodec.load(json));
        for (String bad : List.of("", "{", "null", "{}", json.replace("\"v\":1", "\"v\":2"))) {
            assertEquals("", ProfileSheetCodec.load(bad).key());
            assertTrue(ProfileSheetCodec.summaries(bad).isEmpty());
        }
    }
}
