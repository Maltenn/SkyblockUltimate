package io.github.maltenn.skyblockultimate.testkit;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.core.price.PriceService;
import io.github.maltenn.skyblockultimate.api.price.BazaarBook;
import io.github.maltenn.skyblockultimate.api.price.PricePoint;
import io.github.maltenn.skyblockultimate.api.item.ProductNames;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

/** {@link Prices} with prices set by the test, keyed the same way as the real service. */
public final class FixedPrices implements Prices {
    private Valuation valuation = Valuation.MARKET;

    public FixedPrices valuation(Valuation next) {
        valuation = next;
        return this;
    }

    @Override
    public Valuation valuation() {
        return valuation;
    }

    private final Map<String, double[]> bazaar = new HashMap<>();
    private final Map<String, Double> lowestBin = new HashMap<>();
    private final Map<String, Double> npc = new HashMap<>();
    private final Map<String, Double> motes = new HashMap<>();
    private final Map<String, double[]> averages = new HashMap<>();
    private final Map<String, CleanBin> cleanBin = new HashMap<>();
    private final Map<String, String> names = new HashMap<>();

    public FixedPrices bazaar(String product, double buy, double sell) {
        bazaar.put(product.toUpperCase(Locale.ROOT), new double[] {buy, sell});
        return this;
    }

    public FixedPrices lowestBin(String key, double price) {
        lowestBin.put(key.toUpperCase(Locale.ROOT), price);
        return this;
    }

    /** The 1-day and 3-day median lowest BIN of a price key. */
    public FixedPrices averageBin(String key, double day, double threeDays) {
        averages.put(key, new double[] {day, threeDays});
        return this;
    }

    @Override
    public OptionalDouble averageBin(String priceKey, int days) {
        double[] pair = averages.get(priceKey);
        return pair == null || (days != 1 && days != 3) ? OptionalDouble.empty() : OptionalDouble.of(pair[days == 1 ? 0 : 1]);
    }

    /** The lowest BIN of a copy without upgrades, and how many of those are listed. */
    public FixedPrices cleanBin(String key, double price, int listings) {
        cleanBin.put(key.toUpperCase(Locale.ROOT), new CleanBin(price, listings));
        return this;
    }

    @Override
    public Optional<CleanBin> cleanBin(String priceKey) {
        return Optional.ofNullable(cleanBin.get(priceKey.toUpperCase(Locale.ROOT)));
    }

    private final Map<String, String> displayNames = new HashMap<>();
    private long catalogVersion;

    @Override public long catalogVersion() { return catalogVersion; }

    @Override public Optional<String> nameForId(String id) {
        return Optional.ofNullable(displayNames.get(id));
    }

    public FixedPrices name(String id, String displayName) {
        displayNames.put(id, displayName);
        catalogVersion++;
        names.put(ProductNames.withoutIcon(displayName).toLowerCase(Locale.ROOT), id);
        return this;
    }

    @Override
    public Map<String, String> itemNames() {
        return Map.copyOf(displayNames);
    }

    @Override
    public Optional<String> idForName(String displayName) {
        return Optional.ofNullable(names.get(ProductNames.withoutIcon(displayName.strip()).toLowerCase(Locale.ROOT)))
                .or(() -> ProductNames.find(displayName, bazaar::containsKey));
    }

    public FixedPrices npc(String id, double price) {
        npc.put(id.toUpperCase(Locale.ROOT), price);
        return this;
    }

    public FixedPrices motes(String id, double price) {
        motes.put(id.toUpperCase(Locale.ROOT), price);
        return this;
    }

    @Override
    public OptionalDouble bazaarBuy(String productId) {
        double[] prices = bazaar.get(productId.toUpperCase(Locale.ROOT));
        return prices == null ? OptionalDouble.empty() : OptionalDouble.of(prices[0]);
    }

    @Override
    public OptionalDouble bazaarSell(String productId) {
        double[] prices = bazaar.get(productId.toUpperCase(Locale.ROOT));
        return prices == null ? OptionalDouble.empty() : OptionalDouble.of(prices[1]);
    }

    @Override
    public OptionalDouble lowestBin(String priceKey) {
        Double price = lowestBin.get(priceKey.toUpperCase(Locale.ROOT));
        return price == null ? OptionalDouble.empty() : OptionalDouble.of(price);
    }

    @Override
    public OptionalDouble npcSell(String skyblockId) {
        Double price = npc.get(skyblockId.toUpperCase(Locale.ROOT));
        return price == null ? OptionalDouble.empty() : OptionalDouble.of(price);
    }

    @Override
    public OptionalDouble motesSell(String skyblockId) {
        Double price = motes.get(skyblockId.toUpperCase(Locale.ROOT));
        return price == null ? OptionalDouble.empty() : OptionalDouble.of(price);
    }

    @Override
    public String priceKey(SkyblockItem item) {
        return PriceService.key(item);
    }

    @Override
    public OptionalDouble value(SkyblockItem item) {
        String key = priceKey(item);
        OptionalDouble price = bazaarSell(key);
        if (price.isEmpty()) {
            price = lowestBin(exactKey(item));
        }
        if (price.isEmpty()) {
            price = lowestBin(key);
        }
        return price.isPresent() ? price : npcSell(item.id());
    }

    private Instant updated;
    private Refresh refresh;

    public FixedPrices bazaarUpdated(Instant when) {
        updated = when;
        return this;
    }

    public FixedPrices bazaarRefresh(Refresh state) {
        refresh = state;
        return this;
    }

    @Override
    public Optional<Refresh> bazaarRefresh() {
        return Optional.ofNullable(refresh);
    }

    @Override
    public Optional<Instant> bazaarUpdated() {
        return Optional.ofNullable(updated);
    }

    @Override
    public Optional<Instant> lowestBinUpdated() {
        return Optional.ofNullable(binUpdated);
    }

    private Instant binUpdated;

    /** When the lowest BIN prices were made. */
    public FixedPrices binUpdated(Instant when) {
        binUpdated = when;
        return this;
    }

    private final Map<String, BazaarBook> books = new HashMap<>();
    private final Map<String, Map<Duration, List<PricePoint>>> history = new HashMap<>();

    public FixedPrices bazaarBook(String id, BazaarBook book) {
        books.put(id.toUpperCase(Locale.ROOT), book);
        return this;
    }

    @Override
    public Optional<BazaarBook> bazaarBook(String id) {
        return Optional.ofNullable(books.get(id.toUpperCase(Locale.ROOT)));
    }

    public FixedPrices bazaarHistory(String id, Duration span, List<PricePoint> points) {
        history.computeIfAbsent(id.toUpperCase(Locale.ROOT), ignored -> new HashMap<>()).put(span, List.copyOf(points));
        return this;
    }

    @Override
    public List<PricePoint> bazaarHistory(String id, Duration span) {
        return history.getOrDefault(id.toUpperCase(Locale.ROOT), Map.of()).getOrDefault(span, List.of());
    }
}
