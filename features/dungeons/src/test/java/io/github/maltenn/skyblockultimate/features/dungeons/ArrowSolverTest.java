package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.ArrowBoardTest.grid;
import static io.github.maltenn.skyblockultimate.features.dungeons.ArrowSolver.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class ArrowSolverTest {
    @Test
    void bendAndWrap() {
        var result = solve(grid("S00", "..0", "..E"));
        assertTrue(result.exact());
        assertEquals(Map.of(1, Set.of(1), 2, Set.of(3), 7, Set.of(3)), result.targets());
        assertEquals(2, result.clicks(1, 7));
        assertEquals(Set.of(5), solve(grid("E0S")).targets().get(1));
        assertEquals(Set.of(7), solve(grid("E", "0", "S")).targets().get(5));
    }

    @Test
    void sharedEnd() {
        assertEquals(Map.of(1, Set.of(3)), solve(grid("S0S", ".E.")).targets());
    }

    @Test
    void ambiguousOnlyWhereSolutionsDiffer() {
        var board = grid("E0E", ".S.", ".0.", ".E.");
        var result = solve(board);
        assertFalse(result.exact());
        assertEquals(Map.of(1, Set.of(1, 5), 11, Set.of(3)), result.targets());
        assertEquals(2, result.clicks(1, 3));
        assertEquals(result, solve(board));
        for (var targets : result.targets().values()) {
            assertTrue(targets.stream().allMatch(i -> i % 2 == 1));
        }
    }

    @Test
    void rejectsOrphansLoopsAndIsolatedStarts() {
        assertEquals(NONE, solve(grid("S0E", "...", "00.")));
        assertEquals(NONE, solve(grid("S00", "...", "E..")));
        assertEquals(NONE, solve(grid("S0E.S")));
        assertEquals(NONE, solve(grid("S0E0")));
    }

    @Test
    void boundedSearchNeverReportsPartialCertainty() {
        var board = grid("S0000", "00000", "00000", "00000", "0000E");
        assertEquals(LIMIT, solve(board));
        assertEquals(LIMIT, solve(board));
    }

    /** The nine walls Skyblocker (LGPL-3.0-or-later) knows. */
    @Test
    void knownWallsEndAsRecorded() throws java.io.IOException {
        var walls = RealRooms.table("arrow_align");
        assertEquals(9, walls.size());
        for (var row : walls) {
            String wall = row[0];
            var result = new ArrowMemory("").solve(grid(wall.replaceAll("[RDLU]", "0").split("/")));
            assertTrue(result.exact(), wall);
            String cells = wall.replace("/", "");
            for (int i = 0; i < 25; i++) {
                int turn = "RDLU".indexOf(cells.charAt(i)) * 2 + 1;
                if (turn > 0) assertEquals(Set.of(turn), result.targets().get(i), wall + " " + i);
            }
        }
    }

    @Test
    void theOneLayoutWithTwoAnswersHasTheKnownOne() {
        var board = grid("S00..", "..00E", "S00..", "..00E", "S00..");
        var plain = solve(board);
        var known = new ArrowMemory("").solve(board);
        if (board.layout().equals(ArrowMemory.TWO_WAYS)) {
            assertFalse(plain.exact());
            assertEquals(Set.of(3, 7), plain.targets().get(12));
            assertTrue(known.exact());
            assertEquals(Set.of(7), known.targets().get(12));
        } else fail(board.layout());
    }

    /** Small random walls against trying every rotation of every arrow. */
    @Test
    void agreesWithTryingEverything() {
        var random = new Random(31);
        int solvable = 0;
        for (int run = 0; run < 12000; run++) {
            char[][] cells = new char[4][4];
            var arrows = new ArrayList<Integer>();
            for (int i = 0; i < 16; i++) {
                int pick = random.nextInt(10);
                cells[i / 4][i % 4] = pick < 4 && arrows.size() < 6 ? '0' : pick == 8 ? 'S' : pick == 9 ? 'E' : '.';
                if (cells[i / 4][i % 4] == '0') arrows.add(i);
            }
            // Keep the grid anchored so that cells keep their numbers.
            cells[0][0] = 'S';
            if (!arrows.isEmpty() && arrows.getFirst() == 0) arrows.removeFirst();
            if (arrows.size() < 2 || Arrays.stream(cells).noneMatch(r -> new String(r).contains("E"))) continue;
            var expected = new TreeMap<Integer, Set<Integer>>();
            int found = 0;
            for (int code = 0; code < 1 << 2 * arrows.size(); code++) {
                if (!flows(cells, arrows, code)) continue;
                found++;
                for (int k = 0; k < arrows.size(); k++) {
                    int i = arrows.get(k);
                    expected.computeIfAbsent(i / 4 * 5 + i % 4, x -> new TreeSet<>()).add((code >> 2 * k & 3) * 2 + 1);
                }
            }
            var lines = Arrays.stream(cells).map(String::new).toArray(String[]::new);
            var result = solve(grid(lines));
            String wall = String.join("/", lines);
            if (found >= 64) continue;
            assertEquals(expected, result.targets(), wall);
            assertEquals(found == 1, result.exact(), wall);
            if (found > 0) solvable++;
        }
        assertTrue(solvable > 100, "only " + solvable);
    }

    // Right, down, left, up, as rotations 1, 3, 5 and 7.
    private static boolean flows(char[][] cells, List<Integer> arrows, int code) {
        int[] dy = {0, 1, 0, -1}, dx = {1, 0, -1, 0};
        var fed = new HashSet<Integer>();
        for (int i = 0; i < 16; i++) {
            if (cells[i / 4][i % 4] != 'S') continue;
            boolean leads = false;
            for (int d = 0; d < 4; d++) {
                int y = i / 4 + dy[d], x = i % 4 + dx[d];
                if (y < 0 || y > 3 || x < 0 || x > 3 || cells[y][x] != '0') continue;
                leads = true;
                fed.add(y * 4 + x);
            }
            if (!leads) return false;
        }
        for (int k = 0; k < arrows.size(); k++) {
            int at = arrows.get(k), steps = 0;
            while (cells[at / 4][at % 4] == '0') {
                int d = code >> 2 * arrows.indexOf(at) & 3;
                int y = at / 4 + dy[d], x = at % 4 + dx[d];
                if (y < 0 || y > 3 || x < 0 || x > 3 || cells[y][x] == '.' || cells[y][x] == 'S' || ++steps > 6) return false;
                at = y * 4 + x;
                fed.add(at);
            }
        }
        return fed.containsAll(arrows);
    }
}
