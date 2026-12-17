package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/** One activation, one hovered item. Both Shift states share the same price snapshot. */
final class ValueBreakdown implements Tooltips.ShiftProvider {
    private final Prices prices;
    private final Settings settings;
    private final ItemUpgrades upgrades;
    private long revision;
    private long quoted;
    private SkyblockItem last;
    private boolean stars;
    private List<TooltipLine> summary;
    private List<TooltipLine> details;
    private List<TooltipLine> expanded;
    private List<String> missingStars = List.of();
    private TooltipLine cosmeticRow;
    private boolean cosmetics;
    private int limit;

    ValueBreakdown(Prices prices, Settings settings, ItemUpgrades upgrades) {
        this.prices = prices;
        this.settings = settings;
        this.upgrades = upgrades;
    }

    void refresh() {
        revision++;
    }

    @Override
    public List<TooltipLine> lines(SkyblockItem item, boolean shiftDown) {
        boolean includeStars = settings.get(ItemValue.STARS);
        if (quoted != revision || stars != includeStars || !item.equals(last) || starPriceArrived()) {
            calculate(item, includeStars ? upgrades : null);
            stars = includeStars;
            last = item;
            quoted = revision;
            expanded = null;
        }
        if (!shiftDown || !settings.get(ItemValue.BREAKDOWN) || details.isEmpty()) return summary;
        int rows = settings.get(ItemValue.ROWS).intValue();
        boolean showCosmetics = settings.get(ItemValue.COSMETICS);
        if (expanded == null || rows != limit || cosmetics != showCosmetics) {
            limit = rows;
            cosmetics = showCosmetics;
            var visible = details.stream().filter(line -> cosmetics || line != cosmeticRow).toList();
            var result = new ArrayList<>(summary);
            // Reserve room for the warning even when the user chooses a one-row breakdown.
            boolean truncated = visible.size() > limit;
            boolean warning = truncated && visible.getLast().rgb() == TooltipLine.RED;
            result.addAll(visible.subList(0, warning ? limit - 1 : Math.min(limit, visible.size())));
            if (warning) result.add(visible.getLast());
            if (truncated) result.add(gray("+" + (visible.size() - limit) + " more"));
            expanded = List.copyOf(result);
        }
        return expanded;
    }

    // A previously missing ingredient can become available before the next source refresh.
    private boolean starPriceArrived() {
        for (String id : missingStars) {
            if (prices.valueOf(id).isPresent()) return true;
        }
        return false;
    }

    private void calculate(SkyblockItem item, ItemUpgrades costs) {
        summary = List.of();
        details = List.of();
        cosmeticRow = null;
        missingStars = List.of();
        if (item.pet().isPresent()) return;
        var base = prices.lowestBin(prices.priceKey(item));
        if (base.isEmpty()) return;
        summary = ItemValue.lines(item, prices, costs);
        var extra = UpgradeParts.of(item, prices);
        var books = EnchantValue.coins(item, prices);
        boolean partial = extra.unpriced() > 0 || books.unpriced() > 0;
        if (summary.isEmpty() && partial) {
            String amount = Format.coins(base.getAsDouble());
            summary = List.of(gold("Est. value: " + amount + "+"), gray("base " + amount));
        } else if (partial && !summary.getFirst().text().endsWith("+")) {
            summary = List.of(gold(summary.getFirst().text() + "+"), summary.getLast());
        }

        var rows = new ArrayList<TooltipLine>();
        var parts = new ArrayList<Part>();
        if (costs != null && (item.stars() > 0 || costs.previousTier(item.id()).isPresent())) {
            var split = StarParts.of(item, costs, prices);
            starRows(rows, split);
            parts.addAll(split.materials());
            missingStars = split.materials().stream().filter(p -> !p.priced()).map(Part::id).distinct().toList();
        }
        parts.addAll(books.parts());
        installed(item, parts);
        parts.addAll(extra.parts());
        for (String group : List.of("ench", "ultimate", "books", "gems", "reforge", "scrolls",
                "mods", "parts", "accessory", "cosmetic")) {
            var members = parts.stream().filter(p -> p.group().equals(group)).toList();
            if (members.isEmpty()) continue;
            String names = members.stream().map(ValueBreakdown::describe).collect(Collectors.joining(", "));
            String amount = Format.coins(members.stream().mapToDouble(Part::coins).sum());
            if (group.equals("ench")) {
                rows.add(gold("Enchants: " + members.size() + " · " + amount + " (" + names + ")"));
            } else if (group.equals("cosmetic")) {
                String suffix = members.stream().allMatch(Part::priced) ? "" : "+";
                cosmeticRow = gray("Cosmetic: " + names + " " + amount + suffix + " (not counted)");
                rows.add(cosmeticRow);
            } else {
                rows.add(gold(Part.name(group) + ": " + names + " " + amount));
            }
        }
        var missing = new LinkedHashSet<String>();
        for (Part part : parts) {
            if (!part.priced() && !part.group().equals("cosmetic")) missing.add(part.label());
        }
        if (!missing.isEmpty()) {
            rows.add(new TooltipLine("No price: " + missing.size() + (missing.size() == 1 ? " part (" : " parts (")
                    + String.join(", ", missing) + ")", TooltipLine.RED));
        }
        details = List.copyOf(rows);
    }

