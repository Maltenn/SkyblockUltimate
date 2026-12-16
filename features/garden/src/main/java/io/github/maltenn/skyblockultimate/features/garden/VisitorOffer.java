package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Plain menu lore, unverified until we have a visitor recording. No slot or menu type assumptions. */
record VisitorOffer(String name, List<Item> requests, List<Item> rewards, long brass) {
    record Item(String name, long count, boolean missing) {
    }

    private static final TextPattern REQUIRED = TextPattern.of("garden.visitor.required",
            "(?i)items required:?", "Items Required:", "ITEMS REQUIRED");
    private static final TextPattern REWARDS = TextPattern.of("garden.visitor.rewards",
            "(?i)rewards:?", "Rewards:");
    private static final TextPattern CHARMED = TextPattern.of("garden.visitor.charmed",
            "(?i)(?<text>.+?)\\s*(?:[❤♥]\uFE0F?|\\(charmed\\))", "+150 Copper ❤", "Sam (Charmed)");
    private static final String NUMBER = "(?:\\d{1,3}(?:,\\d{3})+|\\d+)";
    private static final TextPattern BRASS = TextPattern.of("garden.visitor.brass",
            "(?i)\\+?\\s*(?<amount>" + NUMBER + ")\\s+(?:Brass|Copper)", "+20 Brass", "+1,200 Copper");
    private static final TextPattern AMOUNT = TextPattern.of("garden.visitor.amount",
            "(?i)(?<name>.+?)\\s+[x×]\\s*(?<amount>" + NUMBER + ")", "Enchanted Hay Bale x2,240");
    private static final TextPattern PREFIX = TextPattern.of("garden.visitor.prefix",
            "(?i)(?<amount>" + NUMBER + ")x?\\s+(?<name>.+)", "2x Gold Essence", "3 Fine Flour");
    private static final TextPattern MISSING = TextPattern.of("garden.visitor.missing",
            "(?i)(?<text>.+?)\\s*(?:✖|✗|❌|\\(missing\\))", "Wheat x2 (Missing)", "Carrot ✖");
    private static final TextPattern BONUS = TextPattern.of("garden.visitor.bonus",
            "(?i)\\+?\\s*[\\d.,]+[km]?\\s+(?:[\\p{L} ]+ (?:XP|Experience|Powder)|Bits|Pelts)",
            "+5k Farming XP", "+15 Garden Experience", "+5 Bits");
    private static final TextPattern FOOTER = TextPattern.of("garden.visitor.footer",
            "(?i)(?:click |you (?:don't|do not|have|need) |right-click |left-click ).*",
            "Click to accept!", "You don't have the required items!");

    static Optional<VisitorOffer> read(Menu menu, String waiting) {
        for (MenuItem button : menu.items()) {
            try {
                List<String> lore = button.lore();
                for (int i = 0; i < lore.size(); i++) {
                    if (REQUIRED.compiled().matcher(lore.get(i).strip()).matches()) {
                        var offer = parse(visitor(menu, waiting), lore.subList(i + 1, lore.size()));
                        if (offer.isPresent()) {
                            return offer;
                        }
                        break;
                    }
                }
            } catch (NumberFormatException | ArithmeticException ignored) {
                // Out-of-range quantities must never turn into a misleading partial quote.
            }
        }
        return Optional.empty();
    }

    private static String visitor(Menu menu, String waiting) {
        String title = clean(menu.title());
        for (MenuItem item : menu.items()) {
            if (item.loreValue("Times Visited").isPresent()) {
                return clean(item.name());
            }
        }
        for (String name : waiting.split(", ")) {
            if (!name.isBlank() && (title.equalsIgnoreCase(name)
                    || menu.items().stream().anyMatch(item -> clean(item.name()).equalsIgnoreCase(name)))) {
                return name;
            }
        }
        return title;
    }

    private static String clean(String name) {
        return GardenTab.name(uncharm(name.strip()));
    }

    private static String uncharm(String line) {
        var charm = CHARMED.compiled().matcher(line);
        return charm.matches() ? charm.group("text").strip() : line;
    }

    private static Optional<VisitorOffer> parse(String name, List<String> lore) {
        List<Item> requests = new ArrayList<>();
        List<Item> rewards = new ArrayList<>();
        boolean bonus = false;
        boolean paying = false;
        long brass = 0;
        for (String raw : lore) {
            String line = uncharm(raw.strip());
            if (REWARDS.compiled().matcher(line).matches()) {
                paying = true;
            } else if (!line.isEmpty()) {
                if (FOOTER.compiled().matcher(line).matches()) {
                    break;
                }
                if (!paying) {
                    var missing = MISSING.compiled().matcher(line);
                    requests.add(missing.matches() ? item(missing.group("text"), true) : item(line, false));
                } else {
                    var currency = BRASS.compiled().matcher(line);
                    if (currency.matches()) {
                        brass = Math.addExact(brass, quantity(currency.group("amount")));
                    } else if (BONUS.compiled().matcher(line).matches()) {
                        bonus = true;
                    } else {
                        rewards.add(item(line.startsWith("+") ? line.substring(1).strip() : line, false));
                    }
                }
            }
        }
        if (name.isBlank() || requests.isEmpty() || !paying || (!bonus && brass == 0 && rewards.isEmpty())) {
            return Optional.empty();
        }
        return Optional.of(new VisitorOffer(name, List.copyOf(requests), List.copyOf(rewards), brass));
    }

    private static Item item(String line, boolean missing) {
        var match = AMOUNT.compiled().matcher(line);
        if (!match.matches()) {
            match = PREFIX.compiled().matcher(line);
            if (!match.matches()) {
                return new Item(line, 1, missing);
            }
        }
        return new Item(match.group("name").strip(), quantity(match.group("amount")), missing);
    }

    private static long quantity(String amount) {
        long count = Long.parseLong(amount.replace(",", ""));
        if (count <= 0) {
            throw new NumberFormatException(amount);
        }
        return count;
    }
}
