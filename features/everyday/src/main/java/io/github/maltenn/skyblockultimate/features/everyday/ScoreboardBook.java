package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The player's choices about the scoreboard, saved as one row each: {@code hide bits}, {@code order motes #1 objective}
 * and {@code own 1 on Bank: {skyblock.bank:short}}. A line that is not named here shows as the server sends it.
 */
final class ScoreboardBook {
    static final int OWN_LIMIT = 10;
    static final int TEXT_LIMIT = 200;

    record Own(String text, boolean on) {}

    final Set<String> hidden = new LinkedHashSet<>();
    /** Kinds and own lines ({@code #1}), as they stand to each other. */
    final List<String> order = new ArrayList<>();
    final Map<String, Own> own = new LinkedHashMap<>();

    /** A damaged row is left out alone. */
    ScoreboardBook(String saved) {
        for (String row : saved.split("\n")) {
            String[] words = row.strip().split(" ", 2);
            if (words.length < 2) continue;
            switch (words[0]) {
                case "hide" -> {
                    if (kind(words[1])) hidden.add(words[1]);
                }
                case "order" -> {
                    for (String id : words[1].split(" ")) {
                        if ((kind(id) || ownId(id)) && !order.contains(id)) order.add(id);
                    }
                }
                case "own" -> {
                    String[] parts = words[1].split(" ", 3);
                    if (parts.length == 3 && ownId("#" + parts[0]) && !parts[2].isBlank() && parts[2].length() <= TEXT_LIMIT
                            && own.size() < OWN_LIMIT) own.putIfAbsent("#" + parts[0], new Own(parts[2], !parts[1].equals("off")));
                }
                default -> { }
            }
        }
        order.removeIf(id -> id.startsWith("#") && !own.containsKey(id));
    }

    private static boolean kind(String id) {
        return id.matches("[a-z_]{1,40}");
    }

    private static boolean ownId(String id) {
        return id.matches("#[1-9]\\d{0,5}");
    }

    boolean isEmpty() {
        return hidden.isEmpty() && order.isEmpty() && own.isEmpty();
    }

    /** Own lines in the order they stand in; one without a place comes last. */
    List<String> ownInOrder() {
        var ids = new ArrayList<>(order.stream().filter(own::containsKey).toList());
        own.keySet().stream().filter(id -> !ids.contains(id)).forEach(ids::add);
        return ids;
    }

    String add(String text) {
        if (own.size() >= OWN_LIMIT) throw new IllegalArgumentException("At most " + OWN_LIMIT + " lines of your own");
        int next = own.keySet().stream().mapToInt(id -> Integer.parseInt(id.substring(1))).max().orElse(0) + 1;
        own.put("#" + next, new Own(text, true));
        return "#" + next;
    }

    /**
     * Saves how the lines on the scoreboard now stand to each other. A line that is not there now keeps its place after
     * the one it stood under.
     */
    void order(List<String> now) {
        var next = new ArrayList<>(now);
        String before = null;
        for (String id : order) {
            if (!next.contains(id)) next.add(before == null ? 0 : next.indexOf(before) + 1, id);
            before = id;
        }
        order.clear();
        order.addAll(next);
    }

    String save() {
        var rows = new ArrayList<String>();
        hidden.forEach(id -> rows.add("hide " + id));
        if (!order.isEmpty()) rows.add("order " + String.join(" ", order));
        own.forEach((id, line) -> rows.add("own " + id.substring(1) + (line.on() ? " on " : " off ") + line.text()));
        return String.join("\n", rows);
    }
}
