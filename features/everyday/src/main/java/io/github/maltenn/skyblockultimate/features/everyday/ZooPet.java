package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.item.MenuItemPatterns;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips.MenuLine;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.time.SkyblockEvent;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;

/**
 * The Legendary pet Oringo sells, in his fixed order. The order and the prices are in
 * docs/game/guides/events-calendar.md (wiki); SkyHanni TravelingZooPetInCalendar.kt has the same order.
 */
enum ZooPet {
    LION("Lion", 15_000_000, 1024, "ENCHANTED_RAW_BEEF", "Enchanted Raw Beef"),
    MONKEY("Monkey", 18_000_000, 512, "ENCHANTED_JUNGLE_LOG", "Enchanted Jungle Log"),
    ELEPHANT("Elephant", 15_000_000, 512, "ENCHANTED_DARK_OAK_LOG", "Enchanted Dark Oak Log"),
    GIRAFFE("Giraffe", 10_000_000, 512, "ENCHANTED_ACACIA_LOG", "Enchanted Acacia Log"),
    BLUE_WHALE("Blue Whale", 10_000_000, 8, "ENCHANTED_COOKED_FISH", "Enchanted Cooked Cod"),
    TIGER("Tiger", 15_000_000, 1024, "ENCHANTED_RAW_CHICKEN", "Enchanted Raw Chicken");

    /**
     * Source: SkyHanni CalendarApi.kt event-line; OBSERVED. Days that are over have no countdown. The minutes and
     * seconds of a near day are from the festival lines of the live recording 2026-12-14.
     */
    static final TextPattern DAY = TextPattern.of("menu.calendar.zoo_day", ".+: Traveling Zoo(?: \\([\\dhms ]+\\))?",
            "All day: Traveling Zoo (40h)", "All day: Traveling Zoo (04h 36m 05s)", "All day: Traveling Zoo (16m 15s)",
            "All day: Traveling Zoo");
    private static final String EVENT = SkyblockEvent.TRAVELING_ZOO.displayName();
    private static final long HALF_YEAR = SkyblockCalendar.DAYS_PER_YEAR / 2;

    final String label;
    private final long coins;
    private final int amount;
    private final String item;
    private final String itemName;

    ZooPet(String label, long coins, int amount, String item, String itemName) {
        this.label = label;
        this.coins = coins;
        this.amount = amount;
        this.item = item;
        this.itemName = itemName;
    }

    /** One zoo stands in the middle of each half year, so a start read from a rounded countdown is close enough. */
    static ZooPet at(Instant zoo) {
        long half = Math.floorDiv(SkyblockCalendar.dayIndex(zoo), HALF_YEAR);
        return values()[(int) Math.floorMod(half + 2, (long) values().length)];
    }

    static List<MenuLine> lines(Menu menu, MenuItem icon, Instant now, Prices prices) {
        var lore = icon.lore();
        if (menu.type().equals("calendar_month")) {
            var month = MenuItemPatterns.CALENDAR_MONTH.compiled().matcher(menu.title());
            if (!month.matches()) return List.of();
            var season = SkyblockDate.Season.byName(month.group("month"));
            if (season.isEmpty()) return List.of();
            for (int i = 0; i < lore.size(); i++) {
                if (!DAY.compiled().matcher(lore.get(i).strip()).matches()) continue;
                var start = SkyblockCalendar.startOf(Integer.parseInt(month.group("year")), new SkyblockDate(season.get(), 1));
                return List.of(new MenuLine(i, new TooltipLine("Legendary " + at(start).label, TooltipLine.GOLD)));
            }
            return List.of();
        }
        if (!icon.name().equals(EVENT) && !icon.name().endsWith(" " + EVENT)) return List.of();
        for (String line : lore) {
            var timer = MenuItemPatterns.CALENDAR_TIMER.compiled().matcher(line.strip());
            if (!timer.matches() || timer.group("kind") == null) continue;
            long wait = timer.group("kind").equals("Ends") ? 0 : units(timer, "days") * 86_400
                    + units(timer, "hours") * 3_600 + units(timer, "minutes") * 60 + units(timer, "seconds");
            return at(now.plusSeconds(wait)).offer(lore.size() - 1, prices);
        }
        return List.of();
    }

    private static long units(Matcher timer, String unit) {
        return timer.group(unit) == null ? 0 : Long.parseLong(timer.group(unit));
    }

    /** What he asks, and whether the Auction House is cheaper. A profile without trading only sees his price. */
    private List<MenuLine> offer(int after, Prices prices) {
        var lines = new ArrayList<TooltipLine>();
        lines.add(new TooltipLine("", TooltipLine.GRAY));
        lines.add(new TooltipLine("Legendary " + label, TooltipLine.GOLD));
        lines.add(new TooltipLine(Format.shortNumber(coins) + " coins + "
                + String.format(Locale.US, "%,d ", amount) + itemName, TooltipLine.GRAY));
        if (prices.valuation() == Valuation.MARKET) {
            var each = prices.bazaarBuy(item);
            double total = each.isPresent() ? coins + each.getAsDouble() * amount : 0;
            if (total > 0) lines.add(new TooltipLine("With the items: " + Format.shortNumber(total), TooltipLine.GRAY));
            // Rarity index 4 is Legendary. The cheapest listing can be of any level, like the pet he sells at level 1.
            var auction = prices.lowestBin(name() + ";4");
            if (auction.isPresent()) {
                lines.add(new TooltipLine("Auction House: from " + Format.shortNumber(auction.getAsDouble()),
                        auction.getAsDouble() < total ? TooltipLine.GREEN : TooltipLine.GRAY));
            }
        }
        return lines.stream().map(line -> new MenuLine(after, line)).toList();
    }
}
