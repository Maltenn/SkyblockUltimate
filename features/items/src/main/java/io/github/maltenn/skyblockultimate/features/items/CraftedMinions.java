package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.ProgressPatterns;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;

record CraftedMinions(Map<String, Icon> icons, int pages, Set<Integer> seen, Stated stated) {
    // Unique-craft thresholds from docs/game/economy-minions.md, excluding profile upgrades. 700 is from the
    // live recording of 2026-12-14 ("Craft 32 more" at 668); what follows it is not known.
    private static final int[] MILESTONES = {0, 5, 15, 30, 50, 75, 100, 125, 150, 175, 200,
            225, 250, 275, 300, 350, 400, 450, 500, 550, 600, 650, 700};
    static final CraftedMinions EMPTY = new CraftedMinions(Map.of(), 0, Set.of());

    /**
     * What the menu's own head says, on every page: all unique crafts and how many the next slot still takes.
     * -1 where a line is missing. Not saved: it is read again with the menu.
     */
    record Stated(int crafts, int left) {
        static final Stated NONE = new Stated(-1, -1);

        Stated or(Stated other) {
            return crafts >= 0 ? this : other;
        }
    }

    CraftedMinions(Map<String, Icon> icons, int pages, Set<Integer> seen) {
        this(icons, pages, seen, Stated.NONE);
    }

    record Icon(String name, SortedSet<Integer> crafted, SortedSet<Integer> listed) {
        Icon {
            crafted = Collections.unmodifiableSortedSet(new TreeSet<>(crafted));
            listed = Collections.unmodifiableSortedSet(new TreeSet<>(listed));
        }

        int highest() {
            return crafted.isEmpty() ? 0 : crafted.last();
        }

        int maxListed() {
            return listed.last();
        }

        OptionalInt next() {
            return listed.stream().filter(t -> !crafted.contains(t)).mapToInt(Integer::intValue).findFirst();
        }

        Icon merge(Icon other) {
            var known = new TreeSet<>(crafted);
            known.addAll(other.crafted);
            var all = new TreeSet<>(listed);
            all.addAll(other.listed);
            return new Icon(name, known, all);
        }
    }

    record Page(int number, int pages, Map<Integer, Icon> icons, Stated stated) {
        Page(int number, int pages, Map<Integer, Icon> icons) {
            this(number, pages, icons, Stated.NONE);
        }
    }
    record Milestone(int at, int remaining) {}

    static Page read(Menu menu) {
        Map<Integer, Icon> icons = new LinkedHashMap<>();
        if (!menu.type().equals("crafted_minions")) return new Page(0, 0, Map.of());
        int page = 1;
        int pages = 1;
        String title = menu.title();
        int start = title.indexOf('(');
        if (start >= 0) {
            int slash = title.indexOf('/');
            int end = title.indexOf(')');
            if (slash <= start + 1 || end <= slash) return new Page(0, 0, Map.of());
            long n = MinionPatterns.number(title.substring(start + 1, slash));
            long total = MinionPatterns.number(title.substring(slash + 1, end));
            if (n < 1 || n > total || total > Integer.MAX_VALUE) return new Page(0, 0, Map.of());
            page = (int) n;
            pages = (int) total;
        }
        int crafts = -1, left = -1;
        for (var item : menu.items()) {
            var listed = new TreeSet<Integer>();
            var crafted = new TreeSet<Integer>();
            for (String line : item.lore()) {
                var match = MinionPatterns.TIER.compiled().matcher(line);
                if (!match.matches()) {
                    if (line.startsWith("Craft")) {
                        var total = ProgressPatterns.CRAFTED.compiled().matcher(line);
                        if (total.matches()) crafts = (int) Math.min(100_000, MinionPatterns.number(total.group("crafted")));
                        var more = MinionPatterns.MORE.compiled().matcher(line);
                        if (more.matches()) left = (int) Math.min(100_000, MinionPatterns.number(more.group("left")));
                    }
                    continue;
                }
                int tier = MinionPatterns.tier(match.group("tier"));
                listed.add(tier);
                if ("✔✓".contains(match.group("mark"))) crafted.add(tier);
            }
            if (!listed.isEmpty() && !item.name().isBlank()) {
                icons.put(item.slot(), new Icon(item.name(), crafted, listed));
            }
        }
        return new Page(page, pages, Collections.unmodifiableMap(icons), crafts < 0 ? Stated.NONE : new Stated(crafts, left));
    }

    CraftedMinions merge(Page page) {
        var visited = pages == page.pages ? new HashSet<>(seen) : new HashSet<Integer>();
        if (!page.icons.isEmpty()) visited.add(page.number);
        return merge(page.icons.values(), page.pages, Set.copyOf(visited), page.stated);
    }

    CraftedMinions merge(CraftedMinions session) {
        return merge(session.icons.values(), session.pages, session.seen, session.stated);
    }

    private CraftedMinions merge(Iterable<Icon> incoming, int total, Set<Integer> visited, Stated said) {
        var merged = new LinkedHashMap<>(icons);
        for (Icon icon : incoming) merged.merge(icon.name, icon, Icon::merge);
        return new CraftedMinions(Collections.unmodifiableMap(merged), total, visited, said.or(stated));
    }

    /** With a total read earlier, for as long as this book has not seen the menu's head itself. */
    CraftedMinions known(int crafts) {
        return new CraftedMinions(icons, pages, seen, stated.or(new Stated(crafts, -1)));
    }

    boolean complete() {
        return pages > 0 && seen.size() == pages;
    }

    /** The menu's own count where it was read, else the ticks counted on the pages seen. */
    int uniqueCrafts() {
        return Math.max(stated.crafts, icons.values().stream().mapToInt(icon -> icon.crafted.size()).sum());
    }

    /** Whether {@link #uniqueCrafts()} is the whole count and not only the pages seen. */
    boolean counted() {
        return stated.crafts >= 0 || complete();
    }

    /** The next slot as the menu says it, else from the table. */
    Optional<Milestone> nextSlot() {
        int unique = uniqueCrafts();
        if (stated.left > 0) return Optional.of(new Milestone(unique + stated.left, stated.left));
        return nextSlot(unique);
    }

    /** Slots this many crafts have brought, beside the five everybody starts with. */
    static int slots(int unique) {
        int slots = 0;
        for (int at : MILESTONES) if (at > 0 && at <= unique) slots++;
        return slots;
    }

    static Optional<Milestone> nextSlot(int unique) {
        for (int at : MILESTONES) if (at > unique) return Optional.of(new Milestone(at, at - unique));
        return Optional.empty();
    }
}
