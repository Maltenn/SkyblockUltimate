package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.price.*;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

final class KeyBook {
    enum Source { UNKNOWN, SAVED, TAB, SHOP }
    record Stock(long amount, boolean sacksUnknown, boolean approximate) {
        /** "8", "~8" when the sacks were rounded, "8+" while they were not read. */
        String mark() { return (approximate ? "~" : "") + amount + (sacksUnknown ? "+" : ""); }
    }
    record Plan(KeyTier tier, KeyFaction faction, long held, KeyShop.Offer offer, Stock material, Stock stars,
                Long missingCoins, long missingMaterial, long missingStars, long affordable,
                Long repShort, Double buyCost, Double keyCost) {
        /** Whether a purse of {@code coins} leaves this plan as it is. */
        boolean sameWith(long coins) {
            return sameCount(coins) && missingCoins == Math.max(0, offer.coins() - coins);
        }
        /** Whether it would still buy as many keys. */
        boolean sameCount(long coins) {
            return missingCoins != null && affordable == affordable(coins, offer, material, stars);
        }
        private static long affordable(long coins, KeyShop.Offer offer, Stock material, Stock stars) {
            return Math.min(coins / offer.coins(),
                    Math.min(material.amount / offer.material(), stars.amount / offer.stars()));
        }
        boolean eligible() { return repShort == null ? tier == KeyTier.BASIC : repShort == 0; }
        String missing() {
            var parts = new ArrayList<String>();
            if (faction == null) parts.add("Faction unknown");
            else if (missingMaterial > 0) parts.add(shortage(missingMaterial, material) + faction.material);
            if (missingStars > 0) parts.add(shortage(missingStars, stars) + KeyTier.STAR_NAME);
            if (missingCoins == null) parts.add("Purse unknown");
            else if (missingCoins > 0) parts.add(KeyCard.compact(missingCoins) + " coins");
            return String.join(", ", parts);
        }
        private static String shortage(long count, Stock stock) {
            return (stock.sacksUnknown ? "up to " : stock.approximate ? "~" : "") + SlayerTracker.grouped(count) + " ";
        }
    }

    /** The items a plan counts. */
    static final Set<String> STOCK = Stream.of(Arrays.stream(KeyTier.values()).map(tier -> tier.id),
            Arrays.stream(KeyFaction.values()).map(faction -> faction.id), Stream.of(KeyTier.STAR))
            .flatMap(ids -> ids).collect(Collectors.toUnmodifiableSet());

    /** What the wiki says, until the shop was open: by title (5% less with each), then by tier. */
    private static final KeyShop.Offer[][] USUAL = Arrays.stream(KeyTier.values())
            .map(title -> Arrays.stream(KeyTier.values()).map(tier -> new KeyShop.Offer(
                    tier.coins * paid(title.ordinal()) / 100, tier.material, tier.stars, false))
                    .toArray(KeyShop.Offer[]::new)).toArray(KeyShop.Offer[][]::new);

    private final Map<KeyFaction, Long> reps = new EnumMap<>(KeyFaction.class);
    private final Map<KeyFaction, Map<KeyTier, KeyShop.Offer>> shops = new EnumMap<>(KeyFaction.class);
    private KeyFaction saved, tab, shop;
    KeyTier lastRun;

    Source source() {
        if (shop != null) return Source.SHOP;
        if (tab != null) return Source.TAB;
        return saved == null ? Source.UNKNOWN : Source.SAVED;
    }

    KeyFaction faction() { return shop != null ? shop : tab != null ? tab : saved; }
    Long reputation() { return reps.get(faction()); }

    void widget(KeyFaction faction, Long count) {
        tab = faction;
        if (count != null) {
            Long old = reps.put(faction, count);
            if (old != null) reprice(faction, title(old), title(count));
        }
        if (shop == null && tab != null) saved = tab;
    }

