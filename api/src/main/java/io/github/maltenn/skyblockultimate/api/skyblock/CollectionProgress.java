package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;

/**
 * One collection as its menu last showed it, plus what was counted since.
 *
 * @param id SkyBlock item id, or {@code @} and the name for a boss, which cannot be counted here
 * @param have the menu's number plus counted gains
 * @param goals amounts of the tiers not reached yet, lowest first: all of them after the collection's own
 *     page was open, one after its category page, none when maxed
 * @param reward first reward of the next tier, or empty
 * @param counted true once gains were added to the menu's number
 */
@Experimental
public record CollectionProgress(String id, String name, int tier, double have, double error, List<Long> goals, String reward,
                 long readAt, boolean counted) {
    public CollectionProgress {
        goals = List.copyOf(goals);
        if (id.isBlank() || name.isBlank() || tier < 0 || !Double.isFinite(have) || have < 0
                || !Double.isFinite(error) || error < 0 || goals.stream().anyMatch(goal -> goal <= 0))
            throw new IllegalArgumentException("Invalid collection");
    }

    /** Tiers reached by counting move the next goal along. */
    public CollectionProgress with(double amount) {
        int next = tier;
        int passed = 0;
        while (passed < goals.size() && goals.get(passed) <= amount) {
            passed++;
            next++;
        }
        return new CollectionProgress(id, name, next, amount, error, goals.subList(passed, goals.size()),
                passed == 0 ? reward : "", readAt, true);
    }

    public boolean unfinished() {
        return !goals.isEmpty();
    }

    public long goal() {
        return goals.isEmpty() ? 0 : goals.getFirst();
    }

    public double left() {
        return Math.max(0, goal() - have);
    }

    public double share() {
        return goals.isEmpty() ? 1 : Math.min(1, have / goal());
    }

    public boolean exact() {
        return !counted && error == 0;
    }

    /** {@code Sand VIII} while a tier is open, else {@code Sand}. */
    public String nextName() {
        return goals.isEmpty() ? name : name + " " + roman(tier + 1);
    }

    public static String roman(int number) {
        String[] tens = {"", "X", "XX", "XXX", "XL", "L", "LX", "LXX", "LXXX", "XC"};
        String[] ones = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX"};
        return number >= 100 ? Integer.toString(number) : tens[number / 10] + ones[number % 10];
    }

    public static int number(String roman) {
        int sum = 0;
        int last = 0;
        for (int i = roman.length() - 1; i >= 0; i--) {
            int n = switch (roman.charAt(i)) {
                case 'M' -> 1000;
                case 'D' -> 500;
                case 'C' -> 100;
                case 'L' -> 50;
                case 'X' -> 10;
                case 'V' -> 5;
                default -> 1;
            };
            sum += n < last ? -n : n;
            last = n;
        }
        return sum;
    }
}
