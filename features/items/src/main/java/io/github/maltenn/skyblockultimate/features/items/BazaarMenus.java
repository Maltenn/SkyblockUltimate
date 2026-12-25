package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;

final class BazaarMenus {
    enum Page { PRODUCT, INSTANT, ORDER_AMOUNT, ORDER_PRICE, NONE }
    record View(Page page, Optional<String> product) {}
    record InstantBuy(OptionalLong space, OptionalDouble price, int stack) {}

    /** Source: SkyHanni HarpFeatures.kt (captured title "Harpy ➜ Instant Buy"), Feesh GuiUtils.kt; OBSERVED */
    static final TextPattern INSTANT = TextPattern.of("menu.items.bazaar_instant_buy",
            "(?<product>.+) ➜ Instant Buy", "Harpy ➜ Instant Buy", "Wheat ➜ Instant Buy");
    /** Source: SkyHanni BazaarApi.kt; OBSERVED */
    static final TextPattern ORDER = TextPattern.of("menu.items.bazaar_order_amount",
            "How many do you want\\?", "How many do you want?");
    /** Source: SkyHanni BazaarApi.kt; OBSERVED */
    static final TextPattern PRICE = TextPattern.of("menu.items.bazaar_order_price",
            "How much do you want to pay\\?", "How much do you want to pay?");
    /** Source: Skyblocker BazaarMax.java; OBSERVED */
    static final TextPattern CAP = TextPattern.of("items.bazaar_buy_up_to",
            "Buy up to (?<amount>[\\d,]+)x\\.?", "Buy up to 71,680x.");
    /** Source: the Instant Buy menu in our recording 2026-12-17_15-08-49.jsonl; VERIFIED */
    static final TextPattern AMOUNT = TextPattern.of("items.bazaar_lore_amount",
            "(?i)(?:Amount:\\s*)?(?<amount>[\\d,]+)\\s*x?", "Amount: 2,240x", "16");
    /** Source: the Instant Buy menu in our recording 2026-12-17_15-08-49.jsonl; VERIFIED */
    static final TextPattern TOTAL = TextPattern.of("items.bazaar_lore_price",
            "(?i)(?:(?:Total(?: Price| Cost)?|Price|Cost):\\s*)?(?<price>[\\d,]+(?:\\.\\d+)?)\\s*(?:coins?)?",
            "Price: 0.7 coins", "Price: 46.6 coins", "Price: 12,345.6 coins", "12,345.6 coins");
    /** Source: Skyblocker AbstractSignEditScreenMixin.java and Skysoft InputMath.kt (the word "price" in the third line, no full line); OBSERVED for that word */
    static final TextPattern SIGN_PRICE = TextPattern.of("items.bazaar_sign_price",
            "(?i).*\\b(?:price|coins?|pay)\\b.*", "Enter price", "Coins per unit", "price");

    /** Source: live recording 2026-12-17 (every product page), SkyHanni BazaarApi.kt; VERIFIED */
    static final TextPattern BUY = TextPattern.of("menu.items.bazaar_buy_instantly", "Buy Instantly", "Buy Instantly");

    private static final TitleMatch INSTANT_TITLE = new TitleMatch(INSTANT);
    private static final TitleMatch ORDER_TITLE = new TitleMatch(ORDER);
    private static final TitleMatch PRICE_TITLE = new TitleMatch(PRICE);
    private static final View AMOUNT_VIEW = new View(Page.ORDER_AMOUNT, Optional.empty());
    private static final View PRICE_VIEW = new View(Page.ORDER_PRICE, Optional.empty());
    private static final View NO_VIEW = new View(Page.NONE, Optional.empty());

    private BazaarMenus() {}

    static Optional<String> productId(Menu menu, Prices prices) {
        return menu.titleDetail().flatMap(name -> prices.idForName(name)
                .or(() -> menu.item(name).flatMap(i -> i.skyblockId()))).filter(id -> !id.isBlank());
    }

