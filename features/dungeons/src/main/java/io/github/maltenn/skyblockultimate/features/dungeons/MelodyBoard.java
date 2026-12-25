package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.Optional;
import java.util.TreeSet;

/**
 * One picture of the Melody terminal: magenta panes over and under the wanted column, a lime pane running through the
 * open row and a lime button beside it (Odin MelodyHandler.kt). Any number of rows.
 */
record MelodyBoard(int target, int pointer, int button, int left, int total) {
    private static final String PANE = "_stained_glass_pane";

    /** Hypixel takes a click now. */
    boolean now() { return pointer == target; }

    static Optional<MelodyBoard> read(Menu menu) {
        if (TermKind.of(menu).orElse(null) != TermKind.MELODY) return Optional.empty();
        int column = -1, button = -1;
        var rows = new TreeSet<Integer>();
        for (var item : menu.items()) {
            if (item.slot() >= menu.slots()) continue;
            switch (item.itemId()) {
                case "minecraft:magenta" + PANE -> {
                    if (column < 0) column = item.slot() % 9;
                }
                case "minecraft:red_terracotta" -> rows.add(item.slot() / 9);
                case "minecraft:lime_terracotta" -> {
                    rows.add(item.slot() / 9);
                    button = Math.max(button, item.slot());
                }
                default -> {}
            }
        }
        if (column < 0 || button < 0) return Optional.empty();
        int row = button / 9, pointer = -1;
        for (var item : menu.items()) {
            if (item.slot() / 9 == row && item.itemId().equals("minecraft:lime" + PANE)) pointer = item.slot();
        }
        return Optional.of(new MelodyBoard(row * 9 + column, pointer, button, rows.tailSet(row).size(), rows.size()));
    }
}
