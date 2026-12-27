package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Plain menu lore. No slot or menu type assumptions. */
record VisitorOffer(String name, List<Item> requests, List<Item> rewards, long brass) {
    record Item(String name, long count, boolean missing) {
    }

    /** Source: SkyHanni VisitorRewardWarning.kt, VisitorListener.kt (button name "Accept Offer"); OBSERVED */
    static final TextPattern ACCEPT = TextPattern.of("garden.visitor.accept",
            "(?i)Accept(?: Offer)?", "Accept Offer", "Accept");
    /** Source: Skyblocker VisitorHelper.java (NPC info item, slot 13), SkyHanni LogBookStats.kt; OBSERVED */
    private static final TextPattern VISITS = TextPattern.of("garden.visitor.visits",
            ".*Times Visited.*", "Times Visited: 3", "Times Visited: 22");
    /** Source: SkyHanni GardenVisitorCompactChat.kt, VisitorToolTipParserTest.kt, GardenVisitorTooltipTest.kt; OBSERVED */
    private static final TextPattern REWARD = TextPattern.of("garden.visitor.reward",
            "\\+?\\s*(?<item>.+)", "+2x Gold Essence", "+Crystal Hollows Pass", "Space Helmet",
            "Jacob's Ticket", "Flowering Bouquet", "Dead Bush", "Turbo-Carrot I Book", "Visitors' Gratitude");
    /** Source: SkyHanni GardenVisitorTooltip.kt; OBSERVED */
    private static final TextPattern REQUIRED = TextPattern.of("garden.visitor.required",
            "(?i)items required:?", "Items Required:", "ITEMS REQUIRED");
    /** Source: SkyHanni VisitorTooltipParser.kt, VisitorToolTipParserTest.kt; OBSERVED */
    static final TextPattern REWARDS = TextPattern.of("garden.visitor.rewards",
            "(?i)rewards:?", "Rewards:");
    /**
     * Source: SkyHanni GardenVisitorTooltipTest.kt (heart suffix); OBSERVED. The {@code (Charmed)}
     * form has no reference and is kept only as a harmless fallback.
     */
    private static final TextPattern CHARMED = TextPattern.of("garden.visitor.charmed",
            "(?i)(?<text>.+?)\\s*(?:[❤♥]\uFE0F?|\\(charmed\\))", "+150 Copper ❤", "Visitors' Gratitude ❤",
            "Astronaut Minion Skin ❤", "Sam (Charmed)");
    private static final String NUMBER = "(?:\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.\\d+)?[kmb]?";
    /** Source: SkyHanni GardenVisitorTooltip.kt (copper), GardenVisitorDropStatistics.kt; Brass no reference; OBSERVED */
    static final TextPattern BRASS = TextPattern.of("garden.visitor.brass",
            "(?i)\\+?\\s*(?<amount>" + NUMBER + ")\\s+(?:Brass|Copper)", "+20 Brass", "+1,200 Copper",
            "+20 Copper", "+23 Copper", "+150 Copper", "+32 Copper");
    /** Source: SkyHanni VisitorToolTipParserTest.kt; OBSERVED */
    private static final TextPattern AMOUNT = TextPattern.of("garden.visitor.amount",
            "(?i)(?<name>.+?)\\s+[x×]\\s*(?<amount>" + NUMBER + ")", "Enchanted Hay Bale x2,240",
            "Enchanted Hay Bale x28", "Enchanted Sugar Cane x9,639", "Fine Flour x3");
    /** Source: SkyHanni UtilsPatterns.kt; OBSERVED */
    private static final TextPattern PREFIX = TextPattern.of("garden.visitor.prefix",
            "(?i)(?<amount>" + NUMBER + ")x?\\s+(?<name>.+)", "2x Gold Essence", "3 Fine Flour",
            "8x Enchanted Pork", "10x Glacite Jewel", "1.5k Wheat");
    /** Source: no reference (no reference mod marks single missing items); UNVERIFIED */
    private static final TextPattern MISSING = TextPattern.of("garden.visitor.missing",
            "(?i)(?<text>.+?)\\s*(?:✖|✗|❌|\\(missing\\))", "Wheat x2 (Missing)", "Carrot ✖");
    /** Source: SkyHanni GardenVisitorDropStatistics.kt; OBSERVED */
    static final TextPattern BONUS = TextPattern.of("garden.visitor.bonus",
            "(?i)\\+?\\s*[\\d.,]+[kmb]?\\s+(?:[\\p{L} ]+ (?:XP|Experience|Powder)|Bits|Pelts?)",
            "+5k Farming XP", "+15 Garden Experience", "+5 Bits", "+100k Farming XP", "+75 Garden Experience",
            "+7.2k Farming XP", "+10 Bits", "+2 Pelts", "+1 Pelt", "+11k Farming XP", "+1,241 Gemstone Powder",
            "+20 Garden Experience", "+18.2k Farming XP", "+12 Bits", "+968 Mithril Powder", "+754 Gemstone Powder");
    /** Source: SkyHanni GardenVisitorTooltipTest.kt, Skyblocker VisitorHelper.java (Click to give/refuse); OBSERVED */
    private static final TextPattern FOOTER = TextPattern.of("garden.visitor.footer",
            "(?i)(?:missing items\\b|click |you (?:don't|do not|have|need) |right-click |left-click ).*",
            "Missing items!", "Click to give!", "Click to accept!", "Click to refuse!",
            "You don't have the required items!");

    static Optional<VisitorOffer> read(Menu menu, String waiting) {
        if (menu.items().isEmpty()) return Optional.empty();
        var required = REQUIRED.compiled().matcher("");
        for (MenuItem button : menu.items()) {
            try {
                List<String> lore = button.lore();
                for (int i = 0; i < lore.size(); i++) {
                    if (required.reset(lore.get(i).strip()).matches()) {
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

    /** Visitor history is useful even when the price or reward lines cannot be read. */
    static Optional<String> visitor(Menu menu) {
        if (menu.items().isEmpty()) return Optional.empty();
        var accept = ACCEPT.compiled().matcher("");
        var required = REQUIRED.compiled().matcher("");
        for (MenuItem item : menu.items()) {
            if (accept.reset(item.name()).matches()) return Optional.of(visitor(menu, ""));
            for (String line : item.lore()) {
                if (required.reset(line.strip()).matches()) return Optional.of(visitor(menu, ""));
            }
        }
        return Optional.empty();
    }

    private static String visitor(Menu menu, String waiting) {
        String title = clean(menu.title());
        for (MenuItem item : menu.items()) {
            if (item.lore().stream().anyMatch(VISITS.compiled().asMatchPredicate())) {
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

    static String uncharm(String line) {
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
                        var reward = REWARD.compiled().matcher(line);
                        if (reward.matches()) rewards.add(item(reward.group("item"), false));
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
        int power = switch (Character.toLowerCase(amount.charAt(amount.length() - 1))) {
            case 'k' -> 3;
            case 'm' -> 6;
            case 'b' -> 9;
            default -> 0;
        };
        String digits = power == 0 ? amount : amount.substring(0, amount.length() - 1);
        long count = new BigDecimal(digits.replace(",", "")).movePointRight(power).longValueExact();
        if (count <= 0) {
            throw new NumberFormatException(amount);
        }
        return count;
    }
}
