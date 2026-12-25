package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import static io.github.maltenn.skyblockultimate.api.skyblock.StarlynPatterns.*;

/** A short consecutive sequence. Nothing is hidden while it is being read. */
final class ContestBlock {
    // Feesh StarlynContests.kt, in ascending order of coupon award.
    static final List<String> RANKS = List.of("COMMON", "UNCOMMON", "RARE", "EPIC",
            "LEGENDARY", "MYTHIC", "DIVINE", "SPECIAL");

    record Result(long points, String bracket, boolean personalBest, long previous, String place) {
        String summary(String sister, long bestSeen) {
            int rank = RANKS.indexOf(bracket);
            long change = points - (personalBest ? previous : bestSeen);
            String delta = personalBest ? " · personal best, +" + change 
                    : bestSeen <= 0 || change > 0 ? "" : change == 0 ? " · same as your best seen" : " · " + -change + " below your best seen";
            String rewards = rank < 0 ? "" : " · " + (10 + rank * 5) + " coupons + "
                    + (10 + rank * 10 + (sister.equals("Miria") ? 10 : 0)) + " Forest Essence";
            return sister + "'s Contest · " + points + " points · " + bracket + delta + rewards + " · Claim at " + place;
        }
    }

    record Complete(List<String> lines, Result result, String extra) {
        ChatFilter.Decision display(String sister, long best) {
            return ChatFilter.Decision.compact(lines, result == null ? extra : result.summary(sister, best));
        }
    }

    private enum Next { START, SCORE, PREV, PLACE, SWEEP_UP, ENCOURAGEMENT }
    private Next next = Next.START;
    private final List<String> lines = new ArrayList<>(4);
    private long deadline;
    private String bracket, detail;
    private long points, previous;
    private boolean personalBest;

    void reset() {
        next = Next.START;
        lines.clear();
    }

    private static long number(String raw) {
        String value = raw.replace(",", "");
        int power = switch (value.charAt(value.length() - 1)) {
            case 'k', 'K' -> 3;
            case 'm', 'M' -> 6;
            default -> 0;
        };
        if (power > 0) value = value.substring(0, value.length() - 1);
        return new BigDecimal(value).movePointRight(power).intValueExact();
    }

    Complete accept(String line, String sister, long now) {
        if (now > deadline) reset();
        if (next != Next.START) {
            lines.add(line);
            try {
                switch (next) {
                    case SCORE -> {
                        var match = BEST.compiled().matcher(line);
                        personalBest = match.matches();
                        if (!personalBest) match = POINTS.compiled().matcher(line);
                        if (match.matches() && sister.equals(match.group("sister"))) {
                            points = number(match.group("points"));
                            previous = 0;
                            next = personalBest ? Next.PREV : Next.PLACE;
                            return null;
                        }
                    }
                    case PREV -> {
                        var match = PREVIOUS.compiled().matcher(line);
                        if (match.matches() && sister.equals(match.group("sister"))) {
                            previous = number(match.group("previous"));
                            if (previous < points) {
                                next = Next.PLACE;
                                return null;
                            }
                        }
                    }
                    case PLACE -> {
                        var match = CLAIM.compiled().matcher(line);
                        if (match.matches() && sister.equals(match.group("sister")))
                            return finish(new Result(points, bracket, personalBest, previous, match.group("place")), "");
                    }
                    case SWEEP_UP -> {
                        var match = SWEEP.compiled().matcher(line);
                        if (match.matches()) return finish(null, detail + " · Sweep +" + match.group("percent"));
                    }
                    case ENCOURAGEMENT -> {
                        var match = KEEP.compiled().matcher(line);
                        if (match.matches() && sister.equals(match.group("sister"))) return finish(null, detail);
                    }
                    default -> throw new IllegalStateException();
                }
            } catch (NumberFormatException | ArithmeticException invalidScore) {
                // Out of range or fractional points cannot be saved faithfully.
            }
            reset();
        }
        if (line.startsWith("[NPC] ")) {
            var rank = BRACKET.compiled().matcher(line);
            var record = RECORD.compiled().matcher(line);
            if (rank.matches() && sister.equals(rank.group("sister"))) {
                bracket = rank.group("bracket");
                next = Next.SCORE;
            } else if (record.matches() && sister.equals(record.group("sister"))) {
                detail = sister + "'s Contest · Beat " + record.group("logs") + " " + record.group("wood") + " logs!";
                next = Next.ENCOURAGEMENT;
            }
        } else if (line.startsWith("PERSONAL BEST")) {
            var collection = COLLECTION.compiled().matcher(line);
            if (collection.matches()) {
                detail = collection.group("wood") + " personal best · " + collection.group("logs") + " logs (+"
                        + collection.group("delta") + ")";
                next = Next.SWEEP_UP;
            }
        }
        if (next != Next.START) {
            deadline = now + 10000;
            lines.add(line);
        }
        return null;
    }

    private Complete finish(Result score, String extra) {
        var complete = new Complete(List.copyOf(lines), score, extra);
        reset();
        return complete;
    }
}
