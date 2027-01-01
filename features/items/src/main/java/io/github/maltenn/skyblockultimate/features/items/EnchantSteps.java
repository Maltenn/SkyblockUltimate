package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.PartPrice;
import io.github.maltenn.skyblockultimate.api.estimate.UpgradeTable;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.features.items.EnchantBooks.Book;
import io.github.maltenn.skyblockultimate.features.items.EnchantBooks.Choice;
import io.github.maltenn.skyblockultimate.features.items.MissingUpgrades.Kind;
import io.github.maltenn.skyblockultimate.features.items.MissingUpgrades.Missing;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The next level of every enchantment on an item and the first level of those it lacks, each the cheapest way
 * the Bazaar offers today: the book itself, lower books combined, or one more book of the level it has.
 *
 * @param steps what a book or an item adds
 * @param table what the Enchantment Table still gives, for experience only
 */
record EnchantSteps(List<Missing> steps, List<String> table) {
    /** An item that raises an enchantment by the one level no book reaches. */
    private record Cap(int level, String item, String name) {
    }

    /** From the items' own descriptions, "Requires Critical VI!". */
    private static final Map<String, Cap> CAPS = Map.ofEntries(
            Map.entry("critical", new Cap(7, "POINTY_EYE", "Pointy Eye")),
            Map.entry("smite", new Cap(7, "SEVERED_HAND", "Severed Hand")),
            Map.entry("ender_slayer", new Cap(7, "ENDSTONE_IDOL", "End Stone Idol")),
            Map.entry("bane_of_arthropods", new Cap(7, "ENSNARED_SNAIL", "Ensnared Snail")),
            Map.entry("venomous", new Cap(7, "FATEFUL_STINGER", "Fateful Stinger")),
            Map.entry("scavenger", new Cap(6, "GOLDEN_BOUNTY", "Golden Bounty")),
            Map.entry("thorns", new Cap(4, "PRICKLY_CREEPER", "Prickly Creeper")),
            Map.entry("pesterminator", new Cap(6, "PESTHUNTING_GUIDE", "Pesthunting guide")),
            Map.entry("scuba", new Cap(6, "VIBRANT_CORAL", "Vibrant Coral")),
            Map.entry("luck_of_the_sea", new Cap(7, "GOLD_BOTTLE_CAP", "Gold Bottle Cap")),
            Map.entry("piscary", new Cap(7, "TROUBLED_BUBBLE", "Troubled Bubble")),
            Map.entry("frail", new Cap(7, "SEVERED_PINCER", "Severed Pincer")),
            Map.entry("spiked_hook", new Cap(7, "OCTOPUS_TENDRIL", "Octopus Tendril")),
            Map.entry("charm", new Cap(6, "CHAIN_END_TIMES", "Chain of the End Times")));

    private static final Map<String, String[]> KEYS = new ConcurrentHashMap<>();

    /** enchant_jobs.tsv: the job a book is for. */
    private static final class Jobs {
        static final Map<String, String> OF = new java.util.HashMap<>();

        static {
            for (String line : UpgradeTable.resource("enchant_jobs.tsv")) {
                String[] c = line.split("\t", -1);
                OF.put(c[0], c[1]);
            }
        }
    }

    private static final java.util.Set<String> FIGHTS = java.util.Set.of("SWORD", "LONGSWORD", "BOW", "GAUNTLET");

    /** The Turbo book of the crop a tool is made for, by a part of the tool's id. Other tools farm any crop. */
    private static final Map<String, String> CROPS = Map.ofEntries(
            Map.entry("HOE_WHEAT", "turbo_wheat"), Map.entry("HOE_CARROT", "turbo_carrot"),
            Map.entry("HOE_POTATO", "turbo_potato"), Map.entry("HOE_CANE", "turbo_cane"),
            Map.entry("HOE_WARTS", "turbo_warts"), Map.entry("HOE_WILD_ROSE", "turbo_rose"),
            Map.entry("MELON_DICER", "turbo_melon"), Map.entry("PUMPKIN_DICER", "turbo_pumpkin"),
            Map.entry("COCO_CHOPPER", "turbo_coco"), Map.entry("CACTUS_KNIFE", "turbo_cactus"),
            Map.entry("FUNGI_CUTTER", "turbo_mushrooms"));

