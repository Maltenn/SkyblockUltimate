package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.*;
import java.util.random.RandomGenerator;

final class PracticeBoards {
    private static final List<List<String>> LETTERS = List.of(
            List.of("apple", "arrow", "andesite", "amethyst_shard", "anvil", "acacia_log"),
            List.of("book", "bow", "bread", "brick", "bone", "blaze_rod"),
            List.of("coal", "carrot", "cake", "cobblestone", "clay", "clock"),
            List.of("diamond", "dirt", "dragon_egg", "diamond_axe", "dispenser", "dandelion"),
            List.of("golden_apple", "gold_ingot", "glass", "gravel", "grass_block", "gunpowder"),
            List.of("melon", "magma_cream", "milk_bucket", "melon_slice", "moss_block", "mud"),
            List.of("nether_star", "nether_wart", "nether_brick", "netherrack", "netherite_ingot", "nautilus_shell"),
            List.of("rail", "red_tulip", "red_mushroom", "rotten_flesh", "red_sand", "rose_bush"),
            List.of("stone", "sand", "stick", "sugar", "snowball", "string"),
            List.of("torch", "trident", "turtle_egg", "tripwire_hook", "terracotta", "tuff"),
            List.of("wheat", "water_bucket", "white_wool", "warped_stem", "wolf_armor", "wet_sponge"));
    private static final List<String> COLOURS = List.of("white", "orange", "magenta", "light_blue", "yellow",
            "lime", "pink", "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black");
    private static final List<String> TYPES = List.of("stained_glass", "wool", "concrete", "dye", "carpet", "terracotta");
    private static final Map<String, String> SPECIAL = Map.of("blue", "lapis_lazuli", "white", "bone_meal",
            "black", "ink_sac", "brown", "cocoa_beans");
    private static final List<String> CYCLE = List.of("red", "orange", "yellow", "green", "blue");

    /** Ten since SkyBlock 0.27.2 (6 Oct 2026, community wiki "Terminal"), two rows of five in Odin NumbersSim.kt. */
    static final int ORDER = 10;

    private PracticeBoards() {}

    static PracticeBoard create(PracticeKind kind, RandomGenerator random, int speed) {
        for (int i = 0; i < 50; i++) {
            var board = generate(kind, random, speed);
            if (board.bestClicks() > 0 && !board.solved()) return board;
        }
        return generate(kind, new Random(42), speed);
    }

    static List<MenuItem> empty(int rows) {
        List<MenuItem> slots = new ArrayList<>();
        for (int i = 0; i < rows * 9; i++) {
            slots.add(new MenuItem(i, "minecraft:black_stained_glass_pane", Optional.empty(), 1, "", List.of()));
        }
        return slots;
    }

    static MenuItem item(int slot, String path) {
        StringJoiner name = new StringJoiner(" ");
        for (String word : path.split("_")) name.add(Character.toUpperCase(word.charAt(0)) + word.substring(1));
        String id = "minecraft:" + path;
        return new MenuItem(slot, id, Optional.empty(), 1, name.toString(), List.of(), TerminalMenu.NATIVE_GLINT.contains(id));
    }

    static MenuItem pane(int slot, String colour, int count) {
        return new MenuItem(slot, "minecraft:" + colour + "_stained_glass_pane", Optional.empty(),
                count, colour.equals("black") ? "" : colour, List.of());
    }

    static MenuItem cycle(int slot, int step) {
        return pane(slot, CYCLE.get(Math.floorMod(step, CYCLE.size())), 1);
    }

    private static PracticeBoard generate(PracticeKind kind, RandomGenerator random, int speed) {
        return switch (kind) {
            case ORDER -> {
                var slots = empty(4);
                List<Integer> numbers = new ArrayList<>();
                for (int i = 1; i <= ORDER; i++) numbers.add(i);
                Collections.shuffle(numbers, random);
                for (int i = 0; i < ORDER; i++) {
                    int slot = 11 + i / 5 * 9 + i % 5;
                    slots.set(slot, pane(slot, "red", numbers.get(i)));
                }
                yield new PracticeBoard(kind, "Click in order!", null, slots, null);
            }
            case PANES, SAME_COLOR -> {
                boolean same = kind == PracticeKind.SAME_COLOR;
                var slots = empty(5);
                int edge = same ? 3 : 2;
                for (int row = 1; row <= 3; row++) {
                    for (int col = edge; col <= 8 - edge; col++) {
                        int slot = row * 9 + col;
                        slots.set(slot, same ? cycle(slot, random.nextInt(5))
                                : pane(slot, random.nextInt(4) == 0 ? "lime" : "red", 1));
                    }
                }
                yield new PracticeBoard(kind, same ? "Change all to same color!" : "Correct all the panes!",
                        null, slots, null);
            }
            case STARTS_WITH -> selection(random, false);
            case COLOR -> selection(random, true);
            case MELODY -> new PracticeBoard(kind, "Click the button on time!", null, empty(6),
                    new PracticeMelody(random, speed));
        };
    }

    private static PracticeBoard selection(RandomGenerator random, boolean color) {
        int size = color ? COLOURS.size() : LETTERS.size();
        int target = random.nextInt(size);
        int cells = color ? 28 : 21;
        int guaranteed = random.nextInt(cells);
        var slots = empty(color ? 6 : 5);
        for (int i = 0; i < cells; i++) {
            int slot = 10 + i / 7 * 9 + i % 7;
            boolean match = i == guaranteed || random.nextDouble() < (color ? 0.25 : 0.30);
            int index = match ? target : (target + 1 + random.nextInt(size - 1)) % size;
            String path;
            if (color) {
                String dye = COLOURS.get(index);
                path = SPECIAL.containsKey(dye) && random.nextInt(7) == 0 ? SPECIAL.get(dye)
                        : dye + "_" + TYPES.get(random.nextInt(TYPES.size()));
            } else {
                var choices = LETTERS.get(index);
                path = choices.get(random.nextInt(choices.size()));
            }
            slots.set(slot, item(slot, path));
        }
        if (color) {
            String dye = COLOURS.get(target);
            String label = dye.equals("light_gray") ? "SILVER" : dye.replace('_', ' ').toUpperCase(Locale.ROOT);
            return new PracticeBoard(PracticeKind.COLOR, "Select all the " + label + " items!", null, slots, null);
        }
        String letter = LETTERS.get(target).getFirst().substring(0, 1).toUpperCase(Locale.ROOT);
        return new PracticeBoard(PracticeKind.STARTS_WITH, "What starts with: '" + letter + "'?", letter, slots, null);
    }
}
