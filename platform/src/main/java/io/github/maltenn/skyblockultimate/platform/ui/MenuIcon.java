package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.core.ui.Painter;

/** Small pictures for menu buttons, drawn on whole GUI pixels: {@code #} solid, {@code +} fainter. */
enum MenuIcon {
    TROPHY("..#####..", "###+++###", "#.#+++#.#", "#.#+++#.#", ".##+++##.", "...#+#...", "....#....", "....#....", "..#####.."),
    BARS("......##", "......##", "...##.##", "...##.##", "...##.##", "##.##.##", "##.##.##", "##.##.##", "##.##.##"),
    FRIENDS("#########", "#.......#", "#.##+##.#", "#.......#", "#.###...#", "#.......#", "#########", ".##......", ".#......."),
    SHIELD(".#######.", "#+++#...#", "#+++#...#", "#+++#...#", "#+++#...#", ".#++#..#.", ".#++#..#.", "..#+#.#..", "...###..."),
    BUG("#...#...#", ".#.###.#.", "..#+++#..", "###+++###", "..#+++#..", "###+++###", "..#+++#..", ".#.###.#.", "#.......#"),
    MORE("##..##..##", "##..##..##");

    private final String[] rows;

    MenuIcon(String... rows) {
        this.rows = rows;
    }

    int width() {
        return rows[0].length();
    }

    int height() {
        return rows.length;
    }

    /** One rectangle per run of equal pixels. */
    void draw(Painter out, float x, float y, int argb) {
        int left = Math.round(x);
        int top = Math.round(y);
        int faint = (argb >>> 24) * 55 / 100 << 24 | argb & 0xFFFFFF;
        for (int r = 0; r < rows.length; r++) {
            String row = rows[r];
            int from = 0;
            for (int i = 1; i <= row.length(); i++) {
                if (i < row.length() && row.charAt(i) == row.charAt(from)) {
                    continue;
                }
                char pixel = row.charAt(from);
                if (pixel != '.') {
                    out.fillRect(left + from, top + r, i - from, 1, 0, pixel == '#' ? argb : faint);
                }
                from = i;
            }
        }
    }

    /** The picture for one of the game's pause menu buttons, or {@code null} when we have none. */
    static MenuIcon of(String key) {
        return switch (key) {
            case "gui.advancements" -> TROPHY;
            case "gui.stats" -> BARS;
            case "gui.friends.open" -> FRIENDS;
            case "menu.playerReporting", "menu.other_players" -> SHIELD;
            case "menu.reportBugs" -> BUG;
            default -> null;
        };
    }
}
