package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.Optional;

/**
 * Something to save chocolate for outside the factory menu: a Chocolate Shop item, or an amount made of all time.
 *
 * @param amount the price, or the all-time chocolate the milestone asks for
 * @param due epoch seconds
 */
record ShopGoal(boolean milestone, String name, long amount, long due) {
    String encode() {
        return String.join("|", "v2", milestone ? "milestone" : "shop", name, Long.toString(amount), Long.toString(due));
    }

    static ShopGoal decode(String text) {
        String[] parts = text.split("\\|", -1);
        if (parts.length != 5 || !parts[0].equals("v2") || parts[2].isBlank()) return null;
        try {
            var goal = new ShopGoal(parts[1].equals("milestone"), parts[2], Long.parseLong(parts[3]), Long.parseLong(parts[4]));
            return goal.amount > 0 ? goal : null;
        } catch (NumberFormatException damaged) {
            return null;
        }
    }

    ShopGoal at(long time) {
        return new ShopGoal(milestone, name, amount, time);
    }

    boolean same(ShopGoal other) {
        return milestone == other.milestone && amount == other.amount && name.equals(other.name);
    }

    static boolean menu(Menu menu) {
        return ItemMatches.matches(ChocolatePatterns.TITLE, menu.title(), "Chocolate Shop")
                || ItemMatches.matches(RabbitPatterns.MILESTONE_TITLE, menu.title(), "Milestones");
    }

    /** What this icon of the shop or the milestone list costs. Milestones of chocolate spent in the shop take no time. */
    static Optional<ShopGoal> of(Menu menu, MenuItem item) {
        if (ItemMatches.matches(ChocolatePatterns.TITLE, menu.title(), "Chocolate Shop")) {
            for (String line : ChocolateRead.block(item.lore())) {
                var cost = ChocolatePatterns.COST.compiled().matcher(line.strip());
                if (!cost.matches()) continue;
                try {
                    long price = ChocolateRead.number(cost.group("amount"));
                    if (price > 0) return Optional.of(new ShopGoal(false, item.name().strip(), price, 0));
                } catch (NumberFormatException overflow) {
                    return Optional.empty();
                }
            }
            return Optional.empty();
        }
        if (!ItemMatches.matches(RabbitPatterns.MILESTONE_TITLE, menu.title(), "Milestones")) return Optional.empty();
        return MilestoneBook.goal(item).filter(goal -> goal.kind().equals("factory") && !goal.claimable())
                .map(goal -> new ShopGoal(true, "Chocolate milestone " + Format.shortNumber(goal.requirement()),
                        goal.requirement(), 0));
    }
}
