package io.github.maltenn.skyblockultimate.core.price;

import io.github.maltenn.skyblockultimate.api.price.Prices.CleanBin;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.core.data.DataFormatException;
import io.github.maltenn.skyblockultimate.core.data.JsonRows;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Optional;

/** Parsers for the price files: immutable maps from key to coins, any thread may read them. */
public final class PriceTables {
    private PriceTables() {
    }

    /**
     * Bazaar prices from Hypixel's keyless {@code /v2/skyblock/bazaar}: for each product, the
     * best current order. {@code buy_summary} lists sell offers (lowest first: the instant-buy
     * price) and {@code sell_summary} buy orders (highest first: the instant-sell price), each entry
     * with {@code pricePerUnit}. Where a list is missing or empty, {@code quick_status.buyPrice} and
     * {@code sellPrice} (averages over the top orders) stand in.
     *
     * @return product id to {@code {buy, sell}}; a zero price (no orders) is left out
     */
    public static Map<String, double[]> bazaar(byte[] json) throws DataFormatException {
        return bazaarTable(json).prices();
    }

    record BazaarTable(Map<String, double[]> prices, Map<String, PackedBook> books) {}

    static BazaarTable bazaarTable(byte[] json) throws DataFormatException {
        Map<String, PackedBook> books = new HashMap<>();
        Map<String, double[]> prices = new HashMap<>();
        JsonObject root = JsonRows.read(json, "bazaar", "products", (name, value) -> {
            if (name == null || !value.isJsonObject()) {
                return;
            }
            JsonObject product = value.getAsJsonObject();
            JsonElement quick = product.get("quick_status");
            JsonObject status = quick != null && quick.isJsonObject() ? quick.getAsJsonObject() : new JsonObject();
            String id = key(name);
            PackedBook book = PackedBook.read(product, status);
            if (book != null) books.put(id, book);
            double buy = first(product, "buy_summary");
            if (buy <= 0) {
                buy = number(status, "buyPrice");
            }
            double sell = first(product, "sell_summary");
            if (sell <= 0) {
                sell = number(status, "sellPrice");
            }
            if (buy > 0 || sell > 0) {
                prices.put(id, new double[] {buy, sell});
            }
        });
        if (root.has("success") && !root.get("success").getAsBoolean()) {
            throw new DataFormatException("bazaar answered success=false");
        }
        if (!root.has("products") || !root.get("products").isJsonObject()) {
            throw new DataFormatException("bazaar has no products");
        }
        return new BazaarTable(Map.copyOf(prices), Map.copyOf(books));
    }

    /**
     * Lowest BIN prices: one JSON object from price key to coins, the common community format
     * ({@code {"HYPERION": 1.2E9, "ENDER_DRAGON;4": 6.5E8}}). An optional {@code prices} wrapper
     * object is unwrapped, so a file may also carry {@code updated} and other fields beside it.
     */
    public static Map<String, Double> lowestBin(byte[] json) throws DataFormatException {
        JsonObject root = object(json, "lowest BIN");
        if (root.has("prices") && root.get("prices").isJsonObject()) {
            root = root.getAsJsonObject("prices");
        }
        Map<String, Double> prices = new HashMap<>();
        for (Entry<String, JsonElement> entry : root.entrySet()) {
            JsonElement value = entry.getValue();
            if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber() && value.getAsDouble() > 0) {
                prices.put(key(entry.getKey()), value.getAsDouble());
            }
        }
        return Map.copyOf(prices);
    }

    /** When the price job made this file: its {@code updated} field in epoch milliseconds, if it has one. */
    static Optional<Instant> published(byte[] json) {
        try {
            JsonElement updated = object(json, "prices").get("updated");
            return updated != null && updated.isJsonPrimitive() && updated.getAsJsonPrimitive().isNumber()
                    && updated.getAsLong() > 0 ? Optional.of(Instant.ofEpochMilli(updated.getAsLong())) : Optional.empty();
        } catch (DataFormatException | NumberFormatException e) {
            return Optional.empty();
        }
    }

    /**
     * The data repository's {@code clean_bin.json}: per id the lowest BIN of a copy without upgrades
     * ({@code prices}) and how many of those are listed ({@code listings}).
     */
    public static Map<String, CleanBin> cleanBin(byte[] json) throws DataFormatException {
        JsonObject root = object(json, "clean BIN");
        JsonElement listings = root.get("listings");
        if (!root.has("prices") || listings == null || !listings.isJsonObject()) {
            throw new DataFormatException("clean BIN: prices or listings missing");
        }
        Map<String, CleanBin> out = new HashMap<>();
        lowestBin(json).forEach((key, coins) -> {
            JsonElement count = listings.getAsJsonObject().get(key);
            if (count != null && count.isJsonPrimitive() && count.getAsJsonPrimitive().isNumber() && count.getAsInt() > 0) {
                out.put(key, new CleanBin(coins, count.getAsInt()));
            }
        });
        return Map.copyOf(out);
    }

    /**
     * The data repository's {@code averages.json}: per price key the 1-day and 3-day median lowest
     * BIN as {@code [day, threeDays]}, {@code NaN} where one is missing.
     */
    public static Map<String, double[]> averages(byte[] json) throws DataFormatException {
        JsonObject root = object(json, "BIN averages");
        Map<String, double[]> out = new HashMap<>();
        String[] spans = {"day", "three_days"};
        for (int i = 0; i < spans.length; i++) {
            if (!root.has(spans[i]) || !root.get(spans[i]).isJsonObject()) {
                continue;
            }
            for (Entry<String, JsonElement> entry : root.getAsJsonObject(spans[i]).entrySet()) {
                JsonElement value = entry.getValue();
                if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber() && value.getAsDouble() > 0) {
                    double[] pair = out.computeIfAbsent(key(entry.getKey()),
                            k -> new double[] {Double.NaN, Double.NaN});
                    pair[i] = value.getAsDouble();
                }
            }
        }
        return Map.copyOf(out);
    }

    /** Interned: every price table, the Bazaar history, the recipes and the item list name the same items. */
    static String key(String name) {
        return name.toUpperCase(Locale.ROOT).intern();
    }

    private static JsonObject object(byte[] json, String what) throws DataFormatException {
        try {
            JsonElement element = JsonParser.parseString(new String(json, StandardCharsets.UTF_8));
            if (!element.isJsonObject()) {
                throw new DataFormatException(what + " is not a JSON object");
            }
            return element.getAsJsonObject();
        } catch (JsonParseException | IllegalStateException e) {
            throw new DataFormatException(what + " is not valid JSON", e);
        }
    }

    /** {@code pricePerUnit} of a summary's first entry, or 0. */
    private static double first(JsonObject product, String summary) {
        JsonElement list = product.get(summary);
        if (list == null || !list.isJsonArray() || list.getAsJsonArray().isEmpty()) {
            return 0;
        }
        JsonElement top = list.getAsJsonArray().get(0);
        return top.isJsonObject() ? number(top.getAsJsonObject(), "pricePerUnit") : 0;
    }

    static double number(JsonObject object, String key) {
        JsonElement value = object.get(key);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) return 0;
        double n = value.getAsDouble();
        return Double.isFinite(n) ? n : 0;
    }
}
