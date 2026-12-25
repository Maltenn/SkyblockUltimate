package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.EssencePatterns;
import io.github.maltenn.skyblockultimate.api.item.ItemTip;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.regex.Matcher;

/**
 * A snapshot built on menu changes, including slots with no SkyBlock item id.
 *
 * @param needed one next tier of every open perk
 * @param all every tier still to buy
 * @param partial whether {@code all} is a lower limit, because the table does not cover a perk or
 *     the shop does not show one
 */
record EssenceShop(String type, Long header, List<Perk> perks, long needed, long all, boolean partial) {
    /**
     * @param amount cost of the next tier
     * @param toMax cost of every tier from the next one
     * @param next number of the next tier, zero when the table does not cover the perk
     * @param max number of tiers, zero when the table does not cover the perk
     */
    record Perk(String name, long amount, long toMax, int next, int max, List<String> lore) {
        boolean known() {
            return max > 0;
        }
    }
    record Amount(String type, long count) {}

    /** The table counts only while the shop asks the price it lists, so changed costs are never projected. */
    private static Perk perk(EssencePerks table, String type, MenuItem item, long amount) {
        Matcher level = SlotLabelPatterns.LEVEL_SUFFIX.compiled().matcher(item.name());
        boolean numbered = level.matches();
        var tiers = table.tiers(type, numbered ? base(item.name(), level) : item.name());
        int next = numbered ? SlotText.level(level.group("level")) : tiers.size() == 1 ? 1 : 0;
        if (next < 1 || next > tiers.size() || tiers.get(next - 1) != amount) {
            return new Perk(item.name(), amount, amount, 0, 0, item.lore());
        }
        long toMax = tiers.subList(next - 1, tiers.size()).stream().mapToLong(Long::longValue).sum();
        return new Perk(item.name(), amount, toMax, next, tiers.size(), item.lore());
    }

    private static String base(String name, Matcher level) {
        return name.substring(0, level.start("level")).strip();
    }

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
        var table = EssencePerks.load();
        var unseen = new HashSet<>(table.perks(type));
        for (var item : menu.items()) {
            Matcher level = SlotLabelPatterns.LEVEL_SUFFIX.compiled().matcher(item.name());
            unseen.remove((level.matches() ? base(item.name(), level) : item.name()).toLowerCase(Locale.ROOT));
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
                        .findFirst().ifPresent(c -> perks.add(perk(table, type, item, c.count())));
            }
        }
        perks.sort(Comparator.comparingLong(Perk::amount));
        return Optional.of(new EssenceShop(type, header, List.copyOf(perks),
                perks.stream().mapToLong(Perk::amount).sum(), perks.stream().mapToLong(Perk::toMax).sum(),
                !unseen.isEmpty() || perks.stream().anyMatch(perk -> !perk.known())));
    }

    String product() {
        return "ESSENCE_" + type;
    }

    static String price(OptionalDouble unit, long count) {
        return unit.isPresent() ? Format.coins(unit.getAsDouble() * count) : "no price";
    }

    /** The Bazaar search for this essence, as the player would type it. */
    MenuButton search() {
        return new MenuButton("essence_bazaar", "Bazaar", product(), "bz " + Essence.name(type) + " Essence",
                MenuButtons.State.NORMAL, false);
    }

    /** The essence still missing for a cost, zero when enough or the balance is unknown. */
    static long missing(long cost, Long owned) {
        return owned == null ? 0 : Math.max(0, cost - owned);
    }

    /**
     * @param market whether this profile can buy at the Bazaar
     * @param allTiers whether to look past each perk's next tier
     * @param parts filled with what the panel's rows answer to the pointer
     */
    Element panel(Long owned, Prices prices, int limit, boolean market, boolean allTiers,
            Map<Element, PanelPart> parts) {
        parts.clear();
        if (owned == null && perks.isEmpty()) {
            return Element.EMPTY;
        }
        List<Element> rows = new ArrayList<>();
        if (owned != null) rows.add(Ui.row("Owned", Essence.number(owned)));
        if (perks.isEmpty()) {
            if (!partial) rows.add(Ui.row("All levels", "Bought", Tone.SUCCESS));
            return Ui.card(Essence.name(type) + " Essence", rows.toArray(Element[]::new));
        }
        rows.add(total("Next levels", needed, false, owned));
        if (allTiers) rows.add(total("All levels", all, partial, owned));
        long next = missing(needed, owned);
        long rest = allTiers ? missing(all, owned) : next;
        if (market && rest > 0 && (prices.bazaarBuy(product()).isPresent() || prices.bazaarSell(product()).isPresent())) {
            rows.add(buy("Instant buy", prices.bazaarBuy(product()), next, rest, parts));
            rows.add(buy("Buy order", prices.bazaarSell(product()), next, rest, parts));
        }
        OptionalDouble buy = market ? prices.bazaarBuy(product()) : OptionalDouble.empty();
        for (Perk perk : perks.subList(0, Math.min(limit, perks.size()))) {
            var row = Ui.row(perk.name(), Essence.number(perk.amount()) + (buy.isPresent() ? " \u00b7 " + price(buy, perk.amount()) : ""),
                    owned != null && owned >= perk.amount() ? Tone.SUCCESS : Tone.NEUTRAL);
            rows.add(row);
            if (allTiers) toMax(perk, owned, buy, market).ifPresent(line -> parts.put(row, new PanelPart(
                    Optional.of(new ItemTip(product(), perk.name(), line)), Optional.empty())));
        }
        return Ui.card(Essence.name(type) + " Essence", rows.toArray(Element[]::new));
    }

    private static Element total(String label, long cost, boolean partial, Long owned) {
        String amount = Essence.number(cost) + (partial ? "+" : "");
        if (owned == null) return Ui.row(label, amount);
        long missing = missing(cost, owned);
        return missing > 0 ? Ui.row(label, amount + " \u00b7 short " + Essence.number(missing))
                : Ui.row(label, amount + " \u00b7 enough", partial ? Tone.NEUTRAL : Tone.SUCCESS);
    }

    private Element buy(String label, OptionalDouble unit, long next, long rest, Map<Element, PanelPart> parts) {
        // Without the all-tiers total the rest is the next tiers, which are read from the shop itself.
        boolean more = partial && rest > next;
        String cost = price(unit, rest) + (more ? "+" : "");
        var row = Ui.row(label, next > 0 && next < rest ? price(unit, next) + " \u00b7 all " + cost : cost);
        List<String> tip = new ArrayList<>();
        if (next > 0) tip.add("Next levels: " + Essence.number(next));
        if (rest > next) tip.add("All levels: " + Essence.number(rest) + (more ? "+" : ""));
        parts.put(row, new PanelPart(Optional.of(new ItemTip(product(), Essence.name(type) + " Essence", tip)),
                Optional.of(search())));
        return row;
    }

    /** What finishing a perk takes, empty when its next tier is the last one or the costs are not known. */
    static Optional<List<String>> toMax(Perk perk, Long owned, OptionalDouble unit, boolean market) {
        if (!perk.known() || perk.next() == perk.max()) return Optional.empty();
        List<String> lines = new ArrayList<>();
        lines.add("To max (" + (perk.max() - perk.next() + 1) + " levels): " + Essence.number(perk.toMax())
                + (market && unit.isPresent() ? " \u00b7 " + price(unit, perk.toMax()) : ""));
        if (owned != null) {
            long missing = missing(perk.toMax(), owned);
            lines.add(missing > 0 ? "\u00a7cNeed " + Essence.number(missing) + " more" : "\u00a7aEnough essence");
        }
        return Optional.of(lines);
    }
}
