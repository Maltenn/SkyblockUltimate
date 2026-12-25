package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.ProductNames;
import io.github.maltenn.skyblockultimate.api.price.PricePoint;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** The player's price alerts as one line of text: {@code BOOSTER_COOKIE<9000000,HYPERION>900000000}. */
final class AlertList {
    static final int LIMIT = 30;
    /** A price must leave its target by this share before the alert can speak again. */
    static final double BACK = 0.02;
    private static final Pattern ENTRY = Pattern.compile("(?<id>[^<>,]{1,80})(?<side>[<>])(?<coins>[0-9]{1,14}(?:[.][0-9]{1,2})?)");
    private static final Pattern AMOUNT = Pattern.compile("(?<n>[0-9][0-9,]{0,18}(?:[.][0-9]{1,9})?)(?<unit>[kmb]?)");
    private static final Pattern TYPED = Pattern.compile("(?i)(?:(?<item>.+?)\\s+)??(?<side>below|under|above|over|<|>)\\s*(?<coins>\\S+)");

    /** @param below speak when the price is at or under the target, else at or over it */
    record Alert(String id, boolean below, double target) {
        String key() { return id + (below ? "<" : ">"); }

        boolean met(double price) { return below ? price <= target : price >= target; }

        /** Far enough on the other side to count as gone. */
        boolean left(double price) { return below ? price > target * (1 + BACK) : price < target * (1 - BACK); }

        String words() { return (below ? "below " : "above ") + Format.coins(target); }
    }

    /** @param item what was typed before the side, empty for the product of the open page */
    record Typed(String item, boolean below, double target) {}

    private AlertList() {}

    /** One alert per item and side; what makes no sense is left out. */
    static List<Alert> parse(String text) {
        var found = new LinkedHashMap<String, Alert>();
        for (String part : text.split(",")) {
            var match = ENTRY.matcher(part.strip());
            if (!match.matches() || found.size() >= LIMIT) continue;
            double target = Double.parseDouble(match.group("coins"));
            if (!(target > 0)) continue;
            var alert = new Alert(match.group("id").strip(), match.group("side").equals("<"), target);
            found.put(alert.key(), alert);
        }
        return List.copyOf(found.values());
    }

    static String save(List<Alert> alerts) {
        return alerts.stream().map(alert -> alert.key() + BigDecimal.valueOf(Math.round(alert.target() * 100), 2)
                .stripTrailingZeros().toPlainString()).collect(Collectors.joining(","));
    }

    /** The list with this alert in it, in place of one for the same item and side. */
    static List<Alert> with(List<Alert> alerts, Alert added) {
        var next = new ArrayList<>(alerts);
        next.removeIf(alert -> alert.key().equals(added.key()));
        if (next.size() >= LIMIT) throw new IllegalArgumentException("At most " + LIMIT + " alerts. Remove one with /sbu alert remove");
        next.add(added);
        return next;
    }

    /** {@code 9000000}, {@code 9,000,000}, {@code 9m} or {@code 0.7}. */
    static double coins(String text) {
        var match = AMOUNT.matcher(text.strip().toLowerCase(Locale.ROOT));
        if (match.matches()) {
            int zeros = switch (match.group("unit")) {
                case "k" -> 3;
                case "m" -> 6;
                case "b" -> 9;
                default -> 0;
            };
            double value = new BigDecimal(match.group("n").replace(",", "")).movePointRight(zeros).doubleValue();
            if (value >= 0.01 && value <= 1e13) return value;
        }
        throw new IllegalArgumentException("Type a price such as 9m or 12,500, for example /sbu alert booster cookie below 9m");
    }

    /** {@code booster cookie below 9m}, or {@code below 9m} for the product of the open page. */
    static Typed typed(String input) {
        var match = TYPED.matcher(input.strip());
        if (!match.matches()) {
            throw new IllegalArgumentException("Say the item, below or above, and a price: /sbu alert booster cookie below 9m");
        }
        String side = match.group("side").toLowerCase(Locale.ROOT);
        return new Typed(match.group("item") == null ? "" : match.group("item").strip(),
                side.equals("below") || side.equals("under") || side.equals("<"), coins(match.group("coins")));
    }

    /** The id of what was typed: a name, an id, a book or shard, or the only item whose name holds every word. */
    static String item(String typed, Prices prices) {
        String text = typed.strip();
        if (text.isEmpty()) throw new IllegalArgumentException("Say which item: /sbu alert booster cookie below 9m");
        var exact = prices.idForName(text);
        if (exact.isPresent()) return exact.get();
        String upper = text.toUpperCase(Locale.ROOT).replace(' ', '_');
        if (price(upper, true, prices).isPresent() || prices.nameForId(upper).isPresent()) return upper;
        var product = ProductNames.find(text, id -> prices.bazaarBuy(id).isPresent());
        if (product.isPresent() && prices.bazaarBuy(product.get()).isPresent()) return product.get();
        String[] words = text.toLowerCase(Locale.ROOT).split("\\s+");
        var fits = new ArrayList<Map.Entry<String, String>>();
        for (var entry : prices.itemNames().entrySet()) {
            String name = entry.getValue().toLowerCase(Locale.ROOT);
            boolean all = true;
            for (String word : words) all &= name.contains(word);
            if (all) fits.add(entry);
        }
        if (fits.size() == 1) return fits.getFirst().getKey();
        if (fits.isEmpty()) throw new IllegalArgumentException("No item called \"" + text + "\". Type its name as the game writes it");
        throw new IllegalArgumentException("Several items fit: " + fits.stream().map(Map.Entry::getValue).sorted().limit(4)
                .collect(Collectors.joining(", ")) + (fits.size() > 4 ? " and " + (fits.size() - 4) + " more" : ""));
    }

    static String name(String id, Prices prices) {
        return prices.nameForId(id).map(ProductNames::withoutIcon).orElseGet(() -> {
            if (id.startsWith("SHARD_") && id.length() > 6) return ProductNames.shardName(id);
            int end = id.lastIndexOf('_');
            if (!id.startsWith("ENCHANTMENT_") || end <= 12 || !id.substring(end + 1).matches("[0-9]{1,2}")) return id;
            return ProductNames.enchantmentName(id.substring(12, end)) + " " + Format.roman(Integer.parseInt(id.substring(end + 1)));
        });
    }

    /**
     * The price an alert watches. On the Bazaar "below" is about buying, so it is what one costs at once, and "above"
     * is about selling, so it is what one gives at once. Everything else has its lowest BIN.
     */
    static OptionalDouble price(String id, boolean below, Prices prices) {
        var bazaar = below ? prices.bazaarBuy(id) : prices.bazaarSell(id);
        if (bazaar.isPresent() || prices.bazaarBuy(id).isPresent() || prices.bazaarSell(id).isPresent()) return bazaar;
        return prices.lowestBin(id);
    }

    /** The lowest and highest of the last week from our own samples of the Bazaar, when there are enough of them. */
    static Optional<String> week(String id, boolean below, Prices prices) {
        double low = Double.MAX_VALUE;
        double high = 0;
        int count = 0;
        for (PricePoint point : prices.bazaarHistory(id, Duration.ofDays(7))) {
            double value = below ? point.buy() : point.sell();
            if (!(value > 0)) continue;
            low = Math.min(low, value);
            high = Math.max(high, value);
            count++;
        }
        return count < 12 ? Optional.empty() : Optional.of("week " + Format.coins(low) + " to " + Format.coins(high));
    }
}
