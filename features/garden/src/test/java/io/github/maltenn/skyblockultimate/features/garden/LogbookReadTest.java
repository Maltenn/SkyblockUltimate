package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;

class LogbookReadTest {
    @Test void pagesAndButtons() {
        var items = List.of(new MenuItem(4, "head", Optional.empty(), 1, "Duke",
                        List.of("Times Visited: 1,204", "Offers Accepted: 1,202")),
                new MenuItem(5, "arrow", Optional.empty(), 1, "Next", List.of("Times Visited: 22")),
                new MenuItem(6, "pane", Optional.empty(), 1, "Back", List.of("Offers Accepted: 0")));
        for (String prefix : List.of("", "(10/11) ")) {
            var menu = new Menu("", prefix + "Visitor's Logbook", Optional.empty(), 54, items);
            var read = LogbookRead.read(menu).orElseThrow();
            assertEquals(prefix.isEmpty() ? 1 : 10, read.page());
            assertEquals(prefix.isEmpty() ? 1 : 11, read.pages());
            assertEquals(List.of(new LogbookRead.Entry(4, "Duke", 1204, 1202)), read.entries());
        }
    }
}
