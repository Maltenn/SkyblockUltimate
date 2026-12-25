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
    /** Nothing on SkyBlock sells for ten trillion coins; a number above it is damage, and would drown every total. */
    static final double MOST_COINS = 1e13;
    /** Before SkyBlock there was no Bazaar: an older stamp is not one. */
    private static final long SKYBLOCK_OPENED = 1_560_000_000_000L;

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

    /** @param updated when Hypixel last rebuilt it ({@code lastUpdated}), empty if it does not say */
    record BazaarTable(Map<String, double[]> prices, Map<String, PackedBook> books, Optional<Instant> updated) {
        static final BazaarTable EMPTY = new BazaarTable(Map.of(), Map.of(), Optional.empty());
    }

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
                buy = coins(status.get("buyPrice"));
            }
            double sell = first(product, "sell_summary");
            if (sell <= 0) {
                sell = coins(status.get("sellPrice"));
            }
            if (buy > 0 || sell > 0) {
                prices.put(id, new double[] {buy, sell});
            }
        });
        if (root.has("success") && !root.get("success").toString().equals("true")) {
            throw new DataFormatException("bazaar answered success=false");
        }
        if (!root.has("products") || !root.get("products").isJsonObject()) {
            throw new DataFormatException("bazaar has no products");
        }
        if (prices.isEmpty()) {
            throw new DataFormatException("bazaar has no prices");
        }
        double updated = number(root, "lastUpdated");
        return new BazaarTable(Map.copyOf(prices), Map.copyOf(books),
                updated > SKYBLOCK_OPENED ? Optional.of(Instant.ofEpochMilli((long) updated)) : Optional.empty());
    }

    /**
     * Lowest BIN prices: one JSON object from price key to coins, the common community format
     * ({@code {"HYPERION": 1.2E9, "ENDER_DRAGON;4": 6.5E8}}). An optional {@code prices} wrapper
     * object is unwrapped, so a file may also carry {@code updated} and other fields beside it.
     *
     * @throws DataFormatException also when no usable price is left: an empty list is a fault, never the market
     */
    public static Map<String, Double> lowestBin(byte[] json) throws DataFormatException {
        JsonObject root = object(json, "lowest BIN");
        if (root.has("prices") || root.has("updated")) {
            if (!(root.get("prices") instanceof JsonObject inside)) {
                throw new DataFormatException("lowest BIN: prices missing");
            }
            root = inside;
        }
        Map<String, Double> prices = new HashMap<>();
        for (Entry<String, JsonElement> entry : root.entrySet()) {
            double coins = coins(entry.getValue());
            if (coins > 0) {
                prices.put(key(entry.getKey()), coins);
            }
        }
        if (prices.isEmpty()) {
            throw new DataFormatException("lowest BIN has no prices");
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
            double count = number(listings.getAsJsonObject(), key);
            if (count >= 1 && count <= Integer.MAX_VALUE) {
                out.put(key, new CleanBin(coins, (int) count));
            }
        });
        return Map.copyOf(out);
    }

    /**
     * The data repository's {@code averages.json}: per price key the 1-day and 3-day median lowest
     * BIN as {@code [day, threeDays]}, {@code NaN} where one is missing. Both lists may be empty: after a
     * long break of the job there is nothing to average.
     */
    public static Map<String, double[]> averages(byte[] json) throws DataFormatException {
        JsonObject root = object(json, "BIN averages");
        Map<String, double[]> out = new HashMap<>();
        String[] spans = {"day", "three_days"};
        if (!(root.get(spans[0]) instanceof JsonObject) && !(root.get(spans[1]) instanceof JsonObject)) {
            throw new DataFormatException("BIN averages: day and three_days missing");
        }
        for (int i = 0; i < spans.length; i++) {
            if (!root.has(spans[i]) || !root.get(spans[i]).isJsonObject()) {
                continue;
            }
            for (Entry<String, JsonElement> entry : root.getAsJsonObject(spans[i]).entrySet()) {
                double coins = coins(entry.getValue());
                if (coins > 0) {
                    double[] pair = out.computeIfAbsent(key(entry.getKey()),
                            k -> new double[] {Double.NaN, Double.NaN});
                    pair[i] = coins;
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
        return top.isJsonObject() ? coins(top.getAsJsonObject().get("pricePerUnit")) : 0;
    }

    /** A price that can be one, else 0. */
    static double coins(JsonElement value) {
        double coins = number(value);
        return coins > 0 && coins <= MOST_COINS ? coins : 0;
    }

    static double number(JsonObject object, String key) {
        return number(object.get(key));
    }

    private static double number(JsonElement value) {
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) return 0;
        double n = value.getAsDouble();
        return Double.isFinite(n) ? n : 0;
    }
}
