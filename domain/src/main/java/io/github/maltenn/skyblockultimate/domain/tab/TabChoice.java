package io.github.maltenn.skyblockultimate.domain.tab;

import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.StringJoiner;

/**
 * Which sections of the player list the player wants, and in what order, saved as rows: {@code hide skills} and
 * {@code order pests visitors}. A section goes by {@link TabWidget#key}, the name the tab cards use for it, so a choice
 * holds on every island where Hypixel sends that section. A section that is not named here shows where
 * {@link TabSheet} puts it. Pure.
 *
 * @param hidden sections that are left out; also a player list, and {@link #STRIP}
 * @param order sections of the right half, as they stand to each other
 */
public record TabChoice(Set<String> hidden, List<String> order) {
    /** The line over the sections that says where you are, your profile and your pet. */
    public static final String STRIP = "strip";
    public static final TabChoice NONE = new TabChoice(Set.of(), List.of());
    private static final int MOST = 80;

    public TabChoice {
        hidden = java.util.Collections.unmodifiableSet(new LinkedHashSet<>(hidden));
        order = List.copyOf(order);
    }

    /** A damaged row is left out alone. */
    public static TabChoice of(String rows) {
        if (rows.isBlank()) {
            return NONE;
        }
        Set<String> hidden = new LinkedHashSet<>();
        List<String> order = new ArrayList<>();
        for (String row : rows.split("\n")) {
            String[] words = row.strip().split(" +");
            if (words.length < 2) {
                continue;
            }
            for (int i = 1; i < words.length; i++) {
                if (!key(words[i])) {
                    continue;
                }
                if (words[0].equals("hide") && hidden.size() < MOST) {
                    hidden.add(words[i]);
                } else if (words[0].equals("order") && order.size() < MOST && !order.contains(words[i])) {
                    order.add(words[i]);
                }
            }
        }
        return hidden.isEmpty() && order.isEmpty() ? NONE : new TabChoice(hidden, order);
    }

    private static boolean key(String word) {
        return word.matches("[a-z0-9_]{1,48}");
    }

    public String save() {
        StringJoiner rows = new StringJoiner("\n");
        if (!hidden.isEmpty()) {
            rows.add("hide " + String.join(" ", hidden));
        }
        if (!order.isEmpty()) {
            rows.add("order " + String.join(" ", order));
        }
        return rows.toString();
    }

    public boolean isEmpty() {
        return hidden.isEmpty() && order.isEmpty();
    }

    /** The name a group's choice is saved under. */
    public static String key(TabSheet.Group group) {
        return group.title().equals(TabSheet.HERE) ? "area" : TabWidget.key(group.title());
    }

    public TabChoice shown(String key, boolean shown) {
        Set<String> next = new LinkedHashSet<>(hidden);
        if (shown ? !next.remove(key) : !next.add(key)) {
            return this;
        }
        return new TabChoice(next, order);
    }

    /**
     * The choice after one section of the right half traded places with its neighbour.
     *
     * @param now the sections of the right half as they stand now, hidden ones too
     * @param by -1 for up, 1 for down
     */
    public TabChoice moved(List<String> now, String key, int by) {
        int at = now.indexOf(key);
        if (at < 0 || at + by < 0 || at + by >= now.size()) {
            return this;
        }
        List<String> next = new ArrayList<>(now);
        next.set(at, now.get(at + by));
        next.set(at + by, key);
        // A section that is not in the list here keeps its place after the one it stood under.
        String before = null;
        for (String id : order) {
            if (!next.contains(id)) {
                next.add(before == null ? 0 : next.indexOf(before) + 1, id);
            }
            before = id;
        }
        return new TabChoice(hidden, next.stream().distinct().limit(MOST).toList());
    }

    /** The groups in the player's order, hidden ones included. Groups without a wish keep their place. */
    public List<TabSheet.Group> arranged(List<TabSheet.Group> groups) {
        if (order.isEmpty()) {
            return groups;
        }
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < groups.size(); i++) {
            if (order.contains(key(groups.get(i)))) {
                slots.add(i);
            }
        }
        List<TabSheet.Group> wished = slots.stream().map(groups::get)
                .sorted(Comparator.comparingInt(group -> order.indexOf(key(group)))).toList();
        List<TabSheet.Group> out = new ArrayList<>(groups);
        for (int i = 0; i < slots.size(); i++) {
            out.set(slots.get(i), wished.get(i));
        }
        return out;
    }

    /** The plan as the player wants it; the same plan when nothing was chosen. */
    public TabSheet.Plan apply(TabSheet.Plan plan) {
        if (isEmpty()) {
            return plan;
        }
        return new TabSheet.Plan(plan.players().stream().filter(group -> !hidden.contains(key(group))).toList(),
                hidden.contains(STRIP) ? List.of() : plan.strip(),
                arranged(plan.groups()).stream().filter(group -> !hidden.contains(key(group))).toList());
    }
}
