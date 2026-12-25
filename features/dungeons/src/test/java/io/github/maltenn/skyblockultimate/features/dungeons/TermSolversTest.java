package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.*;
import org.junit.jupiter.api.Test;

/** Every helper against a slow and simple second answer, on random boards. */
class TermSolversTest {
    private final Random random = new Random(4711);

    private static Menu menu(String title, int slots, List<MenuItem> items) {
        return new Menu(Menu.UNKNOWN, title, Optional.empty(), slots, items);
    }

    /** Clicks between two colours, counted by walking the ring both ways. */
    private static int walk(int from, int to, boolean bothWays) {
        for (int n = 0; ; n++) {
            if ((from + n) % 5 == to || bothWays && (from + 5 * n - n) % 5 == to) return n;
        }
    }

    @Test
    void sameColour() {
        for (int run = 0; run < 3000; run++) {
            boolean both = random.nextBoolean();
            var steps = new TreeMap<Integer, Integer>();
            int panes = random.nextInt(1, 10);
            for (int i = 0; i < panes; i++) steps.put(12 + i, random.nextInt(5));
            int best = 99;
            for (int target = 0; target < 5; target++) {
                int sum = 0;
                for (int from : steps.values()) sum += walk(from, target, both);
                best = Math.min(best, sum);
            }
            int held = -1, clicks = 0, first = -1;
            while (new HashSet<>(steps.values()).size() > 1) {
                var plan = ColorCycle.plan(steps, both, held);
                held = plan.target();
                if (first < 0) first = held;
                assertEquals(first, held, "the goal never moves under the player");
                assertEquals(best - clicks, plan.total());
                var open = plan.clicks().entrySet().stream().filter(e -> e.getValue() != 0).toList();
                var move = open.get(random.nextInt(open.size()));
                steps.merge(move.getKey(), Integer.signum(move.getValue()), (a, b) -> Math.floorMod(a + b, 5));
                clicks++;
            }
            assertEquals(best, clicks);
        }
    }

    @Test
    void wrongClickKeepsTheGoalUnlessAnotherSavesMore() {
        var steps = new TreeMap<>(Map.of(12, 0, 13, 0, 14, 2, 21, 2));
        int goal = ColorCycle.plan(steps, true).target();
        steps.merge(12, goal == 0 ? 1 : -1, (a, b) -> Math.floorMod(a + b, 5));
        assertEquals(goal, ColorCycle.plan(steps, true, goal).target());
        assertNotEquals(4, ColorCycle.plan(Map.of(12, 1, 13, 1, 14, 1, 21, 1), true, 4).target());
    }

    @Test
    void order() {
        for (int run = 0; run < 1000; run++) {
            int count = random.nextInt(1, 15), done = random.nextInt(count + 1), ahead = random.nextInt(5);
            List<Integer> places = new ArrayList<>();
            for (int i = 0; i < 14; i++) places.add(10 + i / 7 * 9 + i % 7);
            Collections.shuffle(places, random);
            var items = new ArrayList<>(PracticeBoards.empty(4));
            for (int n = 1; n <= count; n++) {
                items.set(places.get(n - 1), PracticeBoards.pane(places.get(n - 1), n <= done ? "lime" : "red", n));
            }
            var board = OrderBoard.read(menu("Click in order!", 36, items), ahead).orElseThrow();
            assertEquals(count, board.total());
            assertEquals(count - done, board.left());
            assertEquals(done == count ? List.of() : List.of(places.get(done)), board.nextSlots());
            assertEquals(done == count ? List.of() : places.subList(done + 1, Math.min(count, done + 1 + ahead)),
                    board.followingSlots());
        }
    }

    @Test
    void panesFlippingACross() {
        for (int run = 0; run < 400; run++) {
            var cells = new ArrayList<Integer>();
            for (int slot : List.of(11, 12, 13, 20, 21, 22, 29, 30, 31)) if (random.nextInt(6) > 0) cells.add(slot);
            if (cells.isEmpty()) continue;
            var items = new ArrayList<MenuItem>();
            int red = 0;
            for (int i = 0; i < cells.size(); i++) {
                boolean lit = random.nextBoolean();
                items.add(PracticeBoards.pane(cells.get(i), lit ? "lime" : "red", 1));
                if (!lit) red |= 1 << i;
            }
            int best = -1;
            for (int choice = 0; choice < 1 << cells.size(); choice++) {
                if (flips(cells, choice) == red && (best < 0 || Integer.bitCount(choice) < best)) best = Integer.bitCount(choice);
            }
            var board = PaneBoard.read(menu("Correct all the panes!", 45, items)).orElseThrow();
            var answer = PaneSolver.solve(board, PaneRule.CROSS);
            assertEquals(best >= 0, answer.isPresent());
            if (answer.isEmpty()) continue;
            assertEquals(best, answer.get().size());
            int choice = 0;
            for (int slot : answer.get()) choice |= 1 << cells.indexOf(slot);
            assertEquals(red, flips(cells, choice));
            assertEquals(Integer.bitCount(red), PaneSolver.solve(board, PaneRule.SINGLE).orElseThrow().size());
        }
    }

