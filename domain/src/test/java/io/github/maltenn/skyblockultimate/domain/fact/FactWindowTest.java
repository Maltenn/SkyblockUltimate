package io.github.maltenn.skyblockultimate.domain.fact;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class FactWindowTest {
    private final FactWindow window = new FactWindow(100, 50);

    private static Facts.Chat chat(String text) {
        return new Facts.Chat(GameText.of(text), false);
    }

    private static Facts.Scoreboard board(String line) {
        return new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of(line)));
    }

    private List<Fact> facts() {
        return window.snapshot().stream().map(TimedFact::fact).toList();
    }

    @Test
    void oldEventsGoAndTheStateBeforeTheWindowStays() {
        var hub = new Facts.Location("mini1", "SKYBLOCK", null, "hub", "Hub");
        window.add(0, new Facts.Connection(true));
        window.add(1, hub);
        window.add(2, board("old"));
        window.add(3, board("newer"));
        window.add(4, chat("long gone"));
        window.add(200, chat("recent"));
        assertEquals(List.of(new Facts.Connection(true), hub, board("newer"), chat("recent")), facts());
    }

    @Test
    void aMenuThatClosedBeforeTheWindowIsNotOpenInIt() {
        var opened = new Facts.MenuOpened(3, GameText.of("Pets"), 54);
        var contents = new Facts.MenuContents(3, List.of());
        window.add(0, opened);
        window.add(1, contents);
        window.add(200, chat("still open"));
        assertEquals(List.of(opened, contents, chat("still open")), facts());
        window.add(201, new Facts.MenuClosed(3));
        window.add(400, chat("closed"));
        assertEquals(List.of(chat("closed")), facts());
    }

    @Test
    void aNewConnectionForgetsTheLastServer() {
        window.add(0, new Facts.Location("mini1", "SKYBLOCK", null, "hub", "Hub"));
        window.add(1, new Facts.Connection(true));
        window.add(200, chat("x"));
        assertEquals(List.of(new Facts.Connection(true), chat("x")), facts());
    }

    @Test
    void aBurstStaysWithinTheLimit() {
        for (int i = 0; i < 500; i++) {
            window.add(1, chat("line " + i));
        }
        assertEquals(50, facts().size());
        assertEquals(chat("line 499"), facts().getLast());
    }
}
