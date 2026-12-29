package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.ProductNames;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.util.*;
import java.util.stream.Collectors;

record ShoppingListBook(List<Goal> goals, List<String> errors) {
    record Goal(String key, long amount) {}

    /** What the list holds. The craft plan and the buy list had 12 each before they became one. */
    static final int MOST = 2 * PinList.MOST;

    // Protect recipe ID punctuation from the target and quantity separators in PinList.
    static String targetKey(String key) {
        return key.replace(";", "~").replace(":", "%3A");
    }

    /** The item id a list entry stands for when its text is no item name. */
    static String keyOf(String query) {
        return query.toUpperCase(Locale.ROOT).replace(' ', '_').replace("~", ";").replace("%3A", ":");
    }

    static String encode(String text) {
        return PinList.parse(text, MOST).pins().stream().map(p -> p.query() + ":" + p.goal().orElse(1))
                .collect(Collectors.joining("; "));
    }

    /** The list with this item taken off, or added once. Empty when it is full. */
    static Optional<PinList.Toggled> toggle(String text, String key, String name, long amount) {
        var next = PinList.toggle(text, targetKey(key), name, MOST);
        return amount <= 1 ? next : next.map(n -> n.pinned() ? new PinList.Toggled(n.text() + ":" + amount, true) : n);
    }

    /**
     * The list with a listed item's amount changed, in its place. Empty when the item is not listed or holds that
     * amount already, so the caller toggles as before.
     */
    static Optional<String> resize(String text, String key, String name, long amount) {
        var parts = new ArrayList<String>();
        boolean changed = false, placed = false;
        for (var pin : PinList.parse(text, MOST).pins()) {
            boolean match = pin.query().equalsIgnoreCase(targetKey(key)) || pin.query().equalsIgnoreCase(name);
            if (match && pin.goal().orElse(1) != amount) changed = true;
            // Listed by id and by name as well: one entry holds the amount, or it would count twice.
            if (match && placed) continue;
            placed |= match;
            parts.add(pin.query() + ":" + (match ? amount : pin.goal().orElse(1)));
        }
        return changed ? Optional.of(String.join("; ", parts)) : Optional.empty();
    }

    /**
     * The list with this many more of an item, or fewer: at none it leaves the list. Empty when the list is full.
     */
    static Optional<String> adjust(String text, String key, String name, long change) {
        long have = amount(text, key, name);
        long next = have + change;
        if (have == 0 && next <= 0) return Optional.of(text);
        if (have == 0 || next <= 0) return toggle(text, key, name, next).map(PinList.Toggled::text);
        return Optional.of(resize(text, key, name, next).orElse(text));
    }

    /** How many of an item the list asks for, by id or by name. */
    static long amount(String text, String key, String name) {
        long have = 0;
        for (var pin : PinList.parse(text, MOST).pins()) {
            if (pin.query().equalsIgnoreCase(targetKey(key)) || pin.query().equalsIgnoreCase(name)) have += pin.goal().orElse(1);
        }
        return have;
    }

    static boolean lists(String text, String key, String name) {
        return PinList.parse(text, MOST).pins().stream()
                .anyMatch(p -> p.query().equalsIgnoreCase(targetKey(key)) || p.query().equalsIgnoreCase(name));
    }

    private static final String JOINED = "plans", DONE = "joined";

    /**
     * The profile's list with the targets of the old craft plan, which was one for all profiles. Each profile gets them
     * once: what the player takes off afterwards stays off. An item on both lists adds up, as it did before.
     */
    static String join(Tracker tracker, String text, String plans) {
        if (plans.isBlank()) return text;
        String mark = tracker.label(JOINED).orElse("");
        if (mark.equals(DONE)) return text;
        // The mark was damaged, so they may be on the list already.
        boolean again = !mark.isEmpty();
        var amounts = new LinkedHashMap<String, Long>();
        var written = new HashMap<String, String>();
        for (var pin : PinList.parse(text, MOST).pins()) {
            String key = keyOf(pin.query());
            written.put(key, pin.query());
            amounts.merge(key, pin.goal().orElse(1), CraftPlanner::add);
        }
        for (var pin : PinList.parse(plans).pins()) {
            String key = keyOf(pin.query());
            written.putIfAbsent(key, pin.query());
            long more = pin.goal().orElse(1);
            amounts.merge(key, more, (have, add) -> again ? have : CraftPlanner.add(have, add));
        }
        return amounts.entrySet().stream().map(e -> written.get(e.getKey()) + ":" + e.getValue()).collect(Collectors.joining("; "));
    }

    static void joined(Tracker tracker) {
        tracker.setLabel(JOINED, DONE);
    }

    static String restore(Tracker tracker) {
        return tracker.label("targets").orElse("");
    }

    static void save(Tracker tracker, String text) {
        tracker.setLabel("targets", encode(text));
    }

    static String ready(List<ShoppingListPlan.Target> targets) {
        return targets.stream().filter(ShoppingListPlan.Target::ready).map(t -> t.goal().key() + ":" + t.goal().amount())
                .collect(Collectors.joining(";"));
    }

    static ShoppingListBook resolve(String text, Prices prices, Recipes recipes) {
        var amounts = new LinkedHashMap<String, Long>();
        var errors = new LinkedHashSet<String>();
        for (var pin : PinList.parse(text, MOST).pins()) {
            String query = pin.query();
            String id = keyOf(query);
            String key = prices.idForName(query).orElseGet(() -> {
                if (!recipes.producing(id).isEmpty() || prices.nameForId(id).isPresent()
                        || prices.bazaarBuy(id).isPresent() || prices.lowestBin(id).isPresent()
                        || prices.bazaarSell(id).isPresent() || prices.bazaarBook(id).isPresent()
                        || !recipes.using(id).isEmpty()) return id;
                return null;
            });
            if (key == null) errors.add("No item called \"" + query + "\"");
            else if (amounts.size() < MOST || amounts.containsKey(key)) {
                try {
                    amounts.merge(key, pin.goal().orElse(1), Math::addExact);
                } catch (ArithmeticException overflow) {
                    errors.add(query + ": amount too large");
                }
            } else errors.add("Only the first " + MOST + " items count");
        }
        var goals = amounts.entrySet().stream().map(e -> new Goal(e.getKey(), e.getValue())).toList();
        return new ShoppingListBook(goals, List.copyOf(errors));
    }

    static String name(Prices prices, String key) {
        return prices.nameForId(key).orElseGet(() -> {
            if (key.startsWith("SHARD_")) return ProductNames.shardName(key);
            var words = new StringJoiner(" ");
            for (String word : key.split("_")) {
                if (!word.isEmpty()) words.add(word.charAt(0) + word.substring(1).toLowerCase(Locale.ROOT));
            }
            return words.toString();
        });
    }
}
