package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.OptionalLong;

/** The panels beside the Carnival's perk menus. */
final class PerkCard {
    /** Perks named to buy next. More would only repeat the shop. */
    static final int BUYS = 3;
    private static final String[] ROMAN = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};

    /** A shop and the seconds until its perks count: 0 now, {@link Long#MAX_VALUE} when no date is known. */
    record Upcoming(PerkShops.Shop shop, long seconds) {}

    private record Buy(String name, long cost) {}

    private PerkCard() {}

    static Element shop(PerkShops.Page page, OptionalLong owned, long perGame) {
        var rows = new ArrayList<Element>();
        long total = 0;
        boolean open = false;
        for (var seen : page.perks()) {
            var costs = page.shop().perks().stream().filter(p -> p.name().equals(seen.name())).findFirst()
                    .map(PerkShops.Perk::costs).orElse(List.of());
            long left = seen.left(costs);
            if (left == 0) continue;
            total += left;
            open |= seen.open();
            long next = seen.next() > 0 ? seen.next() : costs.get(seen.level());
            String more = seen.open() ? "+" : "";
            rows.add(Ui.row(seen.name() + " " + seen.level() + (seen.open() ? "" : "/" + costs.size()),
                    next == left ? number(next) + more : number(next) + " of " + number(left) + more,
                    owned.isPresent() && next <= owned.getAsLong() ? Tone.SUCCESS : Tone.NEUTRAL));
        }
        if (rows.isEmpty()) rows.add(Ui.row("All perks", "Done", Tone.SUCCESS));
        else rows.add(missing(total, open, owned, perGame));
        return card(page.shop().name(), owned, rows);
    }

    static Element overview(PerkShops.Book book, List<Upcoming> shops, long perGame) {
        var rows = new ArrayList<Element>();
        long total = 0;
        int done = 0;
        boolean unread = false;
        for (var next : shops) {
            var left = book.left(next.shop());
            if (left.isEmpty()) {
                unread = true;
                rows.add(Ui.hint(next.shop().name() + ": open once"));
            } else if (left.getAsLong() == 0) {
                done++;
            } else {
                total += left.getAsLong();
                rows.add(Ui.row(next.shop().name(), when(next.seconds()) + number(left.getAsLong())));
            }
        }
        if (done == shops.size()) return card("Carnival perks", book.owned(), List.of(Ui.row("All shops", "Done", Tone.SUCCESS)));
        if (done > 0) rows.add(Ui.hint(done == 1 ? "1 shop done" : done + " shops done"));
        for (var buy : buys(book, shops)) rows.add(Ui.row("Buy " + buy.name(), number(buy.cost()), Tone.SUCCESS));
        if (total > 0) rows.add(missing(total, unread, book.owned(), perGame));
        return card("Carnival perks", book.owned(), rows);
    }

    /** Tiers this dear give 2 SkyBlock XP like the first ones, so every cheaper one of a known shop comes before them. */
    private static final int DEAR = 1000;

    /** What the tokens buy right now: the shop whose event comes first, its cheapest tier first. */
    private static List<Buy> buys(PerkShops.Book book, List<Upcoming> shops) {
        var buys = new ArrayList<Buy>();
        long tokens = book.owned().orElse(0);
        boolean cheap = shops.stream().anyMatch(next -> book.levels(next.shop()).filter(levels -> cheap(next.shop(), levels)).isPresent());
        for (var next : shops) {
            var known = book.levels(next.shop());
            if (known.isEmpty()) continue;
            var levels = new ArrayList<>(known.get());
            while (buys.size() < BUYS) {
                int best = -1;
                for (int i = 0; i < levels.size(); i++) {
                    var costs = next.shop().perks().get(i).costs();
                    if (levels.get(i) >= costs.size()) continue;
                    if (best < 0 || costs.get(levels.get(i)) < next.shop().perks().get(best).costs().get(levels.get(best))) best = i;
                }
                if (best < 0) break;
                var perk = next.shop().perks().get(best);
                int level = levels.get(best);
                if (perk.costs().get(level) > tokens || cheap && perk.costs().get(level) >= DEAR) break;
                tokens -= perk.costs().get(level);
                buys.add(new Buy(perk.name() + " " + ROMAN[level], perk.costs().get(level)));
                levels.set(best, level + 1);
            }
        }
        return buys;
    }

    private static boolean cheap(PerkShops.Shop shop, List<Integer> levels) {
        for (int i = 0; i < levels.size(); i++) {
            var costs = shop.perks().get(i).costs();
            if (levels.get(i) < costs.size() && costs.get(levels.get(i)) < DEAR) return true;
        }
        return false;
    }

    private static Element missing(long total, boolean open, OptionalLong owned, long perGame) {
        String more = open ? "+" : "";
        if (owned.isEmpty()) return Ui.row("In all", number(total) + more);
        long missing = total - owned.getAsLong();
        if (missing <= 0) return Ui.row("Missing", open ? "Open the other shops" : "Nothing", open ? Tone.NEUTRAL : Tone.SUCCESS);
        String games = perGame > 0 ? " · ~" + number((missing + perGame - 1) / perGame) + " games" : "";
        return Ui.row("Missing", number(missing) + more + games);
    }

    private static Element card(String title, OptionalLong owned, List<Element> rows) {
        var tokens = owned.isPresent() ? Ui.value(number(owned.getAsLong())) : Element.EMPTY;
        return Ui.card(Ui.header(title, tokens), rows);
    }

    private static String when(long wait) {
        if (wait == Long.MAX_VALUE) return "";
        return (wait == 0 ? "now" : "in " + SkyblockCalendar.countdown(Duration.ofSeconds(wait))) + " · ";
    }

    private static String number(long value) {
        return String.format(Locale.US, "%,d", value);
    }
}
