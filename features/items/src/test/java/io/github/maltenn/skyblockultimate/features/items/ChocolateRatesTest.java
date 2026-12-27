package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.time.Duration;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.ChocolateRates.*;
import static io.github.maltenn.skyblockultimate.features.items.ShopTradeTest.trade;

class ChocolateRatesTest {
    private final FixedPrices prices = new FixedPrices().bazaar("A", 200, 100).npc("A", 20).npc("P", 5);
    private final ChocolateRates rates = new ChocolateRates(prices, new ShopPricer(prices, "instant", 125, .01));

    private Product product(String name, String... costs) {
        return Product.from(ChocolateRead.entry(trade("A", name, costs),
                n -> n.equals("Pork") ? Optional.of("P") : Optional.empty()).orElseThrow(), prices);
    }

    @Test
    void extrasStackTaxAndUnknowns() {
        var p = product("Bar", "1,000,000 Chocolate", "Pork x2", "3 Coins");
        var stack = new Product(p.name(), p.key(), 2, p.cost(), p.coins(), p.materials(), true);
        var quote = rates.quote(stack);
        assertEquals(197.5, quote.value().orElseThrow());
        assertEquals(184.5, quote.rate().orElseThrow(), 0.00001);
        var missing = rates.quote(product("Bar", "1 Chocolate", "Mystery x2"));
        assertEquals("Mystery", missing.missing());
        assertTrue(missing.value().isPresent());
        assertTrue(missing.rate().isEmpty());
        assertEquals(List.of(p, stack), decode(encode(List.of(p, stack))));
        assertTrue(decode("bad").isEmpty());
        prices.valuation(Valuation.NPC);
        assertEquals(27, rates.quote(stack).net().orElseThrow());
        prices.bazaar("B", 500, 200);
        assertTrue(rates.quote(new Product("Other", "B", 1, 10, 0, List.of(), true)).value().isEmpty());
    }

    @Test
    void rankingAndAffordability() {
        var loss = product("Loss", "100 Chocolate", "200 Coins");
        assertTrue(rates.quote(loss).net().orElseThrow() < 0);
        assertTrue(rates.rank(List.of(loss)).best().isEmpty());
        var ranking = rates.rank(List.of(loss, product("Z", "100 Chocolate"), product("B", "100 Chocolate")));
        var best = ranking.best().orElseThrow();
        assertEquals("B", best.product().name());
        var wallet = new ChocolateWallet.Estimate(250, OptionalDouble.empty(), Duration.ZERO, false);
        assertEquals(2, best.buys(wallet));
        assertEquals(246.875, ranking.worth(Optional.of(wallet)).orElseThrow(), 0.00001);
        assertEquals("50 short", best.affordability(new ChocolateWallet.Estimate(50, OptionalDouble.empty(), Duration.ZERO, false)));
        assertEquals("in 25s", best.affordability(new ChocolateWallet.Estimate(50, OptionalDouble.of(2), Duration.ZERO, false)));
    }
}
