package io.github.maltenn.skyblockultimate.core.price;

import com.google.gson.JsonObject;
import io.github.maltenn.skyblockultimate.api.price.BazaarBook;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A price per level, and its quantity and order count in one number: a book of the whole Bazaar is the largest table
 * the prices keep. Only materialize the product being viewed.
 */
record PackedBook(double[] prices, long[] amounts, int split, long sells, long buys) {
    private static final int LEVELS = 30;
    /** An order count of up to a million, below a quantity of up to eight trillion. */
    private static final int ORDER_BITS = 20;

    static PackedBook read(JsonObject product, JsonObject status) {
        double[] prices = new double[2 * LEVELS];
        long[] amounts = new long[2 * LEVELS];
        int split = levels(product, "sell_summary", prices, amounts, 0, true);
        int end = levels(product, "buy_summary", prices, amounts, split, false);
        long sells = count(status, "sellMovingWeek");
        long buys = count(status, "buyMovingWeek");
        if (end == 0 && sells == 0 && buys == 0) return null;
        return new PackedBook(Arrays.copyOf(prices, end), Arrays.copyOf(amounts, end), split, sells, buys);
    }

    private static long count(JsonObject object, String key) {
        double value = PriceTables.number(object, key);
        return value > 0 && value <= (1L << 53) && value == Math.rint(value) ? (long) value : 0;
    }

    private static int levels(JsonObject product, String key, double[] prices, long[] amounts, int start, boolean bids) {
        var summary = product.get(key);
        if (summary == null || !summary.isJsonArray()) return start;
        int end = start;
        for (var entry : summary.getAsJsonArray()) {
            if (!entry.isJsonObject()) continue;
            var level = entry.getAsJsonObject();
            double price = PriceTables.coins(level.get("pricePerUnit"));
            long amount = count(level, "amount");
            long orders = count(level, "orders");
            // More than a million orders or 8 trillion items at one price is no real level.
            if (price <= 0 || amount == 0 || orders == 0 || orders >= 1L << ORDER_BITS
                    || amount >= 1L << 63 - ORDER_BITS) continue;
            int at = end;
            while (at > start && (bids ? prices[at - 1] < price : prices[at - 1] > price)) {
                prices[at] = prices[at - 1];
                amounts[at] = amounts[at - 1];
                at--;
            }
            prices[at] = price;
            amounts[at] = amount << ORDER_BITS | orders;
            end++;
            if (end - start == LEVELS) break;
        }
        return end;
    }

    BazaarBook unpack(Instant fetched) {
        return new BazaarBook(side(0, split), side(split, prices.length), sells, buys, fetched);
    }

    private List<BazaarBook.Level> side(int start, int end) {
        var levels = new ArrayList<BazaarBook.Level>(end - start);
        for (int i = start; i < end; i++)
            levels.add(new BazaarBook.Level(prices[i], amounts[i] >> ORDER_BITS,
                    (int) (amounts[i] & (1L << ORDER_BITS) - 1)));
        return levels;
    }
}
