package io.github.maltenn.skyblockultimate.features.world.fairy;

import io.github.maltenn.skyblockultimate.api.text.Plural;

/**
 * Souls found and not handed in to Tia yet. She takes five at a time.
 *
 * @param waiting found and not handed in
 * @param handed how many she has
 */
record Tia(int waiting, int handed) {
    static final Tia UNKNOWN = new Tia(0, 0);
    private static final int EACH = 5, XP = 10;
    /**
     * Souls handed in when a backpack slot opens. Up to 185 as on the Fandom wiki (Fairy Souls, revision 614809). It ends with one
     * more slot at 205; that the last two are at 200 and 220 by now are two single facts from the Minecraft Wiki, 2026-12-25.
     */
    private static final int[] SLOTS = {5, 10, 20, 30, 40, 50, 65, 80, 95, 110, 125, 140, 155, 170, 185, 200, 220};

    /** Fewer than five are not worth a word: she does not take them. */
    boolean ready() { return waiting >= EACH; }

    /** {@code +10 SkyBlock XP · next backpack slot at 65}. */
    String gain() {
        int after = handed + waiting / EACH * EACH;
        int slots = 0, next = 0;
        for (int at : SLOTS) {
            if (at > handed && at <= after) slots++;
            else if (at > after && next == 0) next = at;
        }
        String xp = "+" + waiting / EACH * XP + " SkyBlock XP";
        if (slots > 0) return xp + " and " + (slots == 1 ? "a backpack slot" : slots + " backpack slots");
        return next == 0 ? xp : xp + " \u00b7 next backpack slot at " + next;
    }

    String souls() { return waiting + " " + Plural.of(waiting, "soul"); }
}