    Map<KeyTier, Long> learn(KeyShop.Reading reading) {
        var changes = new EnumMap<KeyTier, Long>(KeyTier.class);
        shop = reading == null ? null : reading.faction();
        if (shop == null) return changes;
        saved = shop;
        var offers = shops.computeIfAbsent(shop, ignored -> new EnumMap<>(KeyTier.class));
        reading.offers().forEach((tier, offer) -> {
            if (!offer.readable()) return;
            var old = offers.get(tier);
            var next = offer.materialsRead() ? offer : new KeyShop.Offer(offer.coins(),
                    old == null ? tier.material : old.material(), old == null ? tier.stars : old.stars(),
                    old != null && old.materialsRead());
            offers.put(tier, next);
            if (old == null || old.coins() != next.coins()) changes.put(tier, old == null ? -1L : old.coins());
        });
        return changes;
    }

    /** Titles come at the reputation that also opens the next tier: Friendly 1, Trusted 2, Honored 3, Hero 4. */
    private static int title(Long reputation) {
        int title = 0;
        if (reputation != null) for (var tier : KeyTier.values()) if (reputation >= tier.gate) title = tier.ordinal();
        return title;
    }

    /** Percent of the list price. Source: docs/game/guides/crimson-isle.md, Reputation titles. */
    private static int paid(int title) { return 100 - 5 * title; }

    /** A price read before a new title is not what the Emissary asks now. */
    private void reprice(KeyFaction faction, int from, int to) {
        var offers = shops.get(faction);
        if (from == to || offers == null) return;
        for (var entries = offers.entrySet().iterator(); entries.hasNext();) {
            var entry = entries.next();
            var offer = entry.getValue();
            long list = entry.getKey().coins;
            // The shop may have been open with the new title before the tab list said so: its discount is in already.
            if (offer.coins() == list * paid(to) / 100) continue;
            if (offer.coins() == list * paid(from) / 100) {
                entry.setValue(new KeyShop.Offer(list * paid(to) / 100, offer.material(), offer.stars(), offer.materialsRead()));
            } else {
                // Nothing says which title this price had: the usual one stands in until the shop is open again.
                entries.remove();
            }
        }
    }

    /** What is missing to buy the key: only the reputation with the Emissary's own faction counts. */
    private Long gate(KeyTier tier) {
        Long reputation = reputation();
        return reputation == null ? null : Math.max(0, tier.gate - reputation);
    }

    /** Whether the tier can be played: there either faction counts. */
    private boolean opens(KeyTier tier) {
        for (long reputation : reps.values()) if (reputation >= tier.gate) return true;
        return false;
    }

    /** Whether the price of the key was read at this faction's Emissary. */
    boolean read(KeyTier tier) {
        var shop = faction() == null ? null : shops.get(faction());
        return shop != null && shop.containsKey(tier);
    }

    private KeyShop.Offer offer(KeyFaction faction, KeyTier tier) {
        var shop = faction == null ? null : shops.get(faction);
        var offer = shop == null ? null : shop.get(tier);
        return offer == null ? USUAL[title(faction == null ? null : reps.get(faction))][tier.ordinal()] : offer;
    }

    KeyTier target(String setting) {
        for (var tier : KeyTier.values()) if (tier.name().equalsIgnoreCase(setting)) return tier;
        if (lastRun != null) return lastRun;
        var result = KeyTier.BASIC;
        for (var tier : KeyTier.values()) if (opens(tier)) result = tier;
        return result;
    }

    static int best(Collection<Plan> plans) {
        return plans.stream().filter(p -> p.eligible() && p.affordable > 0)
                .mapToInt(p -> p.tier.number).max().orElse(0);
    }

    /** What the player has and what things cost at one moment. All five tiers need the same few answers. */
    static final class Resources {
        private final Map<String, Long> inventory;
        private final SackStock sacks;
        private final boolean countSacks;
        private final Long purse;
        private final Prices prices;
        private final Map<String, Stock> stocks = new HashMap<>(4);
        private final Map<String, Double> each = new HashMap<>(4);

        Resources(Map<String, Long> inventory, SackStock sacks, boolean countSacks, Long purse, Prices prices) {
            this.inventory = inventory;
            this.sacks = sacks;
            this.countSacks = countSacks;
            this.purse = purse;
            this.prices = prices;
        }

        Stock stock(String id) {
            Stock known = stocks.get(id);
            if (known != null) return known;
            long held = inventory.getOrDefault(id, 0L);
            var entry = countSacks ? sacks.forItem(id).orElse(null) : null;
            known = entry == null ? new Stock(held, countSacks, false)
                    : new Stock(held + entry.amount(), false, !entry.exact());
            stocks.put(id, known);
            return known;
        }

