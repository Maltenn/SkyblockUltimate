package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.EssencePatterns;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.regex.Matcher;

/** A snapshot built on menu changes, including slots with no SkyBlock item id. */
record EssenceShop(String type, Long header, List<Perk> perks, long needed) {
    record Perk(String name, long amount) {}
    record Amount(String type, long count) {}

    static Amount amount(Matcher match) {
        return new Amount(match.group("type").toUpperCase(Locale.ROOT),
                Long.parseLong(match.group("amount").replace(",", "")));
    }

    static List<Amount> costs(SkyblockState state, List<String> lore) {
        List<Amount> costs = new ArrayList<>();
        boolean afterLabel = false;
        for (String raw : lore) {
            String line = raw.strip();
            Matcher match = state.compiled(EssencePatterns.COST).matcher(line);
            if (match.matches() && (afterLabel || !Character.isDigit(line.charAt(0)))) {
                costs.add(amount(match));
            }
            afterLabel = state.compiled(EssencePatterns.LABEL).matcher(line).matches();
        }
        return costs;
    }

    static Optional<EssenceShop> read(SkyblockState state, Menu menu) {
        Matcher title = state.compiled(EssencePatterns.TITLE).matcher(menu.title());
        if (!title.matches()) {
            return Optional.empty();
        }
        String type = title.group("type").toUpperCase(Locale.ROOT);
        Long header = null;
        List<Perk> perks = new ArrayList<>();
        for (var item : menu.items()) {
            boolean skip = false;
            for (String raw : item.lore()) {
                String line = raw.strip();
                Matcher owned = state.compiled(EssencePatterns.HEADER).matcher(line);
                if (owned.matches() && type.equalsIgnoreCase(owned.group("type"))) {
                    header = amount(owned).count();
                    skip = true;
                }
                skip |= state.compiled(EssencePatterns.DONE).matcher(line).matches();
            }
            if (!skip) {
                costs(state, item.lore()).stream().filter(c -> type.equals(c.type()) && c.count() > 0)
                        .findFirst().ifPresent(c -> perks.add(new Perk(item.name(), c.count())));
            }
        }
        perks.sort(Comparator.comparingLong(Perk::amount));
        return Optional.of(new EssenceShop(type, header, List.copyOf(perks),
                perks.stream().mapToLong(Perk::amount).sum()));
    }

    String product() {
        return "ESSENCE_" + type;
    }

    static String price(OptionalDouble unit, long count) {
        return unit.isPresent() ? Format.coins(unit.getAsDouble() * count) : "?";
    }

    Element panel(Long owned, Prices prices, int limit) {
        if (owned == null && perks.isEmpty()) {
            return Element.EMPTY;
        }
        List<Element> rows = new ArrayList<>();
        rows.add(Ui.row("Owned", owned == null ? "?" : Essence.number(owned)));
        rows.add(Ui.row("Next tiers", Essence.number(needed)));
        OptionalDouble buy = prices.bazaarBuy(product());
        if (owned != null) {
            long missing = needed - owned;
            if (missing > 0) {
                rows.add(Ui.row("Short by", Essence.number(missing), Tone.WARNING));
                rows.add(Ui.row("Instant buy", price(buy, missing)));
                rows.add(Ui.row("Buy order", price(prices.bazaarSell(product()), missing)));
            } else if (!perks.isEmpty()) {
                rows.add(Ui.row("Enough", "All next tiers", Tone.SUCCESS));
            }
        }
        for (Perk perk : perks.subList(0, Math.min(limit, perks.size()))) {
            rows.add(Ui.row(perk.name(), Essence.number(perk.amount()) + " \u00b7 " + price(buy, perk.amount())));
        }
        return Ui.card(Essence.name(type) + " Essence", rows.toArray(Element[]::new));
    }
}
