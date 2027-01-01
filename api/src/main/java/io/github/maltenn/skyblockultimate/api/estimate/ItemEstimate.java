package io.github.maltenn.skyblockultimate.api.estimate;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.PriceCard;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.UpgradeCost;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * What a buyer would likely pay for this copy of an item
 * (docs/design/overhaul/estimated-value.md): the price of a clean copy plus each upgrade at a share
 * of its price ({@link ValueWeights}). The one calculator behind the tooltip, the menu value panel,
 * trades and the auction comparison.
 *
 * @param raw the base plus the upgrades at their full price: about what building it costs today
 * @param rough why the number should be read loosely; empty for a firm one
 * @param missing upgrades nobody has a price for; they count in neither sum
 * @param cosmetics applied skins, dyes and runes, never part of the value
 * @param slotParts what unlocking the gem slots took, coins included; the slots line is their sum
 */
@Experimental
public record ItemEstimate(Base base, List<Line> lines, double total, double raw, List<String> rough, List<String> missing,
                    List<String> substitutes, List<Part> cosmetics, List<Part> slotParts) {
    public static final TextPattern SOULBOUND = TextPattern.of("items.soulbound",
            "\\* (?:Co-op )?Soulbound \\*", "* Soulbound *", "* Co-op Soulbound *");
    private static final Set<String> HIGH_GEMS = Set.of("PERFECT", "FLAWLESS");
    /** Items that are what their data says: a book's enchantment is the book, not an upgrade on it. */
    private static final Set<String> CARRIERS = Set.of("ENCHANTED_BOOK", "RUNE", "UNIQUE_RUNE", "POTION", "ATTRIBUTE_SHARD");
    private static final int ENOUGH_LISTINGS = 3;

    /**
     * The price the upgrades are added to.
     *
     * @param clean whether it is known to be the price of a copy without upgrades
     */
    @Experimental
    public record Base(String name, double coins, String source, boolean clean) {
    }

    /**
     * One row of the breakdown.
     *
     * @param key short name for the one-line summary
     * @param coins what it adds, at its resale share
     * @param raw what it costs today
     */
    @Experimental
    public record Line(String key, String label, String detail, double coins, double raw) {
    }

    public boolean upgraded() {
        return !lines.isEmpty() || !missing.isEmpty();
    }

    public boolean partial() {
        return !missing.isEmpty();
    }

    /** Empty for pets, for items that cannot be traded and when no price is known for the item itself. */
    public static Optional<ItemEstimate> of(SkyblockItem item, Prices prices, ItemUpgrades upgrades) {
        if (item.pet().isPresent() || CARRIERS.contains(item.id())
                || item.lore().stream().anyMatch(SOULBOUND.compiled().asMatchPredicate())) {
            return Optional.empty();
        }
        return base(item, prices).map(base -> new Builder(item, prices, base, ValueWeights.load()).build(upgrades));
    }

    /** For holdings, including bound gear. The caller prices the bare copy independently. */
    public static UpgradeValue resale(SkyblockItem item, Prices prices, ItemUpgrades costs) {
        if (!item.recombobulated() && !item.artOfWar() && item.stars() == 0 && item.hotPotatoBooks() == 0
                && item.reforge().isEmpty() && item.enchantments().isEmpty() && item.gems().isEmpty()
                && item.unlockedGemSlots().isEmpty() && item.attributes().isEmpty()) return UpgradeValue.NONE;
        if (item.pet().isPresent() || CARRIERS.contains(item.id())
                || prices.bazaarSell(item.id()).isPresent() || prices.bazaarBuy(item.id()).isPresent()) {
            return UpgradeValue.NONE;
        }
        var estimate = new Builder(item, prices, new Base("", 0, "", true), ValueWeights.load()).build(costs);
        return estimate.upgraded() ? new UpgradeValue(estimate.total(), estimate.missing().size()) : UpgradeValue.NONE;
    }

    private static Optional<Base> base(SkyblockItem item, Prices prices) {
        String key = prices.exactKey(item);
        String name = prices.nameForId(item.id()).orElseGet(() -> Part.name(item.id()));
        // Only a seller's dream is left on the market: no copy, clean or not, says what this one is worth.
        var usual = prices.usualBin(key);
        if (usual.orElse(0) > 0 && usual.getAsDouble() < prices.lowestBin(key).orElse(0)) {
            return Optional.of(new Base(name, usual.getAsDouble(), "Usual lowest BIN", false));
        }
        var clean = prices.cleanBin(key).filter(bin -> bin.coins() > 0 && bin.coins() <= prices.usualClean(key).orElse(0));
        if (clean.isPresent()) {
            int listed = clean.get().listings();
            return Optional.of(new Base("Clean " + name, clean.get().coins(), "Lowest BIN, " + listed + " listed",
                    listed >= ENOUGH_LISTINGS));
        }
        // Until the price source tells clean copies apart, any copy's lowest BIN stands in, and says so.
        var bin = prices.lowestBin(key);
        if (bin.isPresent() && bin.getAsDouble() > 0) {
            return Optional.of(new Base(name, bin.getAsDouble(), "Lowest BIN of any copy", false));
        }
        for (int days : new int[] {1, 3}) {
            var average = prices.averageBin(key, days);
            if (average.isPresent() && average.getAsDouble() > 0) {
                return Optional.of(new Base(name, average.getAsDouble(), days + " day average BIN", false));
            }
        }
        return Optional.empty();
    }

    /** The footer card of the tooltip; only for items with something to add up. */
    public Optional<PriceCard> card(boolean showCosmetics) {
        if (!upgraded()) return Optional.empty();
        List<PriceCard.Row> rows = new ArrayList<>();
        rows.add(new PriceCard.Row(base.name(), base.source(), base.coins(), false));
        for (Line line : lines) rows.add(new PriceCard.Row(line.label(), line.detail(), line.coins(), true));
        List<PriceCard.Row> quiet = new ArrayList<>();
        quiet.add(new PriceCard.Row("Cost to build", "", raw, false));
        for (Part part : slotParts) quiet.add(new PriceCard.Row(slotPart(part), "gem slots", part.coins(), false));
        if (showCosmetics) {
            for (Part part : cosmetics) {
                if (part.priced()) quiet.add(new PriceCard.Row(part.label(), "not counted", part.coins(), false));
            }
        }
        return Optional.of(new PriceCard("Est. value", Math.rint(total), partial() ? "partial" : rough.isEmpty() ? "" : "rough",
                true, rows, quiet, notes()));
    }

    /** {@code Coins}, {@code 4 Flawless Sapphire Gem}. */
    private static String slotPart(Part part) {
        return part.id().equals(UpgradeCost.COINS) || part.count() == 1 ? part.label() : part.count() + " " + part.label();
    }

    public List<String> notes() {
        List<String> notes = new ArrayList<>();
        if (!missing.isEmpty()) {
            notes.add("No price for " + missing.size() + (missing.size() == 1 ? " part: " : " parts: ")
                    + String.join(", ", missing));
        }
        if (!rough.isEmpty()) notes.add("Rough: " + String.join(", ", rough));
        notes.addAll(substitutes);
        if (!cosmetics.isEmpty()) notes.add("Excludes " + cosmetics.stream().map(ItemEstimate::cosmeticKind).distinct()
                .collect(Collectors.joining(", ")));
        return notes;
    }

    private static String cosmeticKind(Part part) {
        String id = part.id();
        return id.contains("_RUNE") ? "rune" : id.contains("DYE") ? "dye" : "skin";
    }

    private static final class Builder {
        final SkyblockItem item;
        final Prices prices;
        final Base base;
        final ValueWeights weights;
        final List<Line> lines = new ArrayList<>();
        final Set<String> missing = new LinkedHashSet<>();
        final Set<String> substitutes = new LinkedHashSet<>();
        List<Part> slotParts = List.of();
        double upgrades;
        double raw;

        Builder(SkyblockItem item, Prices prices, Base base, ValueWeights weights) {
            this.item = item;
            this.prices = prices;
            this.base = base;
            this.weights = weights;
            raw = base.coins();
        }

        ItemEstimate build(ItemUpgrades costs) {
            var extra = UpgradeParts.of(item, prices);
            if (item.recombobulated()) {
                add("recomb", "recomb", "Recombobulator", "", List.of(part("Recombobulator", "RECOMBOBULATOR_3000", 1)));
            }
            stars(costs);
            enchants();
            potatoBooks();
            gems();
            gemSlots(costs);
            group(extra, "reforge", "reforge", "Reforge", "reforge");
            group(extra, "scrolls", "scrolls", "Scrolls", "scrolls");
            if (item.artOfWar()) {
                add("art", "Art of War", "Art of War", "", List.of(part("Art of War", "THE_ART_OF_WAR", 1)));
            }
            group(extra, "parts", "parts", "Installed parts", "parts");
            group(extra, "power", "power", "Power scroll", "power");
            group(extra, "accessory", "enrichment", "Enrichment", "other");
            group(extra, "mods", "other", "Other upgrades", "other");

            List<String> rough = new ArrayList<>();
            if (!base.clean()) rough.add(base.source().startsWith("Lowest BIN,") ? "few clean copies listed"
                    : "the base price can include upgrades");
            double total = base.coins() + upgrades;
            if (upgrades > total / 2) rough.add("most of the value is upgrades");
            if (!substitutes.isEmpty()) rough.add("stand-in prices used");
            var cosmetics = extra.parts().stream().filter(p -> p.group().equals("cosmetic")).toList();
            return new ItemEstimate(base, List.copyOf(lines), total, raw, List.copyOf(rough), List.copyOf(missing),
                    List.copyOf(substitutes), cosmetics, slotParts);
        }

        private void stars(ItemUpgrades costs) {
            if (costs == null || item.stars() <= 0) return;
            // Earlier prestige tiers are not added: the base is the price of this tier already.
            var split = StarParts.of(item, costs, prices);
            var normal = split.materials().stream().filter(p -> p.group().equals("normal")).toList();
            String stars = split.normals() + (split.normals() == 1 ? " star" : " stars");
            add("stars", "stars", "Stars", stars + normal.stream().map(p -> ", " + p.label()).limit(2)
                    .collect(Collectors.joining()), normal);
            if (split.normals() > 0 && split.normal().unknown() && normal.isEmpty()) missing.add(stars);
            var master = split.materials().stream().filter(p -> p.group().equals("master")).toList();
            add("master", "master stars", "Master stars", split.masters() + " of 5", master);
        }

        private void enchants() {
            var books = EnchantValue.coins(item, prices).parts();
            var normal = books.stream().filter(p -> p.group().equals("ench")).toList();
            var best = normal.stream().filter(Part::priced).max(java.util.Comparator.comparingDouble(Part::coins));
            long priced = normal.stream().filter(Part::priced).count();
            add("enchants", "enchants", "Enchants", priced + (best.isPresent() && priced > 1
                    ? ", most for " + best.get().label() : best.map(p -> ", " + p.label()).orElse("")), normal);
            for (Part ultimate : books) {
                if (ultimate.group().equals("ultimate")) {
                    add("ultimate", "ultimate", ultimate.label().replaceFirst("^Ultimate (?!Wise|Jerry)", ""), "Ultimate enchant",
                            List.of(ultimate));
                }
            }
        }

        private void potatoBooks() {
            int count = item.hotPotatoBooks();
            if (count <= 0) return;
            int hot = Math.min(count, 10);
            int fuming = count - hot;
            List<Part> books = new ArrayList<>();
            books.add(part("Hot Potato Book", "HOT_POTATO_BOOK", hot));
            if (fuming > 0) books.add(part("Fuming Potato Book", "FUMING_POTATO_BOOK", fuming));
            add("books", "books", "Potato books", hot + " hot" + (fuming > 0 ? ", " + fuming + " fuming" : ""), books);
        }

        private void gems() {
            double coins = 0;
            double full = 0;
            List<String> names = new ArrayList<>();
            for (var gem : SocketedGem.counts(item).entrySet()) {
                Part part = part(gem.getKey().name(), gem.getKey().id(), gem.getValue());
                names.add((part.count() > 1 ? part.count() + " " : "") + part.label());
                note(part);
                String quality = gem.getKey().quality();
                coins += part.coins() * weights.share(HIGH_GEMS.contains(quality) ? "gems_high" : "gems_low");
                full += part.coins();
            }
            line("gems", "Gemstones", String.join(", ", names), coins, full);
        }

        /** What unlocking the item's gem slots cost: only slots its data lists as unlocked. */
        private void gemSlots(ItemUpgrades costs) {
            if (costs == null || item.unlockedGemSlots().isEmpty()) return;
            var slots = costs.gemSlotCosts(item.id());
            if (slots.isEmpty()) return;
            List<List<UpgradeCost>> paid = new ArrayList<>();
            Map<String, Integer> names = new LinkedHashMap<>();
            for (String slot : new LinkedHashSet<>(item.unlockedGemSlots())) {
                var cost = slots.get(slot.toUpperCase(Locale.ROOT));
                if (cost == null) missing.add(Part.name(slot.replaceFirst("_\\d+$", "")) + " gem slot");
                else if (!cost.isEmpty()) {
                    paid.add(cost);
                    names.merge(Part.name(slot.replaceFirst("_\\d+$", "")), 1, Integer::sum);
                }
            }
            if (paid.isEmpty()) return;
            List<Part> parts = new ArrayList<>();
            EssenceCosts.totals(paid).forEach((id, amount) -> parts.add(id.equals(UpgradeCost.COINS)
                    ? new Part("slots", "Coins", id, Math.toIntExact(amount), OptionalDouble.of(1), "")
                    : part(Part.name(id), id, Math.toIntExact(amount))));
            add("gem_slots", "slots", "Gem slots", names.entrySet().stream()
                    .map(name -> (name.getValue() > 1 ? name.getValue() + " " : "") + name.getKey())
                    .collect(Collectors.joining(", ")), parts);
            slotParts = parts.stream().filter(part -> part.priced() && part.coins() > 0).toList();
        }

        private void group(UpgradeParts.Result extra, String group, String key, String label, String weight) {
            var parts = extra.parts().stream().filter(p -> p.group().equals(group)).toList();
            add(weight, key, label, parts.stream().filter(Part::priced)
                    .map(p -> (p.count() > 1 ? p.count() + " " : "") + p.label()).collect(Collectors.joining(", ")), parts);
        }

        private void add(String weight, String key, String label, String detail, List<Part> parts) {
            parts.forEach(this::note);
            double full = parts.stream().mapToDouble(Part::coins).sum();
            line(key, label, detail, full * weights.share(weight), full);
        }

        private void line(String key, String label, String detail, double coins, double full) {
            if (full <= 0) return;
            upgrades += coins;
            raw += full;
            lines.add(new Line(key, label, detail, coins, full));
        }

        private void note(Part part) {
            if (!part.priced()) missing.add(part.label());
            else if (!part.substitute().isEmpty()) {
                substitutes.add(part.label() + ": " + part.substitute() + " price");
            }
        }

        private Part part(String label, String id, int count) {
            return new Part("", label, id, count, PartPrice.of(id, prices));
        }
    }
}
