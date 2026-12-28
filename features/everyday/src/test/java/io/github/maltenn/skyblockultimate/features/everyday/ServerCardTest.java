package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.List;

class ServerCardTest {
    @Test void durations() {
        assertEquals("0s", ServerCard.age(0));
        assertEquals("59s", ServerCard.age(59));
        assertEquals("1m", ServerCard.age(60));
        assertEquals("2h", ServerCard.age(3600 * 2));
        assertEquals("1h", ServerCard.age(3600));
        assertEquals("2h 5m", ServerCard.age(7500));
    }

    @Test void details() {
        var card = new ServerCard("", "back", 12, 0, List.of(new ServerCard.Row("Hub", "14m", "6m")));
        String compact = card.content(false).toString();
        assertTrue(compact.contains("Back") && compact.contains("Hub") && compact.contains("12m"));
        assertFalse(compact.contains("6m"));
        String details = io.github.maltenn.skyblockultimate.core.ui.ElementText.of(card.content(true));
        assertTrue(details.contains("Hub  14m ago  stayed 6m"), details);
        assertTrue(new ServerCard("", "restarted", 0, 0, List.of()).content(false).toString().contains("Restarted"));
    }
}
