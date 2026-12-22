package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class StreamerIdsTest {
    @Test void shapeAndSession() {
        var ids = new StreamerIds(42);
        for (String id : List.of("m1A", "m4F", "m10DH", "m115BD", "M24B", "mini18H", "mini115BD")) {
            String fake = ids.fake(id);
            assertEquals(fake, ids.fake(id));
            assertEquals(id.replaceAll("[0-9]", "#").replaceAll("[A-Z]", "@"),
                    fake.replaceAll("[0-9]", "#").replaceAll("[A-Z]", "@"));
            for (int i = 0; i < 2000; i++) assertNotEquals(id, new StreamerIds(i).fake(id));
        }
        assertNotEquals(ids.fake("mini115BD"), new StreamerIds(43).fake("mini115BD"));
        assertEquals(ids.fake("m115BD").substring(1), ids.fake("mini115BD").substring(4));
        assertEquals("mini•••••", ids.dots("mini115BD"));
        assertEquals("M•••", ids.dots("M24B"));
    }
}
