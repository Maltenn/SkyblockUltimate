package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Objects;

final class PetLevels {
    private static final int[] COST = load();

    private PetLevels() { }

    private static int[] load() {
        try (InputStream input = PetLevels.class.getResourceAsStream("/skyblockultimate/pet-xp.txt")) {
            String table = new String(Objects.requireNonNull(input).readAllBytes(), StandardCharsets.US_ASCII);
            return Arrays.stream(table.strip().split("\\s+")).mapToInt(Integer::parseInt).toArray();
        } catch (IOException e) {
            throw new IllegalStateException("Cannot load pet XP", e);
        }
    }

    static int cap(String name) {
        return switch (name) {
            case "Golden Dragon", "Jade Dragon", "Rose Dragon", "Golden Dragon Egg",
                    "Jade Dragon Egg", "Rose Dragon Egg" -> 200;
            default -> 100;
        };
    }

    /** XP from this level to the next. A dragon hatches into level 101, pays little for
     * level 102 and then repeats the final cost (same curve as {@code PetLeveling} in api). */
    static int cost(String name, Rarity tier, int level) {
        if (level < 1 || level >= cap(name)) {
            return 0;
        }
        if (level == 100) return 0;
        if (level == 101) return 5_555;
        int offset = name.equals("Bingo") ? 0 : switch (tier) {
            case COMMON -> 0;
            case UNCOMMON -> 6;
            case RARE -> 11;
            case EPIC -> 16;
            default -> 20;
        };
        return COST[Math.min(COST.length - 1, offset + level - 1)];
    }
}
