package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.BazaarMenusTest.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.BazaarPatterns;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class FlipPatternsTest {
    @Test
    void tax() {
        for (String value : List.of("1", "1.25", "1.1")) {
            var screen = menu("Bazaar", button("Other"), button("Sell", "  Current tax: " + value + "% "));
            assertEquals(Double.parseDouble(value) / 100, BazaarPatterns.tax(screen).orElseThrow());
        }
        for (String line : List.of("Current tax:", "Tax: 1%", "Current tax: -1%")) {
            assertFalse(BazaarPatterns.TAX.compiled().matcher(line).matches());
        }
        for (String line : List.of("Current tax: 0%", "Current tax: 50%")) {
            assertTrue(BazaarPatterns.tax(menu("Bazaar", button("Sell", line))).isEmpty());
        }
    }

    @Test
    void uniqueRoutes() {
        var routes = new ArrayList<>(OrderPatterns.CHAT);
        routes.add(BazaarLimitPatterns.INSTANT);
        var lines = new ArrayList<String>();
        routes.forEach(p -> lines.addAll(p.examples()));
        for (String suffix : List.of("Buy Order Setup! 1x Coal for 4.4 coins.",
                "Buy Order Setup! 50x Enchanted Iron Ingot for 26,085 coins.",
                "Sell Offer Setup! 447,199x Spider Essence for 486,999,711 coins.",
                "Claimed 640x Raw Cod worth 193,088 coins bought for 301.7 each!",
                "Claimed 64x Carrot worth 38.4 coins bought for 0.6 each!",
                "Cancelled! Refunded 12,345 coins from cancelling Buy Order!",
                "Cancelled! Refunded 26x Titanoboa Shard from cancelling Sell Offer!",
                "Cancelled! Refunded 1x Prosperity I from cancelling Sell Offer!",
                "Bought 64x Raw Cod for 25,146 coins!")) lines.add("[Bazaar] " + suffix);
        for (String line : lines) {
            assertEquals(1, routes.stream().filter(p -> p.compiled().matcher(line).matches()).count(), line);
        }
        check(0, 150, 5, 30);
        check(1, 1234567.8, 2048, 610.5);
    }

    private void check(int index, double coins, double amount, double price) {
        var pattern = OrderPatterns.SELL_CLAIM;
        var match = pattern.compiled().matcher(pattern.examples().get(index));
        assertTrue(match.matches());
        assertEquals(coins, OrderPatterns.number(match.group("coins")));
        assertEquals(amount, OrderPatterns.number(match.group("amount")));
        assertEquals(price, OrderPatterns.number(match.group("price")));
    }
}
