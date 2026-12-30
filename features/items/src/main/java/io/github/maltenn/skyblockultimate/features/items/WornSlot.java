package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * @param coins what the piece was worth when last seen in the menu, 0 when no price was known
 * @param facts its upgrades ({@link WornFacts}), empty when its stack was never seen
 * @param tip the piece's name and lore as the game wrote them, empty when only its name is known
 */
record WornSlot(State state, Optional<String> skyblockId, String name, String typeWord, long seenMillis, List<String> tip,
                double coins, String facts) {
    enum State { UNKNOWN, EMPTY, WORN }

    private static final int TIP_LINES = 80;
    private static final int TIP_CHARS = 200;

    static final WornSlot UNKNOWN = new WornSlot(State.UNKNOWN, Optional.empty(), "", "", 0, List.of(), 0, "");
    static final WornSlot EMPTY = new WornSlot(State.EMPTY, Optional.empty(), "", "", 0, List.of(), 0, "");

    static WornSlot worn(String id, String name, String word) {
        String shortName = name.codePointCount(0, name.length()) <= 40 ? name
                : name.substring(0, name.offsetByCodePoints(0, 39)) + "…";
        return new WornSlot(State.WORN, Optional.of(id), shortName, word, 0, List.of(), 0, "");
    }

    WornSlot withTip(List<String> lines) {
        return new WornSlot(state, skyblockId, name, typeWord, seenMillis,
                lines.stream().limit(TIP_LINES).map(line -> line.substring(0, Math.min(TIP_CHARS, line.length()))).toList(), coins, facts);
    }

    /** The same piece, whatever its lore counts by now. */
    boolean same(WornSlot other) {
        return state == other.state && skyblockId.equals(other.skyblockId) && name.equals(other.name)
                && typeWord.equals(other.typeWord);
    }

    /** The rarity its lore names. */
    Optional<Rarity> rarity() {
        for (String line : tip.reversed()) {
            String text = line.replaceAll("\u00a7.", "");
            if (WornKind.typeLine(text).isEmpty()) continue;
            // The longest name: "UNCOMMON" also has "COMMON" in it.
            return Arrays.stream(Rarity.values()).filter(rarity -> text.contains(rarity.display()))
                    .max(Comparator.comparingInt(rarity -> rarity.display().length()));
        }
        return Optional.empty();
    }

    WornSlot at(long millis) {
        return new WornSlot(state, skyblockId, name, typeWord, millis, tip, coins, facts);
    }

    WornSlot worth(double value) {
        return new WornSlot(state, skyblockId, name, typeWord, seenMillis, tip, value, facts);
    }

    WornSlot withFacts(String known) {
        return new WornSlot(state, skyblockId, name, typeWord, seenMillis, tip, coins, known);
    }

    String value() {
        return state == State.EMPTY ? "Empty" : name;
    }
}
