package io.github.maltenn.skyblockultimate.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class StandardServicesFlushTest {
    @Test
    void oneStoreThatFailsDoesNotCostTheOthersTheirData() {
        var saved = new ArrayList<String>();
        assertThrows(IllegalStateException.class, () -> StandardServices.flushAll(List.of(() -> saved.add("trackers"),
                () -> { throw new IllegalStateException(); }, () -> saved.add("widgets and rules"))));
        assertEquals(List.of("trackers", "widgets and rules"), saved);
    }
}
