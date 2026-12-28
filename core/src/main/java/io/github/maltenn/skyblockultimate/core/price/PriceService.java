package io.github.maltenn.skyblockultimate.core.price;

import io.github.maltenn.skyblockultimate.api.item.PetInfo;
import io.github.maltenn.skyblockultimate.api.item.ProductNames;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.BazaarBook;
import io.github.maltenn.skyblockultimate.api.price.PricePoint;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.core.data.DataFetcher;
import io.github.maltenn.skyblockultimate.core.item.ItemCatalog;
import java.net.URI;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The {@link Prices} service. Bazaar prices come from Hypixel's keyless Bazaar endpoint every five
 * minutes, NPC prices from the item list ({@link ItemCatalog}), lowest BIN from a configurable
 * file in the common community format (docs/prices.md says which source the mod uses). Every
 * download runs on the background executor and only while the player is on SkyBlock; reads are
 * lookups in immutable tables.
 */
public final class PriceService implements Prices {
    private ItemCatalog namedCatalog;
    private boolean namedMarket;
    private long nameRevision;

    /** Also a new one once the Bazaar is known, which decides between two items of one name. */
    @Override public long catalogVersion() {
        var current = catalog.get();
        boolean market = !bazaar.table().prices().isEmpty();
        if (namedCatalog != current || namedMarket != market) {
            namedCatalog = current;
            namedMarket = market;
            nameRevision++;
        }
        return nameRevision;
    }

    public static final URI BAZAAR = URI.create("https://api.hypixel.net/v2/skyblock/bazaar");
    public static final Set<String> HYPIXEL_HOSTS = Set.of("api.hypixel.net");
    public static final Duration BAZAAR_INTERVAL = Duration.ofMinutes(5);
    public static final Duration LOWEST_BIN_INTERVAL = Duration.ofMinutes(10);
    public static final Duration AVERAGES_INTERVAL = Duration.ofMinutes(30);
    /** Published next to the lowest BIN file by the data repository's price job. */
    public static final String AVERAGES_FILE = "averages.json";
    /** Beside the lowest BIN file once the data repository publishes it; until then asked for rarely. */
    public static final String CLEAN_BIN_FILE = "clean_bin.json";
    private static final Duration CLEAN_BIN_RETRY = Duration.ofHours(6);
    public static final Duration RETRY_AFTER_FAILURE = Duration.ofMinutes(5);
    private static final int MAX_BYTES = 32 * 1024 * 1024;
    /** Our own files are well below a megabyte; a parsed one takes many times its size in memory. */
    private static final int MAX_BIN_BYTES = 8 * 1024 * 1024;

    private final PriceFeed<PriceTables.BazaarTable> bazaar;
    private final BazaarHistory history;
    private final PriceFeed<Map<String, Double>> lowestBin;
    private final PriceFeed<Map<String, double[]>> averages;
    private final PriceFeed<Map<String, CleanBin>> cleanBin;
    private final Supplier<ItemCatalog> catalog;
    private final Supplier<Valuation> preference;
    private final Consumer<PricesUpdated> events;
    private Valuation last;

    @Override
    public Valuation valuation() {
        return preference.get();
    }

    /**
     * @param hypixel fetcher allowed to reach {@link #HYPIXEL_HOSTS}
     * @param lowestBinSource where lowest BIN prices come from, with a fetcher allowed to reach it;
     *     empty to have no lowest BIN prices
     * @param cacheDir where the last downloads are kept
     * @param events receives one event per refreshed source, on the thread that calls {@link #tick}
     */
    public PriceService(DataFetcher hypixel, Optional<Source> lowestBinSource, Path cacheDir, Executor background,
                        Clock clock, Supplier<ItemCatalog> catalog, Consumer<PricesUpdated> events) {
        this(hypixel, lowestBinSource, cacheDir, background, clock, catalog, events, () -> Valuation.MARKET);
    }

