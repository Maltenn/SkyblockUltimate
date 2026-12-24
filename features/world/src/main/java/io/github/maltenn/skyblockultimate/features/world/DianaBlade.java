package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.CraftQuote;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.ui.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Function;

/** What the blade in hand still takes: enchantments below their top level, and groups with none on it. */
final class DianaBlade {
    record Enchant(String id, String name, int top, String group) {}
    /** One thing to add. {@code from} is 0 when nothing of the group is on the blade. */
    record Step(String name, int from, int top, Long cost) {
        Element row() {
            return Ui.row(name, (from == 0 ? "missing" : from + " to " + top)
                    + (cost == null ? "" : " · " + DianaCrownCard.compact(cost)));
        }
    }

    static final List<Enchant> ALL = load();
    static final int ROWS = 5;
    private static final String LABEL = "blade1";
    /** Id to level, of the ones we list. Null until a blade was held on this profile. */
    private Map<String, Integer> levels;

    /** Whether this says something new. */
    boolean read(SkyblockItem item) {
        var enchantments = new HashMap<String, Integer>();
        // Prosecute is in capitals on the item: Skyblocker ItemUtilsTest.java.
        item.enchantments().forEach((id, level) -> enchantments.put(id.toLowerCase(Locale.ROOT), level));
        enchantments.put("looting", DianaGearRead.looting(item));
        return read(enchantments);
    }

    private boolean read(Map<String, Integer> enchantments) {
        var now = new TreeMap<String, Integer>();
        for (var enchant : ALL) {
            int level = enchantments.getOrDefault(enchant.id(), 0);
            if (level > 0) now.put(enchant.id(), level);
        }
        if (now.equals(levels)) return false;
        levels = now;
        return true;
    }

    /** The cheapest first, the ones without a price last. Looting is left to the plan when it ranks it itself. */
    List<Step> steps(boolean looting, Function<String, Optional<CraftQuote>> quotes) {
        if (levels == null) return List.of();
        var steps = new ArrayList<Step>();
        var groups = new LinkedHashMap<String, List<Enchant>>();
        for (var enchant : ALL) groups.computeIfAbsent(enchant.group(), g -> new ArrayList<>()).add(enchant);
        groups.forEach((group, choices) -> {
            if (group.equals("looting") && !looting) return;
            var on = choices.stream().filter(e -> levels.containsKey(e.id())).toList();
            if (on.isEmpty()) {
                steps.add(new Step(String.join(" or ", choices.stream().map(Enchant::name).toList()), 0,
                        choices.getFirst().top(), choices.size() == 1 ? price(choices.getFirst(), quotes) : null));
            } else for (var enchant : on) {
                int level = levels.get(enchant.id());
                if (level < enchant.top()) steps.add(new Step(enchant.name(), level, enchant.top(), price(enchant, quotes)));
            }
        });
        steps.sort(Comparator.comparing(Step::cost, Comparator.nullsLast(Comparator.naturalOrder())));
        return steps;
    }

    private static Long price(Enchant enchant, Function<String, Optional<CraftQuote>> quotes) {
        return quotes.apply("ENCHANTMENT_" + enchant.id().toUpperCase(Locale.ROOT) + "_" + enchant.top())
                .map(CraftQuote::unitCost).filter(c -> Double.isFinite(c) && c > 0).map(Math::round).orElse(null);
    }

    static List<Element> rows(List<Step> steps) {
        if (steps.isEmpty()) return List.of();
        var rows = new ArrayList<Element>();
        rows.add(Ui.hint("Enchantments to add"));
        for (var step : steps.stream().limit(ROWS).toList()) rows.add(step.row());
        if (steps.size() > ROWS) rows.add(Ui.hint("+" + (steps.size() - ROWS) + " more"));
        rows.add(Ui.hint("Price of a book at the top level · damage gain not estimated"));
        return rows;
    }

    void save(Tracker tracker) {
        if (levels == null) return;
        var text = new StringJoiner(",");
        levels.forEach((id, level) -> text.add(id + ":" + level));
        tracker.setLabel(LABEL, text.length() == 0 ? "none" : text.toString());
    }

    static DianaBlade load(Tracker tracker) {
        var blade = new DianaBlade();
        tracker.label(LABEL).ifPresent(text -> {
            var saved = new HashMap<String, Integer>();
            for (String part : text.split(",")) {
                int colon = part.indexOf(':');
                try {
                    if (colon > 0) saved.put(part.substring(0, colon), Integer.parseInt(part.substring(colon + 1)));
                } catch (NumberFormatException ignored) {
                    // The next look at the blade repairs it.
                }
            }
            blade.read(saved);
        });
        return blade;
    }

    private static List<Enchant> load() {
        try (var in = DianaBlade.class.getResourceAsStream("/data/world/diana_blade_enchants.csv")) {
            return new String(Objects.requireNonNull(in).readAllBytes(), StandardCharsets.UTF_8).lines()
                    .filter(line -> !line.startsWith("#")).skip(1).map(line -> line.split(",", -1))
                    .map(f -> new Enchant(f[0], f[1], Integer.parseInt(f[2]), f[3])).toList();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
