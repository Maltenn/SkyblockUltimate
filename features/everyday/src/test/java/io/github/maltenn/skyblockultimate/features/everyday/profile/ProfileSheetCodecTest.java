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

    @Test void whatWasSavedIsWhatItsTextSays() {
        var sheets = List.of(ProfilePagesTest.sample("Apple"), ProfilePagesTest.sample("Banana").summary(),
                ProfileSheet.empty("alpha-Kiwi", "Kiwi"));
        String json = ProfileSheetCodec.save(sheets);
        assertEquals(sheets, ProfileSheetCodec.summaries(json));
        ProfileSheetCodec.save(List.of()); // forgets it, so now the text itself is read
        assertEquals(sheets, ProfileSheetCodec.summaries(json));
        String one = ProfileSheetCodec.save(sheets.getFirst());
        assertEquals(sheets.getFirst(), ProfileSheetCodec.load(one));
        ProfileSheetCodec.save(sheets.getLast());
        assertEquals(sheets.getFirst(), ProfileSheetCodec.load(one));
    }

    /** Another profile's text is not written again. The whole has to read as if it were. */
    @Test void sheetsWrittenBeforeKeepTheirText() {
        var banana = ProfilePagesTest.sample("Banana").summary();
        assertSame(banana, banana.summary());
        ProfileSheetCodec.save(List.of(banana, ProfilePagesTest.sample("Apple").summary()));
        var apple = ProfileSheet.empty("Apple", "Apple");
        assertEquals(new com.google.gson.Gson().toJson(List.of(apple, banana)), ProfileSheetCodec.save(List.of(apple, banana)));
        assertEquals("[]", ProfileSheetCodec.save(List.of()));
    }
}
