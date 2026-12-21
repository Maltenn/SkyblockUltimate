package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import java.util.*;

final class RewardPricer {
    enum PriceMode { SELL, BUY }
    record Priced(String label, int count, long each, long value, String note) {}
    record Quote(List<Priced> lines, long loot, long xp, boolean unpriced, List<RewardLine.Xp> experience, boolean npc) {
        Quote(List<Priced> lines, long loot, long xp, boolean unpriced) {
            this(lines, loot, xp, unpriced, List.of(), false);
        }
    }
    // Hypixel item list. Which of these come from Superpairs is unverified.
    static final Set<String> RARE_ITEMS = Set.of("EXPERIMENT_THE_FISH", "COLOSSAL_EXP_BOTTLE_UPGRADE");
    static final Map<String, String> BOTTLES = Map.of("EXP_BOTTLE", "Experience Bottle",
            "GRAND_EXP_BOTTLE", "Grand Experience Bottle", "TITANIC_EXP_BOTTLE", "Titanic Experience Bottle",
            "COLOSSAL_EXP_BOTTLE", "Colossal Experience Bottle");
    private final Prices prices;

    RewardPricer(Prices prices) { this.prices = prices; }

    boolean npc(PriceMode mode) {
        return mode == PriceMode.SELL && prices.valuation() == Valuation.NPC;
    }

    long price(String id, PriceMode mode) {
        if (npc(mode)) return Math.round(prices.worthOf(id).orElse(0));
        return marketPrice(id, mode);
    }

    long marketPrice(String id, PriceMode mode) {
        var price = mode == PriceMode.SELL ? prices.bazaarSell(id) : prices.bazaarBuy(id);
        if (price.isEmpty()) price = prices.averageBin(id, 1);
        if (price.isEmpty()) price = prices.averageBin(id, 3);
        if (price.isEmpty()) price = prices.lowestBin(id);
        return Math.round(Math.max(price.orElse(0), prices.npcSell(id).orElse(0)));
    }

    String id(String name) {
        return prices.idForName(name).orElseGet(() -> {
            String key = name.toUpperCase(Locale.ROOT).replace(' ', '_').replace("_EXPERIENCE_", "_EXP_");
            return RARE_ITEMS.contains(key) || key.equals("METAPHYSICAL_SERUM") ? key : "";
        });
    }

    Quote quote(RewardScreen.Reading reading, PriceMode mode, Map<String, Integer> gained) {
        var lines = new ArrayList<Priced>();
        var experience = new ArrayList<RewardLine.Xp>();
        var counted = new HashSet<String>();
        for (var reward : reading.rewards()) {
            switch (reward) {
                case RewardLine.Xp amount -> experience.add(amount);
                case RewardLine.Clicks ignored -> { }
                case RewardLine.Book book -> {
                    String key = "ENCHANTMENT_" + book.enchant().toUpperCase(Locale.ROOT).replace(' ', '_')
                            + "_" + book.level();
                    lines.add(line(book.name(), 1, price(key, mode), ""));
                }
                case RewardLine.Item item -> {
                    String key = id(item.name());
                    lines.add(line(item.name(), 1, key.isEmpty() ? 0 : price(key, mode), ""));
                }
                case RewardLine.Bottle bottle -> {
                    String key = bottle.id();
                    // A stack delta covers all matching reward lines together.
                    if (gained.containsKey(key) && !counted.add(key)) continue;
                    int minimum = key.equals("GRAND_EXP_BOTTLE") ? 5 : 1;
                    lines.add(line(BOTTLES.get(key), gained.getOrDefault(key, minimum), price(key, mode),
                            gained.containsKey(key) ? "" : "~"));
                }
                case RewardLine.Pet pet -> {
                    String prefix = pet.type().toUpperCase(Locale.ROOT) + ";";
                    var key = gained.keySet().stream().filter(k -> k.startsWith(prefix)).findFirst();
                    long each = key.map(k -> price(k, mode)).orElseGet(() -> {
                        if (npc(mode)) return 0L;
                        long cheapest = Long.MAX_VALUE;
                        for (int i = 0; i <= 5; i++) {
                            var bin = prices.lowestBin(prefix + i);
                            if (bin.isPresent()) cheapest = Math.min(cheapest, Math.round(bin.getAsDouble()));
                        }
                        return cheapest == Long.MAX_VALUE ? 0 : cheapest;
                    });
                    lines.add(line(pet.type(), 1, each, key.isEmpty() ? "rarity unknown" : ""));
                }
            }
        }
        return new Quote(List.copyOf(lines), lines.stream().mapToLong(Priced::value).sum(),
                experience.stream().mapToLong(RewardLine.Xp::amount).sum(),
                lines.stream().anyMatch(l -> l.each() == 0), List.copyOf(experience), npc(mode));
    }

    private static Priced line(String name, int count, long each, String note) {
        return new Priced(name, count, each, count * each, each == 0 ? "no market" : note);
    }
}