    public PriceService(DataFetcher hypixel, Optional<Source> lowestBinSource, Path cacheDir, Executor background,
                        Clock clock, Supplier<ItemCatalog> catalog, Consumer<PricesUpdated> events,
                        Supplier<Valuation> preference) {
        this.preference = Objects.requireNonNull(preference);
        last = valuation();
        bazaar = new PriceFeed<>("Bazaar", BAZAAR, hypixel, PriceTables::bazaarTable,
                PriceTables.BazaarTable.EMPTY,
                cacheDir.resolve("bazaar.json"), background, clock, BAZAAR_INTERVAL, RETRY_AFTER_FAILURE, MAX_BYTES);
        bazaar.rebuilt(PriceTables.BazaarTable::updated);
        bazaar.guarded(table -> table.prices().size());
        history = new BazaarHistory(cacheDir.resolve("bazaar_history.bin"), clock);
        bazaar.sampling(history::load, (table, when) -> history.sample(table.prices(), table.books(), when));
        lowestBin = lowestBinSource
                .map(source -> new PriceFeed<>("Lowest BIN", source.uri(), source.fetcher(), PriceTables::lowestBin,
                        Map.<String, Double>of(), cacheDir.resolve("lowest_bin.json"), background, clock,
                        LOWEST_BIN_INTERVAL, RETRY_AFTER_FAILURE, MAX_BIN_BYTES))
                .orElse(null);
        if (lowestBin != null) {
            lowestBin.published(PriceTables::published);
            lowestBin.guarded(Map::size);
        }
        averages = lowestBinSource
                .map(source -> new PriceFeed<>("BIN averages", source.uri().resolve(AVERAGES_FILE), source.fetcher(),
                        PriceTables::averages, Map.<String, double[]>of(), cacheDir.resolve(AVERAGES_FILE), background,
                        clock, AVERAGES_INTERVAL, RETRY_AFTER_FAILURE, MAX_BIN_BYTES))
                .orElse(null);
        if (averages != null) {
            averages.published(PriceTables::published);
            averages.guarded(table -> 0);
        }
        cleanBin = lowestBinSource
                .map(source -> new PriceFeed<>("Clean BIN", source.uri().resolve(CLEAN_BIN_FILE), source.fetcher(),
                        PriceTables::cleanBin, Map.<String, CleanBin>of(), cacheDir.resolve(CLEAN_BIN_FILE), background,
                        clock, LOWEST_BIN_INTERVAL, RETRY_AFTER_FAILURE, MAX_BIN_BYTES))
                .orElse(null);
        if (cleanBin != null) {
            cleanBin.published(PriceTables::published);
            cleanBin.guarded(Map::size);
            cleanBin.whenMissing(CLEAN_BIN_RETRY);
        }
        this.catalog = Objects.requireNonNull(catalog);
        this.events = Objects.requireNonNull(events);
    }

    /** A lowest BIN source: the file's address and a fetcher whose allowlist covers it. */
    public record Source(URI uri, DataFetcher fetcher) {
    }

