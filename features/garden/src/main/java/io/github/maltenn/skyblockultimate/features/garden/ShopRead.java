package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.item.*;
import java.util.*;
import java.util.function.Function;
import static io.github.maltenn.skyblockultimate.features.garden.ShopPatterns.*;

final class ShopRead {
    private ShopRead() {}

    enum Kind { ANITA, SKYMART, PESTHUNTER, BAKERY }
    enum Unit {
        BRASS("Brass", Kind.SKYMART), GOLD("Gold", Kind.ANITA), SILVER("Silver", Kind.ANITA),
        BRONZE("Bronze", Kind.ANITA), PESTS("Pests", Kind.PESTHUNTER),
        /** Only during a Grand Feast, so the other shops do not compare with it. */
        KERNELS("Kernels", Kind.BAKERY);

        final String title;
        final Kind shop;
        Unit(String title, Kind shop) {
            this.title = title;
            this.shop = shop;
        }
        String key() { return name().toLowerCase(Locale.ROOT); }
    }

    record Page(Kind kind, String page) {}
    record Material(String name, Optional<String> id, long amount) {}
    record Trade(SkyblockItem item, Unit unit, long amount, double coins, List<Material> materials,
                 boolean available, boolean readable) {
        boolean fits(Kind kind) { return unit.shop == kind; }
    }

    static final TitleMatch ANITA_MENU = new TitleMatch(ANITA);
    private static final TitleMatch PHILLIP_MENU = new TitleMatch(PHILLIP);
    private static final TitleMatch SKY_MENU = new TitleMatch(SKY);

    static Optional<Page> kind(String title) {
        if (ANITA_MENU.test(title)) return Optional.of(new Page(Kind.ANITA, ""));
        if (PHILLIP_MENU.test(title)) return Optional.of(new Page(Kind.PESTHUNTER, ""));
        if (!SKY_MENU.test(title)) return Optional.empty();
        var sky = SKY.compiled().matcher(title);
        if (!sky.matches()) return Optional.empty();
        // Each further page of a category is a sheet of its own, or it would replace the first one.
        String number = sky.group("number");
        return Optional.of(new Page(Kind.SKYMART, sky.group("page")
                + (number == null || number.equals("1") ? "" : " " + number)));
    }

    /** No reference has the title of the Grand Bakery's shop. Its prices say what it is. */
    static boolean bakery(MenuContents contents) {
        return contents.items().stream().anyMatch(item -> item.lore().stream()
                .anyMatch(line -> line.contains("Kernel") && KERNELS.compiled().matcher(line.strip()).matches()));
    }

    static OptionalLong ownKernels(List<String> lore) {
        for (String line : lore) {
            if (!line.contains("Kernel")) continue;
            var match = OWN_KERNELS.compiled().matcher(line.strip());
            if (!match.matches()) continue;
            try {
                return OptionalLong.of(number(match.group("amount")));
            } catch (NumberFormatException overflow) {
                return OptionalLong.empty();
            }
        }
        return OptionalLong.empty();
    }

    static long number(String raw) {
        return raw == null ? 1 : Long.parseLong(raw.replace(",", ""));
    }

    static Optional<Trade> read(SkyblockItem item, Function<String, Optional<String>> lookup) {
        var lore = item.lore();
        int start = lore.size();
        for (int i = lore.size() - 1; i >= 0; i--) {
            if (EssencePatterns.LABEL.compiled().matcher(lore.get(i).strip()).matches()) {
                start = i + 1;
                break;
            }
        }
        Unit unit = null;
        long amount = 0;
        double coins = 0;
        boolean readable = true;
        boolean available = false;
        boolean ended = false;
        var materials = new ArrayList<Material>();
        for (int i = start; i < lore.size(); i++) {
            String line = lore.get(i).strip();
            if (CLICK.compiled().matcher(line).matches()) {
                available = true;
                break;
            }
            if (line.isEmpty()) ended = true;
            if (ended) continue;
            try {
                var money = COINS.compiled().matcher(line);
                if (money.matches()) {
                    var cost = new java.math.BigDecimal(money.group("amount").replace(",", ""));
                    if (cost.compareTo(java.math.BigDecimal.valueOf(Long.MAX_VALUE)) > 0) readable = false;
                    else coins += cost.doubleValue();
                    continue;
                }
                var brass = BRASS.compiled().matcher(line);
                var pests = PESTS.compiled().matcher(line);
                var medal = MEDAL.compiled().matcher(line);
                var kernels = KERNELS.compiled().matcher(line);
                var currency = brass.matches() ? brass : pests.matches() ? pests : medal.matches() ? medal
                        : kernels.matches() ? kernels : null;
                if (currency != null) {
                    if (unit != null) {
                        readable = false;
                        continue;
                    }
                    unit = currency == brass ? Unit.BRASS : currency == pests ? Unit.PESTS
                            : currency == kernels ? Unit.KERNELS
                            : Unit.valueOf(medal.group("tier").toUpperCase(Locale.ROOT));
                    amount = number(currency.group("amount"));
                    if (amount == 0) readable = false;
                    continue;
                }
                var extra = ITEM.compiled().matcher(line);
                if (!extra.matches()) {
                    readable = false;
                    continue;
                }
                String name = extra.group("name");
                long count = number(extra.group("before") == null ? extra.group("after") : extra.group("before"));
                materials.add(new Material(name, lookup.apply(name), count));
            } catch (NumberFormatException overflow) {
                readable = false;
            }
        }
        return unit == null ? Optional.empty() : Optional.of(new Trade(item, unit, amount, coins,
                List.copyOf(materials), available, readable));
    }
}
