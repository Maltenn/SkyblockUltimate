package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Objects;

/** Pet XP thresholds for a stored pet type id and tier. Levels start at one. */
@Experimental
public final class PetLeveling {
    private static final int[] TOTALS = loadTotals();
    private final int offset;
    private final int cap;

    public PetLeveling(String type, Rarity tier) {
        cap = switch (type) {
            case "GOLDEN_DRAGON", "JADE_DRAGON", "ROSE_DRAGON" -> 200;
            default -> 100;
        };
        offset = type.equals("BINGO") ? 0 : switch (tier) {
            case COMMON -> 0;
            case UNCOMMON -> 6;
            case RARE -> 11;
            case EPIC -> 16;
            default -> 20;
        };
    }

    private static int[] loadTotals() {
        try (var input = PetLeveling.class.getResourceAsStream("/skyblockultimate/item/pet-xp.txt")) {
            String table = new String(Objects.requireNonNull(input).readAllBytes(), StandardCharsets.US_ASCII);
            int[] costs = Arrays.stream(table.strip().split("\\s+")).mapToInt(Integer::parseInt).toArray();
            // Prefix sums shared across tiers. A dragon hatches straight into level 101, pays little for
            // level 102 and then repeats the final cost through level 200.
            int[] totals = new int[20 + 200];
            for (int i = 1; i < totals.length; i++) {
                int beyond = i - costs.length;
                totals[i] = totals[i - 1] + switch (beyond) {
                    case 1 -> 0;
                    case 2 -> 5_555;
                    default -> costs[Math.min(i, costs.length) - 1];
                };
            }
            return totals;
        } catch (IOException e) {
            throw new IllegalStateException("Cannot load pet XP costs", e);
        }
    }

    public int cap() {
        return cap;
    }

    /** XP from level to level + 1, or zero outside the leveling range. */
    public int cost(int level) {
        return level < 1 || level >= cap ? 0 : totalFor(level + 1) - totalFor(level);
    }

    /** Total XP required to reach a level between one and the cap, inclusive. */
    public int totalFor(int level) {
        if (level < 1 || level > cap) {
            throw new IllegalArgumentException("Invalid pet level " + level);
        }
        return TOTALS[offset + level - 1] - TOTALS[offset];
    }

    /**
     * The level this much XP would be without the cap. Each level past it costs as much as the last one, which is
     * how a Golden Dragon goes on after level 102. Hypixel shows no such level.
     */
    public int uncapped(double totalExp) {
        var progress = levelAt(totalExp);
        return progress.level() + (int) Math.min(100_000, progress.overflow() / cost(cap - 1));
    }

    /** At the cap, only overflow can be nonzero among the XP fields. */
    @Experimental
    public record Progress(int level, double xpInto, int xpForNext, double xpToMax, double overflow) { }

    /** Resolve a finite nonnegative XP total, preserving fractional XP at level boundaries. */
    public Progress levelAt(double totalExp) {
        if (!Double.isFinite(totalExp) || totalExp < 0) {
            throw new IllegalArgumentException("Invalid pet XP " + totalExp);
        }
        int max = totalFor(cap);
        if (totalExp >= max) {
            return new Progress(cap, 0, 0, 0, totalExp - max);
        }
        int low = 1;
        int high = cap;
        while (high - low > 1) {
            int middle = (low + high) / 2;
            if (totalFor(middle) <= totalExp) {
                low = middle;
            } else {
                high = middle;
            }
        }
        return new Progress(low, totalExp - totalFor(low), cost(low), max - totalExp, 0);
    }
}