    /** Call every client tick, on the client thread. */
    public void tick(boolean onSkyblock) {
        Valuation current = valuation();
        if (current != last) {
            last = current;
            events.accept(new PricesUpdated(PricesUpdated.Source.VALUATION));
        }
        bazaar.tick(onSkyblock);
        if (bazaar.takeChanged()) {
            events.accept(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        }
        if (lowestBin != null) {
            lowestBin.tick(onSkyblock);
            if (lowestBin.takeChanged()) {
                events.accept(new PricesUpdated(PricesUpdated.Source.LOWEST_BIN));
            }
        }
        if (cleanBin != null) {
            cleanBin.tick(onSkyblock);
            if (cleanBin.takeChanged()) {
                events.accept(new PricesUpdated(PricesUpdated.Source.LOWEST_BIN));
            }
        }
        if (averages != null) {
            averages.tick(onSkyblock);
            if (averages.takeChanged()) {
                events.accept(new PricesUpdated(PricesUpdated.Source.LOWEST_BIN));
            }
        }
    }

    /** Lines for {@code /sbu status}. */
    public List<String> status() {
        List<String> lines = new ArrayList<>();
        lines.add(bazaar.status() + " (" + bazaar.table().prices().size() + " products)");
        lines.add(history.status());
        lines.add(lowestBin == null ? "Lowest BIN: no source set"
                : lowestBin.status() + " (" + lowestBin.table().size() + " items)");
        if (averages != null) {
            lines.add(averages.status() + " (" + averages.table().size() + " items)");
        }
        if (cleanBin != null) {
            lines.add(cleanBin.status() + " (" + cleanBin.table().size() + " items)");
        }
        return lines;
    }

    @Override
    public Optional<BazaarBook> bazaarBook(String id) {
        var snapshot = bazaar.snapshot();
        var book = snapshot.table().books().get(id.toUpperCase(Locale.ROOT));
        return book == null ? Optional.empty() : Optional.of(book.unpack(snapshot.updated()));
    }

    @Override
    public List<PricePoint> bazaarHistory(String id, Duration span) {
        return history.read(id.toUpperCase(Locale.ROOT), span);
    }

    public Set<String> bazaarProducts() {
        return java.util.Collections.unmodifiableSet(bazaar.table().prices().keySet());
    }

    @Override
    public OptionalDouble bazaarBuy(String productId) {
        double[] prices = bazaar.table().prices().get(productId.toUpperCase(Locale.ROOT));
        return prices == null || prices[0] <= 0 ? OptionalDouble.empty() : OptionalDouble.of(prices[0]);
    }

    @Override
    public OptionalDouble bazaarSell(String productId) {
        double[] prices = bazaar.table().prices().get(productId.toUpperCase(Locale.ROOT));
        return prices == null || prices[1] <= 0 ? OptionalDouble.empty() : OptionalDouble.of(prices[1]);
    }

    @Override
    public OptionalDouble lowestBin(String priceKey) {
        if (lowestBin == null) {
            return OptionalDouble.empty();
        }
        Double price = lowestBin.table().get(priceKey.toUpperCase(Locale.ROOT));
        return price == null ? OptionalDouble.empty() : OptionalDouble.of(price);
    }

    @Override
    public Optional<CleanBin> cleanBin(String priceKey) {
        return cleanBin == null ? Optional.empty()
                : Optional.ofNullable(cleanBin.table().get(priceKey.toUpperCase(Locale.ROOT)));
    }

    @Override
    public OptionalDouble averageBin(String priceKey, int days) {
        if (averages == null || (days != 1 && days != 3)) {
            return OptionalDouble.empty();
        }
        double[] pair = averages.table().get(priceKey.toUpperCase(Locale.ROOT));
        double value = pair == null ? Double.NaN : pair[days == 1 ? 0 : 1];
        return Double.isNaN(value) ? OptionalDouble.empty() : OptionalDouble.of(value);
    }

    @Override
    public OptionalDouble npcSell(String skyblockId) {
        return catalog.get().npcSellPrice(skyblockId);
    }

    @Override
    public OptionalDouble motesSell(String skyblockId) {
        return catalog.get().motesSellPrice(skyblockId);
    }

    @Override
    public String priceKey(SkyblockItem item) {
        return key(item);
    }

    /** See {@link Prices#priceKey}. */
    public static String key(SkyblockItem item) {
        if (item.pet().isPresent()) {
            PetInfo pet = item.pet().get();
            return pet.type() + ";" + pet.tier().ordinal();
        }
        String id = item.id().toUpperCase(Locale.ROOT);
        if (id.equals("ENCHANTED_BOOK") && item.enchantments().size() == 1) {
            var entry = item.enchantments().entrySet().iterator().next();
            return "ENCHANTMENT_" + entry.getKey().toUpperCase(Locale.ROOT) + "_" + entry.getValue();
        }
        if ((id.equals("RUNE") || id.equals("UNIQUE_RUNE"))
                && item.attribute("runes").orElse(null) instanceof Map<?, ?> runes && runes.size() == 1) {
            var entry = runes.entrySet().iterator().next();
            return String.valueOf(entry.getKey()).toUpperCase(Locale.ROOT) + "_RUNE;" + level(entry.getValue());
        }
        if (id.equals("POTION") && item.attribute("potion").orElse(null) instanceof String potion) {
            return "POTION_" + potion.toUpperCase(Locale.ROOT) + ";" + item.number("potion_level").map(Number::intValue).orElse(0);
        }
        return id.equals("ATTRIBUTE_SHARD") ? ProductNames.shardItem(item.name()).orElse(id) : id;
    }

    private static int level(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        try {
            return (int) Double.parseDouble(String.valueOf(value));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    @Override
    public OptionalDouble value(SkyblockItem item) {
        String key = key(item);
        OptionalDouble price = bazaarSell(key);
        if (price.isEmpty()) {
            price = lowestBin(exactKey(item));
        }
        if (price.isEmpty()) {
            price = lowestBin(key);
        }
        if (price.isEmpty()) {
            price = npcSell(item.id());
        }
        return price;
    }

    @Override
    public Optional<String> nameForId(String skyblockId) {
        return catalog.get().name(skyblockId);
    }

    @Override
    public Map<String, String> itemNames() {
        return catalog.get().names();
    }

    @Override
    public Optional<String> idForName(String displayName) {
        var ids = catalog.get().idsForName(displayName);
        if (ids.size() > 1) {
            for (String id : ids) {
                if (bazaarBuy(id).isPresent() || bazaarSell(id).isPresent()) return Optional.of(id);
            }
        }
        return ids.stream().findFirst()
                .or(() -> ProductNames.find(displayName, bazaar.table().prices()::containsKey));
    }

    @Override
    public Optional<Refresh> bazaarRefresh() {
        return bazaar.schedule();
    }

    @Override
    public Optional<Instant> bazaarUpdated() {
        return bazaar.updated();
    }

    @Override
    public Optional<Instant> lowestBinUpdated() {
        return lowestBin == null ? Optional.empty() : lowestBin.updated();
    }
}