    /**
     * The product whose own page is open. "Mining ➜ Coal" lists four products and is no page of Coal, and long titles
     * are cut, so this goes by the button only a product's page has: its first lore line is the full name.
     */
    static Optional<String> openProduct(Menu menu, Prices prices) {
        if (view(menu).page() != Page.PRODUCT) return Optional.empty();
        for (MenuItem item : menu.items()) {
            if (!BUY.compiled().matcher(item.name()).matches()) continue;
            String name = item.lore().isEmpty() ? "" : item.lore().getFirst().strip();
            return prices.idForName(name).or(() -> menu.item(name).flatMap(MenuItem::skyblockId))
                    .filter(id -> prices.bazaarBuy(id).isPresent() || prices.bazaarSell(id).isPresent())
                    .or(() -> productId(menu, prices));
        }
        return Optional.empty();
    }

    static View view(Menu menu) {
        if (INSTANT_TITLE.test(menu.title())) {
            var instant = INSTANT.compiled().matcher(menu.title());
            if (instant.matches()) return new View(Page.INSTANT, Optional.of(instant.group("product")));
        }
        if (ORDER_TITLE.test(menu.title())) return AMOUNT_VIEW;
        if (PRICE_TITLE.test(menu.title())) return PRICE_VIEW;
        if (menu.type().equals("bazaar_item") && menu.titleDetail().isPresent()) {
            return new View(Page.PRODUCT, menu.titleDetail());
        }
        return NO_VIEW;
    }

    static boolean priceSign(List<String> lines) {
        return lines.stream().anyMatch(line -> SIGN_PRICE.compiled().matcher(line).matches());
    }

    static OptionalLong cap(Menu menu) {
        return menu.item("Custom Amount").map(item -> amount(item, CAP)).orElse(OptionalLong.empty());
    }

    private static OptionalLong amount(MenuItem item, TextPattern pattern) {
        for (String line : item.lore()) {
            var match = pattern.compiled().matcher(line.strip());
            if (match.matches()) {
                try {
                    return OptionalLong.of(Integer.parseInt(match.group("amount").replace(",", "")));
                } catch (NumberFormatException ignored) {
                    // Malformed or too large for a menu quantity.
                }
            }
        }
        return OptionalLong.empty();
    }

    private static OptionalDouble total(MenuItem item) {
        for (String line : item.lore()) {
            var match = TOTAL.compiled().matcher(line.strip());
            if (match.matches() && (line.contains(":") || line.toLowerCase(Locale.ROOT).contains("coin"))) {
                try {
                    double value = Double.parseDouble(match.group("price").replace(",", ""));
                    if (value > 0 && Double.isFinite(value)) {
                        return OptionalDouble.of(value);
                    }
                } catch (NumberFormatException ignored) {
                    // Skip malformed prices.
                }
            }
        }
        return OptionalDouble.empty();
    }

    static InstantBuy instant(Menu menu) {
        OptionalLong space = OptionalLong.empty();
        OptionalDouble depth = OptionalDouble.empty();
        OptionalDouble one = OptionalDouble.empty();
        int stack = 0;
        for (MenuItem item : menu.items()) {
            String name = item.name().toLowerCase(Locale.ROOT);
            var amount = amount(item, AMOUNT);
            long count = amount.orElse(-1);
            if (ItemPatterns.INVENTORY.compiled().matcher(name).matches()) {
                space = amount;
                var total = total(item);
                if (count > 0 && total.isPresent()) {
                    depth = OptionalDouble.of(total.getAsDouble() / count);
                }
            } else if (count == 1 && !ItemPatterns.STACK.compiled().matcher(name).matches()) {
                one = total(item);
            } else if (count == 16 || count == 64 || (count == 1 && ItemPatterns.STACK.compiled().matcher(name).matches())) {
                stack = (int) count;
            }
        }
        return new InstantBuy(space, depth.isPresent() ? depth : one, stack);
    }
}
