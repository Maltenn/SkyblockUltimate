package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.IceBoard.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class IceRouteTest {
    private static IceBoard board(int n, Integer... blocked) {
        var tiles = new ArrayList<>(Collections.nCopies(n * n, Tile.FREE));
        for (int i : blocked) tiles.set(i, Tile.BLOCKED);
        return new IceBoard(n, 63, 0, 0, tiles, Axis.Z.edge(n, 0), Axis.Z.edge(n, n - 1), true);
    }

    private static List<Cell> check(IceBoard b, Cell from, Set<Cell> walked) {
        var result = IceRoute.solve(b, from, walked, IceRoute.BUDGET);
        assertEquals(IceRoute.Status.FOUND, result.status(), result.toString());
        assertTrue(result.steps() < 20_000);
        var route = result.route();
        assertEquals(from, route.getFirst());
        assertEquals(b.exit(), route.getLast());
        var seen = new HashSet<>(walked);
        seen.remove(from);
        Cell prev = null;
        for (var c : route) {
            assertTrue(seen.add(c));
            assertNotEquals(Tile.BLOCKED, b.tile(c));
            if (prev != null) assertEquals(1, Math.abs(c.x() - prev.x()) + Math.abs(c.z() - prev.z()));
            prev = c;
        }
        assertEquals(Collections.frequency(b.tiles(), Tile.FREE), seen.size());
        return route;
    }

    @Test
    void completeAndResume() {
        for (var b : List.of(board(3, 2, 6), board(5), board(7, 0, 1, 6, 48))) {
            var path = check(b, b.entry(), Set.of());
            assertEquals(path, check(b, b.entry(), Set.of()));
            check(b, path.get(4), Set.copyOf(path.subList(0, 5)));
        }
    }

    @Test
    void parityRejectsBeforeSearch() {
        for (var b : List.of(board(3), board(7), board(3, 0), board(7, 0, 6, 48))) {
            var result = IceRoute.solve(b, b.entry(), Set.of(), 1);
            assertEquals(IceRoute.Status.NONE, result.status());
            assertEquals(0, result.steps());
        }
    }

    @Test
    void disconnectedAndLimited() {
        var isolated = board(5, 1, 5, 6, 8);
        assertEquals(IceRoute.Status.NONE, IceRoute.solve(isolated, isolated.entry(), Set.of(), 10).status());
        var b = board(5);
        assertEquals(IceRoute.Status.BUDGET, IceRoute.solve(b, b.entry(), Set.of(), 1).status());
    }
}
