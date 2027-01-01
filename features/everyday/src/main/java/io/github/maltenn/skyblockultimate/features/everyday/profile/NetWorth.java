package io.github.maltenn.skyblockultimate.features.everyday.profile;

import io.github.maltenn.skyblockultimate.api.estimate.UpgradeValue;
import java.util.*;

public final class NetWorth {
    enum Category {
        ARMOR("Armor"), EQUIPMENT("Equipment"), INVENTORY("Inventory"), WARDROBE("Wardrobe"),
        ACCESSORIES("Accessory bag"), PETS("Pets"), SACKS("Sacks"), STORAGE("Storage"), ISLAND_CHESTS("Island chests"),
        QUIVER("Quiver"), FISHING_BAG("Fishing bag"), POTION_BAG("Potion bag"), ESSENCE("Essence"), SHARDS("Hunting Box"),
        MUSEUM("Museum"), PURSE("Purse"), BANK("Bank");

        final String label;
        Category(String label) { this.label = label; }
    }

    record Stack(String key, String uuid, String name, long count, boolean soulbound, UpgradeValue upgrades) {
        Stack(String key, String uuid, String name, long count, boolean soulbound) {
            this(key, uuid, name, count, soulbound, UpgradeValue.NONE);
        }

        Stack {
            Objects.requireNonNull(key);
            if (count <= 0) throw new IllegalArgumentException();
        }
    }
    record Holding(long seen, List<Stack> items, Double lump) {
        Holding {
            items = List.copyOf(items);
            if (seen < 0 || lump != null && (!Double.isFinite(lump) || lump < 0)) throw new IllegalArgumentException();
        }
    }
    interface Pricer {
        OptionalDouble price(Stack stack);
        default boolean upgrades() { return true; }
    }
    record Rated(Stack stack, long value) {}
    // Armor arrives in different slot orders before and after profile identification.
    private static final Comparator<Rated> RANK = Comparator.comparingLong(Rated::value).reversed()
            .thenComparing(r -> r.stack.key).thenComparing(r -> r.stack.name, Comparator.nullsLast(Comparator.naturalOrder()));
    record Part(Category category, long value, long seen, List<Rated> top, int unpriced, long upgrades,
                int missingParts, boolean lumpOnly) {}
    record Sheet(long total, long sellable, long soulbound, long coins, List<Part> parts) {
        long oldest() { return parts.stream().mapToLong(Part::seen).min().orElseThrow(); }
        Optional<Stack> best() {
            return parts.stream().flatMap(p -> p.top.stream()).max(Comparator.comparingLong(Rated::value))
                    .map(Rated::stack);
        }
    }

    static Sheet compute(Map<Category, Holding> holdings, Pricer prices, boolean museum, boolean bound, int limit) {
        var used = new HashSet<String>();
        var parts = new ArrayList<Part>();
        long sellable = 0, soulbound = 0, coins = 0;
        for (Category category : Category.values()) {
            Holding h = holdings.get(category);
            if (h == null) continue;
            var ranked = new ArrayList<Rated>();
            long locked = 0, value = 0;
            int missing = 0, missingParts = 0;
            long upgrades = 0;
            for (Stack stack : h.items) {
                if (category != Category.MUSEUM && stack.uuid != null && !used.add(stack.uuid)) continue;
                var unit = prices.price(stack);
                var extra = prices.upgrades() && stack.upgrades != null ? stack.upgrades : UpgradeValue.NONE;
                missingParts += extra.missing();
                if (!(unit.orElse(0) > 0)) missing++;
                long added = Math.round(extra.coins() * stack.count);
                upgrades += added;
                long amount = Math.round(Math.max(0, unit.orElse(0)) * stack.count) + added;
                if (amount <= 0) continue;
                value += amount;
                if (stack.soulbound) locked += amount;
                ranked.add(new Rated(stack, amount));
            }
            if (h.lump != null && (category != Category.ARMOR
                    || prices.upgrades() && ranked.size() < 4 && upgrades == 0 && missingParts == 0)) {
                value = Math.max(value, Math.round(h.lump));
            }
            if (category == Category.PURSE || category == Category.BANK) coins += value;
            if (category == Category.MUSEUM) locked = value;
            if (category != Category.MUSEUM || museum) {
                sellable += value - locked;
                soulbound += locked;
            }
            ranked.sort(RANK);
            parts.add(new Part(category, value, h.seen, List.copyOf(ranked.subList(0, Math.min(limit, ranked.size()))),
                    missing, upgrades, missingParts, h.items.isEmpty() && h.lump != null));
        }
        parts.sort(Comparator.comparingLong(Part::value).reversed());
        return new Sheet(sellable + (bound ? soulbound : 0), sellable, soulbound, coins, List.copyOf(parts));
    }

    /** The amount in {@code skyblock.bank}, for example {@code 1.2B}. */
    public static OptionalDouble bank(String raw) {
        String s = raw.strip().replace(",", "").toLowerCase(Locale.ROOT);
        if (s.isEmpty()) return OptionalDouble.empty();
        int scale = switch (s.charAt(s.length() - 1)) {
            case 'k' -> 1000;
            case 'm' -> 1000000;
            case 'b' -> 1000000000;
            default -> 1;
        };
        if (scale > 1) s = s.substring(0, s.length() - 1);
        if (!s.isEmpty() && s.chars().allMatch(c -> Character.isDigit(c) || c == '.')) {
            try {
                double amount = Double.parseDouble(s) * scale;
                if (Double.isFinite(amount)) return OptionalDouble.of(amount);
            } catch (NumberFormatException ignored) { }
        }
        return OptionalDouble.empty();
    }
}
