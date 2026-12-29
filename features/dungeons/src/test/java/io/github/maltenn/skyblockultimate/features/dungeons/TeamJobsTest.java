package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.MapColors.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class TeamJobsTest {
    private final TeamJobs jobs = new TeamJobs();
    private final Map<Integer, MapRoom> tiles = new TreeMap<>();
    private long now = 1_000_000;

    private static TeamBook.Mate mate(String name, TeamBook.State state, boolean self) {
        return new TeamBook.Mate(name, Optional.of(DungeonClass.MAGE), OptionalInt.empty(), self, state, OptionalLong.empty(),
                OptionalLong.empty(), state == TeamBook.State.LOW ? OptionalInt.of(22) : OptionalInt.empty(),
                state == TeamBook.State.DEAD ? OptionalLong.of(1_000_000) : OptionalLong.empty(), 0, 0, Optional.empty(), OptionalInt.empty());
    }

    private void room(int tile, Kind kind, State state) { tiles.put(tile, new MapRoom(List.of(tile), kind, state, "")); }

    private List<String> read(TeamBook.State state, int tile, Map<Integer, String> names) {
        var grid = new MapDecoder(List.copyOf(tiles.values()), Map.copyOf(tiles), Map.of());
        var marks = new MapMarks(tile < 0 ? List.of() : List.of(new MapMarks.Player(tile, "Friend1", DungeonClass.MAGE)), false);
        return jobs.read(marks, grid, List.of(mate("Me", TeamBook.State.ALIVE, true), mate("Friend1", state, false)), names, now)
                .stream().map(j -> (j.text() + " " + TeamJobs.time(j.seconds())).strip()).toList();
    }

    @Test void whatTheMapShows() {
        room(0, Kind.ENTRANCE, State.DISCOVERED);
        room(1, Kind.NORMAL, State.DISCOVERED);
        room(2, Kind.PUZZLE, State.DISCOVERED);
        room(3, Kind.BLOOD, State.DISCOVERED);
        assertEquals(List.of(), read(TeamBook.State.ALIVE, -1, Map.of()), "nobody has seen them yet");
        assertEquals(List.of("On the way"), read(TeamBook.State.ALIVE, 0, Map.of()));
        assertEquals(List.of("Clearing"), read(TeamBook.State.ALIVE, 1, Map.of()));
        now += 23_000;
        assertEquals(List.of("Clears Altar 20s"), read(TeamBook.State.ALIVE, 1, Map.of(1, "Altar")));
        room(1, Kind.NORMAL, State.WHITE);
        assertEquals(List.of("Secrets"), read(TeamBook.State.ALIVE, 1, Map.of()));
        assertEquals(Map.of("Friend1", 1), jobs.cleared().rooms(), "their room got its check");
        assertEquals(List.of("Quiz"), read(TeamBook.State.ALIVE, 2, Map.of(2, "Quiz")));
        assertEquals(List.of("On the way"), read(TeamBook.State.ALIVE, 1, Map.of()), "only crossing it");
        assertEquals(List.of("Blood"), read(TeamBook.State.ALIVE, 3, Map.of()));
        assertEquals(List.of("22% health"), read(TeamBook.State.LOW, 3, Map.of()));
        assertEquals(List.of("Dead 20s"), read(TeamBook.State.DEAD, -1, Map.of()));
    }
}
