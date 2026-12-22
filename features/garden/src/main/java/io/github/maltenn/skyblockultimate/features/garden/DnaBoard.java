package io.github.maltenn.skyblockultimate.features.garden;

/** Column-major, top to bottom. Only complete permutations enter the solver. */
record DnaBoard(String key) {
    static final String COLORS = "ce9a";

    String column(int index) {
        return key.substring(index * 4, index * 4 + 4);
    }

    static int slot(int column, int row) {
        return 9 * (row + 1) + column;
    }
}
