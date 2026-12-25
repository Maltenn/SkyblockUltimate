package io.github.maltenn.skyblockultimate.core.command;

import java.util.Collection;
import java.util.Locale;
import java.util.Optional;

/** The word somebody most likely meant. */
public final class Nearest {
    private Nearest() {
    }

    /** The start of one of the words, else the one with the fewest typos; empty when none is close. */
    public static Optional<String> of(String typed, Collection<String> words) {
        String wrong = typed.toLowerCase(Locale.ROOT);
        String best = null;
        int least = wrong.length() < 3 ? 1 : wrong.length() < 6 ? 2 : 3; // one more than is forgiven
        for (String word : words) {
            if (wrong.length() >= 2 && word.startsWith(wrong)) return Optional.of(word);
            int typos = typos(wrong, word);
            if (typos < least) {
                least = typos;
                best = word;
            }
        }
        return Optional.ofNullable(best);
    }

    /** Letters added, left out or changed, and neighbors swapped: each counts one. */
    static int typos(String a, String b) {
        int[][] cost = new int[a.length() + 1][b.length() + 1];
        for (int i = 0; i <= a.length(); i++) {
            for (int j = 0; j <= b.length(); j++) {
                if (i == 0 || j == 0) {
                    cost[i][j] = i + j;
                    continue;
                }
                int change = cost[i - 1][j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1);
                cost[i][j] = Math.min(change, Math.min(cost[i - 1][j], cost[i][j - 1]) + 1);
                if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) {
                    cost[i][j] = Math.min(cost[i][j], cost[i - 2][j - 2] + 1);
                }
            }
        }
        return cost[a.length()][b.length()];
    }
}