        private double price(String id, long count) {
            if (count == 0) return 0;
            Double one = each.get(id);
            if (one == null) {
                var buy = prices.bazaarBuy(id);
                one = buy.isPresent() ? buy.getAsDouble() : prices.lowestBin(id).orElse(Double.NaN);
                each.put(id, one);
            }
            return count * one;
        }

        Double cost(KeyFaction faction, long material, long stars, long coins) {
            if (faction == null || prices.valuation() == Valuation.NPC) return null;
            double sum = coins + price(faction.id, material) + price(KeyTier.STAR, stars);
            return Double.isFinite(sum) ? sum : null;
        }
    }

    Double keyCost(KeyTier tier, Prices prices) {
        var faction = faction();
        var offer = offer(faction, tier);
        if (prices.valuation() == Valuation.NPC) return (double) offer.coins();
        var resources = new Resources(Map.of(), null, false, null, prices);
        if (faction != null) return resources.cost(faction, offer.material(), offer.stars(), offer.coins());
        Double best = null;
        for (var candidate : KeyFaction.values()) {
            Double cost = resources.cost(candidate, tier.material, tier.stars, tier.coins);
            if (cost != null && (best == null || cost < best)) best = cost;
        }
        return best;
    }

    Plan plan(KeyTier tier, Resources r) {
        var faction = faction();
        var offer = offer(faction, tier);
        var material = faction == null ? new Stock(0, true, false) : r.stock(faction.id);
        var stars = r.stock(KeyTier.STAR);
        long missing = Math.max(0, offer.material() - material.amount);
        long missingStars = Math.max(0, offer.stars() - stars.amount);
        long affordable = r.purse == null ? 0 : Plan.affordable(r.purse, offer, material, stars);
        return new Plan(tier, faction, r.inventory.getOrDefault(tier.id, 0L), offer, material, stars,
                r.purse == null ? null : Math.max(0, offer.coins() - r.purse), missing, missingStars,
                affordable, gate(tier), r.cost(faction, missing, missingStars, 0),
                r.cost(faction, offer.material(), offer.stars(), offer.coins()));
    }

    String encode() {
        var out = new StringJoiner("\n");
        out.add("v1").add(faction() == null ? "-" : faction().name()).add(lastRun == null ? "-" : lastRun.name());
        for (var f : KeyFaction.values()) {
            out.add(reps.getOrDefault(f, -1L).toString());
            for (var t : KeyTier.values()) {
                var offer = shops.getOrDefault(f, Map.of()).get(t);
                if (offer == null) out.add("-");
                else out.add(offer.materialsRead() ? "full" : "coins").add(Long.toString(offer.coins()))
                        .add(Long.toString(offer.material())).add(Long.toString(offer.stars()));
            }
        }
        return out.toString();
    }

    static KeyBook decode(String text) {
        var book = new KeyBook();
        if (text == null) return book;
        try {
            var lines = text.lines().iterator();
            if (!lines.next().equals("v1")) return book;
            String faction = lines.next(), run = lines.next();
            if (!faction.equals("-")) book.saved = KeyFaction.valueOf(faction);
            if (!run.equals("-")) book.lastRun = KeyTier.valueOf(run);
            for (var f : KeyFaction.values()) {
                long rep = Long.parseLong(lines.next());
                if (rep < -1) return new KeyBook();
                if (rep >= 0) book.reps.put(f, rep);
                for (var t : KeyTier.values()) {
                    String type = lines.next();
                    if (type.equals("-")) continue;
                    if (!type.equals("full") && !type.equals("coins")) return new KeyBook();
                    var offer = new KeyShop.Offer(Long.parseLong(lines.next()), Long.parseLong(lines.next()),
                            Long.parseLong(lines.next()), type.equals("full"));
                    if (!offer.readable() || offer.material() <= 0 || offer.stars() <= 0) return new KeyBook();
                    book.shops.computeIfAbsent(f, ignored -> new EnumMap<>(KeyTier.class)).put(t, offer);
                }
            }
            return lines.hasNext() ? new KeyBook() : book;
        } catch (IllegalArgumentException | NoSuchElementException ignored) {
            return new KeyBook();
        }
    }
}