    private static void starRows(List<TooltipLine> rows, StarParts split) {
        List<String> groups = new ArrayList<>();
        if (split.normals() > 0) groups.add(split.normals() + " normal " + split.normal().display());
        if (split.masters() > 0) groups.add(split.masters() + " master " + split.master().display());
        if (split.tiers() > 0) groups.add("prestige " + split.prestige().display());
        if (groups.isEmpty()) return;
        rows.add(gold("Stars: " + String.join(" · ", groups)));
        for (boolean essence : List.of(true, false)) {
            String line = split.materials().stream().filter(p -> p.group().equals("normal"))
                    .filter(p -> p.id().startsWith("ESSENCE_") == essence)
                    .map(p -> describe(p) + " " + (p.priced() ? Format.coins(p.coins()) : "?"))
                    .collect(Collectors.joining(" · "));
            if (!line.isEmpty()) rows.add(gray(line));
        }
    }

    private void installed(SkyblockItem item, List<Part> parts) {
        int count = item.hotPotatoBooks();
        if (count > 0) add(parts, "books", "Hot", "HOT_POTATO_BOOK", Math.min(count, 10));
        if (count > 10) add(parts, "books", "Fuming", "FUMING_POTATO_BOOK", count - 10);
        Map<?, ?> types = item.attribute(ItemValue.GEM_TYPES).filter(Map.class::isInstance)
                .map(Map.class::cast).orElse(Map.of());
        item.gems().forEach((slot, quality) -> {
            int cut = slot.lastIndexOf('_');
            String type = types.get(slot) instanceof String t ? t : cut > 0 ? slot.substring(0, cut) : slot;
            String gem = (quality + "_" + type).toUpperCase(Locale.ROOT);
            add(parts, "gems", Part.name(gem), gem + "_GEM", 1);
        });
        if (item.artOfWar()) add(parts, "mods", "Art of War", "THE_ART_OF_WAR", 1);
        if (item.recombobulated()) add(parts, "mods", "Recombobulator", "RECOMBOBULATOR_3000", 1);
    }

    private void add(List<Part> parts, String group, String label, String id, int count) {
        parts.add(new Part(group, label, id, count, prices.valueOf(id)));
    }

    private static String describe(Part part) {
        return (part.count() > 1 ? Format.shortNumber(part.count()) + " " : "") + part.label();
    }

    private static TooltipLine gold(String text) {
        return new TooltipLine(text, TooltipLine.GOLD);
    }

    private static TooltipLine gray(String text) {
        return new TooltipLine(text, TooltipLine.GRAY);
    }
}
