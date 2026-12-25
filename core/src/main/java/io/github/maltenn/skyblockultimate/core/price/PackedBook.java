package io.github.maltenn.skyblockultimate.core.price;

import com.google.gson.JsonObject;
import io.github.maltenn.skyblockultimate.api.price.BazaarBook;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Price, quantity and order count triples. Only materialize the product being viewed. */
record PackedBook(double[] data, int split, long sells, long buys) {
    static PackedBook read(JsonObject product, JsonObject status) {
        double[] data = new double[180];
        int split = levels(product, "sell_summary", data, 0, true);
        int end = levels(product, "buy_summary", data, split, false);
        long sells = count(status, "sellMovingWeek");
        long buys = count(status, "buyMovingWeek");
        if (end == 0 && sells == 0 && buys == 0) return null;
        return new PackedBook(Arrays.copyOf(data, end), split, sells, buys);
    }

    private static long count(JsonObject object, String key) {
        double value = PriceTables.number(object, key);
        return value > 0 && value <= (1L << 53) && value == Math.rint(value) ? (long) value : 0;
    }

    private static int levels(JsonObject product, String key, double[] data, int start, boolean bids) {
        var summary = product.get(key);
        if (summary == null || !summary.isJsonArray()) return start;
        int end = start;
        for (var entry : summary.getAsJsonArray()) {
            if (!entry.isJsonObject()) continue;
            var level = entry.getAsJsonObject();
            double price = PriceTables.coins(level.get("pricePerUnit"));
            long amount = count(level, "amount");
            long orders = count(level, "orders");
            if (price <= 0 || amount == 0 || orders == 0 || orders > Integer.MAX_VALUE) continue;
            int at = end;
            while (at > start && (bids ? data[at - 3] < price : data[at - 3] > price)) {
                System.arraycopy(data, at - 3, data, at, 3);
                at -= 3;
            }
            data[at] = price;
            data[at + 1] = amount;
            data[at + 2] = orders;
            end += 3;
            if (end - start == 90) break;
        }
        return end;
    }

    BazaarBook unpack(Instant fetched) {
        return new BazaarBook(side(0, split), side(split, data.length), sells, buys, fetched);
    }

    private List<BazaarBook.Level> side(int start, int end) {
        var levels = new ArrayList<BazaarBook.Level>((end - start) / 3);
        for (int i = start; i < end; i += 3)
            levels.add(new BazaarBook.Level(data[i], (long) data[i + 1], (int) data[i + 2]));
        return levels;
    }
}
