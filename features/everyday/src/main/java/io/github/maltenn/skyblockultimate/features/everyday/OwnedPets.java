package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.PetPatterns;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;

/**
 * The names in the Pets menu, from its pages of the last minutes. A pet can be added, sold or given to Kat without a word,
 * so an older look proves nothing. A name once read stays until then: the slot of a clicked pet is empty for a moment.
 */
final class OwnedPets {
    static final long FRESH_MILLIS = 10 * 60_000;

    private final Map<Integer, Set<String>> pages = new HashMap<>();
    private final Set<String> names = new HashSet<>();
    private int total;
    private String order = "";
    private long since;

    void read(Menu menu, long now) {
        if (!menu.type().equals("pets")) return;
        Matcher title = PetPatterns.PAGE.compiled().matcher(menu.title().strip());
        // A search says nothing about the pets it leaves out.
        if (!title.matches()) return;
        String page = title.group("page") != null ? title.group("page") : title.group("tail");
        String all = title.group("pages") != null ? title.group("pages") : title.group("tails");
        int count = all == null ? 1 : Integer.parseInt(all);
        // Another order puts other pets on each page.
        String sorted = menu.items().stream().filter(item -> item.name().strip().equals("Sort"))
                .flatMap(item -> item.lore().stream()).map(String::strip).filter(line -> line.startsWith("▶")).findFirst().orElse("");
        var here = new HashSet<String>();
        var found = new HashSet<String>();
        for (var item : menu.items()) {
            Matcher label = PetPatterns.LABEL.compiled().matcher(item.name().strip());
            if (!label.matches()) continue;
            here.add(item.slot() + item.name());
            found.add(label.group("name").toLowerCase(Locale.ROOT));
        }
        // An opening menu has no items yet.
        if (here.isEmpty() || sorted.isEmpty()) return;
        if (count != total || !sorted.equals(order) || now - since > FRESH_MILLIS || now < since) {
            pages.clear();
            names.clear();
            total = count;
            order = sorted;
            since = now;
        }
        names.addAll(found);
        int number = page == null ? 1 : Integer.parseInt(page);
        // For a moment after a page turn the items are still those of the page before.
        boolean other = pages.entrySet().stream().anyMatch(entry -> entry.getKey() != number && entry.getValue().equals(here));
        if (!other) pages.put(number, here);
    }

    /** It is out, so the player has it, also when it was added after the last look. */
    void out(String pet) {
        names.add(pet.toLowerCase(Locale.ROOT));
    }

    /** True only when every page was read lately and none had this pet. */
    boolean lacks(String pet, long now) {
        return total > 0 && pages.size() == total && now >= since && now - since <= FRESH_MILLIS
                && !names.contains(pet.toLowerCase(Locale.ROOT));
    }
}