    /**
     * Whether a book is worth naming on this piece.
     *
     * @param lacking whether the piece has no level of it yet
     */
    private static boolean fits(Book book, SkyblockItem item, String type, boolean lacking) {
        String job = Jobs.OF.get(book.id());
        if (job == null) return true;
        if (job.equals("fight")) return FIGHTS.contains(type);
        return !lacking || job.equals(ReforgeJobs.job(item));
    }

    /** @param how what to buy when it is not the book of that level */
    private record Offer(String part, long count, double coins, String how) {
    }

    static EnchantSteps of(SkyblockItem item, String type, Prices prices) {
        return of(item, type, prices, UpgradeWorth.of(item, type));
    }

    static EnchantSteps of(SkyblockItem item, String type, Prices prices, UpgradeWorth worth) {
        List<Missing> steps = new ArrayList<>();
        List<String> table = new ArrayList<>();
        var books = EnchantBooks.load();
        item.enchantments().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
            Book book = books.find(entry.getKey()).orElse(null);
            // Neither the table nor the Bazaar has it any more, or it grows by use.
            if (book == null || book.table() + book.bazaar() == 0 || !book.types().contains(type)
                    || EnchantTable.MILESTONES.containsKey(book.id())) {
                return;
            }
            int level = entry.getValue();
            // What moves the player gains nothing from what hits harder, not even for free.
            if (level < book.table() && worth.utility() && !useful(book, level, book.table(), worth)) return;
            if (level < book.table()) table.add(book.name() + " " + Format.roman(book.table()));
            else if (level < top(book) && fits(book, item, type, false)) steps.add(next(book, level, worth, prices));
        });
        for (Choice open : books.open(item, type)) {
            List<Book> wanted = new ArrayList<>(open.books().size());
            boolean fromTable = false;
            boolean turbo = true;
            for (Book book : open.books()) {
                if (book.table() <= 0 && !fits(book, item, type, true)) continue;
                wanted.add(book);
                fromTable |= book.table() > 0;
                turbo &= book.id().startsWith("turbo_");
            }
            if (wanted.isEmpty()) continue;
            Choice choice = wanted.size() == open.books().size() ? open : new Choice(wanted);
            if (choice.books().getFirst().ultimate()) {
                steps.add(new Missing("An ultimate enchantment", OptionalDouble.empty(), Kind.CHOICE, Map.of(), ""));
            } else if (fromTable) {
                if (!worth.utility() || choice.books().stream().anyMatch(book -> useful(book, 0, book.table(), worth))) {
                    table.add(choice.label());
                }
            } else if (turbo) {
                steps.add(turbo(open, item, worth, prices));
            } else {
                steps.add(first(choice, worth, prices));
            }
        }
        return new EnchantSteps(steps, table);
    }

    /**
     * The first level of the ultimate enchantments worth a thought on a piece without one: the most for the coins, and
     * the one that does most.
     */
    static List<Missing> ultimates(SkyblockItem item, String type, Prices prices, UpgradeWorth worth) {
        List<Missing> out = new ArrayList<>();
        for (Choice open : EnchantBooks.load().open(item, type)) {
            if (!open.books().getFirst().ultimate()) continue;
            for (Book book : open.books()) {
                // One For All takes every other enchantment off, which nobody wants on a finished weapon.
                if (book.id().equals("ultimate_one_for_all")) continue;
                Missing step = first(new Choice(List.of(book)), worth, prices);
                if (step.gain().filter(UpgradeWorth.Gain::useful).isPresent()) out.add(step);
            }
        }
        boolean market = prices.valuation() == Valuation.MARKET;
        out.removeIf(step -> step.poor(market) || market && step.coins().isEmpty());
        double most = out.stream().mapToDouble(step -> step.gain().orElseThrow().percent()).max().orElse(0);
        // What does next to nothing against another one is in its way, however cheap it is.
        out.removeIf(step -> step.gain().orElseThrow().percent() < most / 5);
        out.sort(java.util.Comparator.comparingDouble(step -> -step.value(market)));
        if (out.size() < 2) return out;
        Missing first = out.getFirst();
        Missing best = out.stream().max(java.util.Comparator.comparingDouble(step -> step.gain().orElseThrow().percent())).orElseThrow();
        return first == best ? List.of(first) : List.of(first, best);
    }

    /** What the Enchantment Table alone still adds that is of use, by the name of the book. */
    static Map<String, UpgradeWorth.Gain> fromTable(SkyblockItem item, String type, UpgradeWorth worth) {
        var out = new java.util.LinkedHashMap<String, UpgradeWorth.Gain>();
        var books = EnchantBooks.load();
        item.enchantments().forEach((id, level) -> books.find(id).filter(book -> level < book.table() && book.types().contains(type))
                .ifPresent(book -> table(book, level, worth, out)));
        for (Choice open : books.open(item, type)) {
            open.books().stream().filter(book -> book.table() > 0).max(java.util.Comparator.comparingDouble(book ->
                    worth.book(book.id(), 0, book.table()).map(UpgradeWorth.Gain::percent).orElse(0.0)))
                    .ifPresent(book -> table(book, 0, worth, out));
        }
        return out;
    }

    private static void table(Book book, int level, UpgradeWorth worth,
                              Map<String, UpgradeWorth.Gain> out) {
        worth.book(book.id(), level, book.table()).filter(UpgradeWorth.Gain::useful)
                .ifPresent(gain -> out.put(book.name() + " " + Format.roman(book.table()), gain));
    }

    private static boolean useful(Book book, int from, int to, UpgradeWorth worth) {
        return worth.book(book.id(), from, to).filter(UpgradeWorth.Gain::useful).isPresent();
    }

    /** The Bazaar's names of a book by level. The tooltip asks for them on every new hover. */
    private static String[] keys(Book book) {
        return KEYS.computeIfAbsent(book.id(), id -> {
            String[] keys = new String[12];
            for (int level = 0; level < keys.length; level++) {
                keys[level] = "ENCHANTMENT_" + id.toUpperCase(Locale.ROOT) + "_" + level;
            }
            return keys;
        });
    }

    static int top(Book book) {
        Cap cap = CAPS.get(book.id());
        return cap == null ? book.top() : Math.max(book.top(), cap.level());
    }

    private static Missing next(Book book, int level, UpgradeWorth worth, Prices prices) {
        Missing step = next(book, level, prices);
        return step.worth(worth.book(book.id(), level, stepLevel(step, book, level)));
    }

    /** Where nobody sells the next level, the step goes to the first one that is sold. */
    private static int stepLevel(Missing step, Book book, int level) {
        for (int to = level + 1; to <= top(book); to++) {
            if (step.label().equals(book.name() + " " + Format.roman(to))) return to;
        }
        return level + 1;
    }

    /** For planning past the next level, compare a direct purchase with the route through the previous level. */
    static Missing direct(Book book, int level, Prices prices) {
        Offer offer = book(book, level, prices);
        return offer == null ? new Missing(book.name() + " " + Format.roman(level), OptionalDouble.empty(), Kind.STEP,
                Map.of(), "") : missing(book, level, offer);
    }

    static Missing next(Book book, int level, Prices prices) {
        if (prices.valuation() == Valuation.NPC) {
            // No market to compare ways on: the book of the next level, or the item that stands for it.
            String part = keys(book)[level + 1];
            Cap cap = CAPS.get(book.id());
            if (cap != null && cap.level() == level + 1) part = cap.item();
            return new Missing(book.name() + " " + Format.roman(level + 1), OptionalDouble.empty(), Kind.STEP,
                    Map.of(part, 1L), "");
        }
        for (int to = level + 1; to <= top(book); to++) {
            Offer best = book(book, to, prices);
            if (to == level + 1) {
                best = cheaper(best, cap(book, to, prices));
                // The item holds one book of its level already: an equal one makes the next.
                if (EnchantTable.combines(book.id(), level)) {
                    Offer equal = book(book, level, prices);
                    if (equal != null) best = cheaper(best, new Offer(equal.part(), equal.count(), equal.coins(),
                            equal.how().isEmpty() ? books(1, level) : equal.how()));
                }
            }
            // Some levels are never offered. A higher book works as well.
            if (best != null) return missing(book, to, best);
        }
        return new Missing(book.name() + " " + Format.roman(level + 1), OptionalDouble.empty(), Kind.STEP, Map.of(), "");
    }

    private static Missing missing(Book book, int level, Offer offer) {
        return new Missing(book.name() + " " + Format.roman(level), OptionalDouble.of(offer.coins()), Kind.STEP,
                Map.of(offer.part(), offer.count()), offer.how());
    }

    /** One book of this level, bought whole or as lower ones. {@code null} when nobody offers either. */
    private static Offer book(Book book, int level, Prices prices) {
        String[] keys = keys(book);
        var direct = offer(keys[level], prices);
        Offer whole = direct.isPresent() ? new Offer(keys[level], 1, direct.getAsDouble(), "") : null;
        // Below it nothing combines, so there is no way to compare.
        if (!EnchantTable.combines(book.id(), level - 1)) return whole;
        var route = BookRoutes.buy(new BookRoutes.Book(book.id().toUpperCase(Locale.ROOT), level), prices, 0, 0).orElse(null);
        return route == null ? whole : cheaper(whole, new Offer(keys[route.from()], route.copies(),
                route.cost(), books(route.copies(), route.from())));
    }

    /** Only an offer is a price to buy at: a buy order nobody answers can stand at one coin. */
    private static OptionalDouble offer(String key, Prices prices) {
        var price = prices.bazaarBuy(key);
        return price.orElse(0) > 0 ? price : OptionalDouble.empty();
    }

    private static Offer cap(Book book, int level, Prices prices) {
        String part = "";
        String name = "";
        Cap cap = CAPS.get(book.id());
        if (cap != null && cap.level() == level) {
            part = cap.item();
            name = cap.name();
        } else if (book.id().startsWith("turbo_") && level >= 6) {
            part = level == 6 ? "TURBO_GOURD" : "ENCHANTED_TURBO_GOURD";
            name = level == 6 ? "Turbo Gourd" : "Enchanted Turbo Gourd";
        }
        var price = PartPrice.of(part, prices).coins();
        return price.isEmpty() ? null : new Offer(part, 1, price.getAsDouble(), name);
    }

    private static Offer cheaper(Offer one, Offer other) {
        if (one == null || other == null) return one == null ? other : one;
        return other.coins() < one.coins() ? other : one;
    }

    private static String books(long count, int level) {
        return count + " " + Format.roman(level) + (count == 1 ? " book" : " books");
    }

    /**
     * A tool takes one Turbo book, and only the one of the crop it cuts does anything. The cheapest of all of them
     * is a book for another crop, so without a known crop there is no price and nothing to put on the shopping list.
     */
    private static Missing turbo(Choice choice, SkyblockItem item, UpgradeWorth worth, Prices prices) {
        for (var crop : CROPS.entrySet()) {
            if (!item.id().contains(crop.getKey())) continue;
            var own = choice.books().stream().filter(book -> book.id().equals(crop.getValue())).toList();
            if (!own.isEmpty()) return first(new Choice(own), worth, prices);
        }
        return new Missing("The Turbo book of your crop", OptionalDouble.empty(), Kind.STEP, Map.of(), "");
    }

    /**
     * The first level of the one that gives most for its price, by name. Where none can be rated, the cheapest of them.
     * A book nobody offers is left unpriced.
     */
    private static Missing first(Choice choice, UpgradeWorth worth, Prices prices) {
        List<Missing> each = new ArrayList<>(choice.books().size());
        for (Book book : choice.books()) {
            Missing step = cheapest(choice.books().size() == 1 ? choice : new Choice(List.of(book)), prices);
            int level = Math.max(1, book.bazaar());
            for (String part : step.parts().keySet()) level = Integer.parseInt(part.substring(part.lastIndexOf('_') + 1));
            step = step.worth(worth.book(book.id(), 0, level));
            if (step.gain().isEmpty()) return cheapest(choice, prices);
            each.add(step);
        }
        boolean market = prices.valuation() == Valuation.MARKET;
        Missing best = each.stream().max(java.util.Comparator.comparing((Missing step) -> step.gain().orElseThrow().useful())
                .thenComparingDouble(step -> step.value(market))).orElseThrow();
        return best.kind() == Kind.FROM ? best.as(Kind.STEP) : best;
    }

    private static Missing cheapest(Choice choice, Prices prices) {
        Offer best = null;
        for (Book book : choice.books()) {
            for (int level = Math.max(1, book.bazaar()); level <= book.top(); level++) {
                String key = keys(book)[level];
                var price = offer(key, prices);
                if (price.isEmpty()) continue;
                best = cheaper(best, new Offer(key, 1, price.getAsDouble(), ""));
                break;
            }
        }
        String label = Character.toUpperCase(choice.label().charAt(0)) + choice.label().substring(1);
        return best == null ? new Missing(label, OptionalDouble.empty(), Kind.STEP, Map.of(), "")
                : new Missing(label, OptionalDouble.of(best.coins()), Kind.FROM,
                        Map.of(best.part(), best.count()), "");
    }
}
