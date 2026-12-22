package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.*;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;
import static io.github.maltenn.skyblockultimate.features.items.RabbitPatterns.*;

final class MilestoneBook {
    record Goal(int number, String kind, long requirement, boolean claimable) {
        String key() { return kind + ":" + requirement; }
    }

    private final Map<String, Goal> goals = new LinkedHashMap<>();

    static Optional<ChocolateWallet> factory(Menu menu, OptionalDouble rate, Instant now) {
        for (var line : menu.item(13).map(MenuItem::lore).orElse(List.of())) {
            var match = ALL_TIME.compiled().matcher(line.strip());
            if (match.matches()) {
                try {
                    long total = ChocolateRead.number(match.group("amount"));
                    return Optional.of(new ChocolateWallet(new ChocolateRead.Factory(total, rate), now, 0));
                } catch (NumberFormatException invalid) {
                    return Optional.empty();
                }
            }
        }
        return Optional.empty();
    }

    static Optional<Goal> goal(MenuItem item) {
        var name = MILESTONE_NAME.compiled().matcher(item.name());
        int number = name.matches() ? Integer.parseInt(name.group("number")) : 0;
        boolean ready = item.lore().stream().anyMatch(s -> MILESTONE_CLAIMABLE.compiled().matcher(s.strip()).matches());
        for (String raw : item.lore()) {
            var factory = MILESTONE_ALL_TIME.compiled().matcher(raw.strip());
            var shop = MILESTONE_SHOP.compiled().matcher(raw.strip());
            if (!factory.matches() && !shop.matches()) continue;
            boolean spent = shop.matches();
            if (!spent && number == 0) continue;
            long amount = (long) OrderPatterns.number((spent ? shop : factory).group("amount"));
            if (amount > 0) return Optional.of(new Goal(number, spent ? "shop" : "factory", amount, ready));
        }
        return Optional.empty();
    }

    List<Goal> read(Menu menu) {
        var page = menu.items().stream().map(MilestoneBook::goal).flatMap(Optional::stream).toList();
        for (var goal : page) goals.put(goal.key(), goal);
        return page;
    }

    boolean empty() { return goals.isEmpty(); }
    long claimable() { return goals.values().stream().filter(Goal::claimable).count(); }

    private Optional<Goal> next(String kind, long value) {
        return goals.values().stream().filter(g -> g.kind.equals(kind) && !g.claimable && g.requirement > value)
                .min(Comparator.comparingLong(Goal::requirement));
    }

    Optional<Goal> nextFactory(long total) { return next("factory", total); }
    Optional<Goal> nextShop(long spent) { return next("shop", spent); }

    static OptionalLong secondsTo(Goal goal, ChocolateWallet.Estimate estimate) {
        double rate = estimate.rate().orElse(0);
        return rate <= 0 ? OptionalLong.empty()
                : OptionalLong.of(Math.max(0, (long) Math.ceil((goal.requirement - estimate.balance()) / rate)));
    }

    String encode() {
        return goals.values().stream().map(g -> g.key() + ":" + g.number).collect(Collectors.joining(","));
    }

    static MilestoneBook decode(String data) {
        var book = new MilestoneBook();
        for (String entry : data.split(",")) {
            String[] p = entry.split(":");
            if (p.length != 3 || !(p[0].equals("factory") || p[0].equals("shop"))) continue;
            try {
                var goal = new Goal(Integer.parseInt(p[2]), p[0], Long.parseLong(p[1]), false);
                if (goal.number >= 0 && goal.requirement > 0) book.goals.put(goal.key(), goal);
            } catch (NumberFormatException ignored) {
                // Ignore an invalid saved requirement.
            }
        }
        return book;
    }
}
