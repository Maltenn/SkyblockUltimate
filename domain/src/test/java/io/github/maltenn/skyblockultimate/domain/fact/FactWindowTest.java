package io.github.maltenn.skyblockultimate.domain.fact;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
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

    /** Mobs that stand, walk, age, swap, come and go: what comes back is what went in. */
    @Test
    void mobsComeBackAsTheyWere() {
        var random = new Random(7);
        var mobs = new ArrayList<Facts.SeenEntity>();
        var added = new ArrayList<Fact>();
        for (int step = 0; step < 90; step++) {
            for (int i = 0; i < mobs.size(); i++) {
                var mob = mobs.get(i);
                boolean walks = random.nextInt(4) == 0;
                mobs.set(i, new Facts.SeenEntity(mob.id(), mob.kind(),
                        random.nextInt(6) == 0 ? "Zombie " + random.nextInt(3) : mob.name(), mob.x() + (walks ? .25 : 0),
                        mob.y(), mob.z(), .6, 1.95, mob.texture(), mob.age() == null ? null : random.nextInt(20) == 0
                        ? Long.valueOf(random.nextLong()) : Long.valueOf(mob.age() + 4), mob.health(),
                        random.nextInt(9) == 0 ? null : mob.maxHealth()));
            }
            if (step % 3 == 0) {
                mobs.add(random.nextInt(mobs.size() + 1), new Facts.SeenEntity(random.nextInt(5),
                        random.nextBoolean() ? "mob" : "name_tag", null, step, 70, -0.0, .6, 1.95,
                        random.nextBoolean() ? null : "color:ff5555", random.nextBoolean() ? null : 3L,
                        random.nextBoolean() ? null : 20.0, 20.0));
            }
            if (step % 20 == 19) {
                mobs.subList(1, 4).clear();
            }
            var fact = new Facts.Entities("Me", step, 70, 0, mobs);
            added.add(fact);
            window.add(step, fact);
            if (step % 10 == 0) {
                window.add(step, chat("line " + step));
            }
        }
        var kept = facts().stream().filter(Facts.Entities.class::isInstance).toList();
        assertTrue(kept.size() > 40, "kept " + kept.size());
        assertEquals(added.subList(added.size() - kept.size(), added.size()), kept);
    }
}