    private static int flips(List<Integer> cells, int choice) {
        int result = 0;
        for (int i = 0; i < cells.size(); i++) {
            if ((choice & 1 << i) == 0) continue;
            for (int near : new int[] {0, -1, 1, -9, 9}) {
                int j = cells.indexOf(cells.get(i) + near);
                if (j >= 0) result ^= 1 << j;
            }
        }
        return result;
    }

    /** Family and colour of each item picked here, so the expected answer never comes from reading an id. */
    @Test
    void colours() {
        var dyes = List.of("white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray",
                "cyan", "purple", "blue", "brown", "green", "red", "black");
        var families = List.of("stained_glass", "wool", "concrete", "dye", "terracotta", "carpet", "stained_glass_pane");
        var odd = Map.of("white", "bone_meal", "blue", "lapis_lazuli", "brown", "cocoa_beans", "black", "ink_sac");
        for (int run = 0; run < 2000; run++) {
            int wanted = random.nextInt(16);
            var items = new ArrayList<MenuItem>();
            var expected = new ArrayList<Integer>();
            var done = new ArrayList<Integer>();
            for (int i = 0; i < 28; i++) {
                int slot = 10 + i / 7 * 9 + i % 7;
                int dye = random.nextInt(4) == 0 ? wanted : random.nextInt(16);
                String colour = dyes.get(dye), family = families.get(random.nextInt(families.size()));
                String id = family.equals("dye") && odd.containsKey(colour) ? odd.get(colour) : colour + "_" + family;
                boolean clicked = dye == wanted && random.nextInt(3) == 0;
                // Hypixel's own names do not always say the colour, such as Lapis Lazuli.
                items.add(new MenuItem(slot, "minecraft:" + id, Optional.empty(), 1, "Item", List.of(), clicked));
                if (clicked) done.add(slot);
                else if (dye == wanted) expected.add(slot);
            }
            // The border is black glass, whatever colour is asked for.
            for (int slot = 0; slot < 9; slot++) items.add(PracticeBoards.pane(slot, "black", 1));
            String word = dyes.get(wanted).equals("light_gray") && random.nextBoolean() ? "SILVER"
                    : dyes.get(wanted).replace('_', ' ').toUpperCase(Locale.ROOT);
            var board = ColorBoard.read(menu("Select all the " + word + " items!", 54, items)).orElseThrow();
            assertEquals(expected, board.targets(), word);
            assertEquals(done, board.done());
            assertEquals(0, board.unknown());
        }
    }

    @Test
    void letters() {
        var names = List.of("Stone", "Sand", "Cobblestone", "Redstone", "Apple", "Tripwire Hook", "Sugar Cane",
                "Cooked Cod", "Rail", "Snowball", "Trident", "String", "Raw Salmon", "Air");
        for (int run = 0; run < 1000; run++) {
            char letter = "STCRA".charAt(random.nextInt(5));
            var items = new ArrayList<MenuItem>();
            var expected = new ArrayList<Integer>();
            for (int i = 0; i < 21; i++) {
                int slot = 10 + i / 7 * 9 + i % 7;
                String name = names.get(random.nextInt(names.size()));
                boolean clicked = name.charAt(0) == letter && random.nextInt(3) == 0;
                items.add(new MenuItem(slot, "minecraft:stone", Optional.empty(), 1, name, List.of(), clicked));
                if (name.charAt(0) == letter && !clicked) expected.add(slot);
            }
            var menu = new Menu("terminal_starts_with", "What starts with: '" + letter + "'?",
                    Optional.of(String.valueOf(letter)), 45, items);
            assertEquals(expected, StartsWith.read(menu).orElseThrow().targets());
        }
    }
}
