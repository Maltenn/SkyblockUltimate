package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.garden.ContestRewardPatterns.*;

final class ContestClaims {
    record Contest(String crop, ContestRead.Date date) {}
    record Claim(List<Contest> contests, Map<String, Long> rewards, Map<String, Long> books) {
        long count(String key) { return rewards.getOrDefault(key, 0L); }
    }
    record Personal(String crop, ContestBook.Best best) {}

    private final List<Contest> contests = new ArrayList<>();
    private final Map<String, Long> rewards = new HashMap<>();
    private final Map<String, Long> books = new HashMap<>();
    private boolean open;
    private long last;
    private long started;
    private Long score;
    private Long previous;

    boolean active() { return open || score != null; }

    Optional<Claim> expire(long now) {
        if (now - started > 3000) score = null;
        return open && now - last >= 2000 ? close() : Optional.empty();
    }

    Optional<Personal> personal(TextMatch line, long now) {
        if (now - started > 3000) score = null;
        try {
            if (line.pattern() == BEST_NEW) {
                started = now;
                score = ContestRead.amount(line.result());
                previous = null;
            } else if (line.pattern() == BEST_OLD && score != null) {
                previous = ContestRead.amount(line.result());
            } else if (line.pattern() == BEST_FORTUNE && score != null) {
                long value = score;
                score = null;
                double fortune = Double.parseDouble(line.group("fortune"));
                if (previous != null && Double.isFinite(fortune)) {
                    return Optional.of(new Personal(ContestRead.clean(line.group("crop")),
                            new ContestBook.Best(value, previous, fortune)));
                }
            }
        } catch (NumberFormatException invalid) {
            score = null;
        }
        return Optional.empty();
    }

    Optional<Claim> accept(TextMatch line, long now) {
        var expired = expire(now);
        var p = line.pattern();
        if (p == CLAIM_OPEN) {
            var prior = open ? close() : expired;
            open = true;
            last = now;
            return prior;
        }
        if (!open || p == BEST_NEW || p == BEST_OLD || p == BEST_FORTUNE) return expired;
        last = now;
        try {
            if (p == CLAIM_CONTEST) {
                contests.add(new Contest(ContestRead.clean(line.group("crop")), ContestRead.date(line.result())));
            } else if (p != CLAIM_REWARDS) {
                long amount = ContestRead.amount(line.result());
                String key;
                if (p == CLAIM_TICKET) key = line.group("type").equals("Carnival") ? "carnival_tickets" : "jacob_tickets";
                else if (p == CLAIM_MEDAL) key = "medals_" + line.group("tier");
                else if (p == CLAIM_BOOK) {
                    books.merge(line.group("crop"), amount, Long::sum);
                    key = "books";
                } else if (p == CLAIM_BITS) key = "bits";
                else key = "overclockers";
                rewards.merge(key, amount, Long::sum);
                if (p == CLAIM_BITS) return close();
            }
        } catch (IllegalArgumentException invalid) {
            // One unreadable date or amount cannot invalidate the rest of the block.
        }
        return Optional.empty();
    }

    private Optional<Claim> close() {
        open = false;
        if (contests.isEmpty() && rewards.isEmpty()) return Optional.empty();
        var result = new Claim(List.copyOf(contests), Map.copyOf(rewards), Map.copyOf(books));
        contests.clear();
        rewards.clear();
        books.clear();
        return Optional.of(result);
    }
}
