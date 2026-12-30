package io.github.maltenn.skyblockultimate.api.skyblock;

import static io.github.maltenn.skyblockultimate.api.skyblock.CollectionMenuPatterns.*;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** What a page of the Collections menu says, for all modules that read it. */
@Experimental
public final class CollectionMenus {
    private CollectionMenus() {}

    public static List<CollectionProgress> read(Menu menu, long now) {
        return switch (menu.type()) {
            case "collection_category" -> {
                var out = new ArrayList<CollectionProgress>();
                for (MenuItem item : menu.items()) category(item, now).ifPresent(out::add);
                yield out;
            }
            case "collection" -> single(menu, now).map(List::of).orElse(List.of());
            default -> List.of();
        };
    }

    /** The tier each collection of a category page has by its name alone, also where nothing says how much it is. */
    public static Map<String, Integer> tiers(Menu menu) {
        var tiers = new LinkedHashMap<String, Integer>();
        if (!menu.type().equals("collection_category")) return tiers;
        for (MenuItem item : menu.items()) {
            var label = NAME.compiled().matcher(item.name().strip());
            if (item.skyblockId().isPresent() && label.matches()) {
                tiers.put(label.group("name"), label.group("tier") == null ? 0 : CollectionProgress.number(label.group("tier")));
            }
        }
        return tiers;
    }

    private static Optional<CollectionProgress> category(MenuItem item, long now) {
        var label = NAME.compiled().matcher(item.name().strip());
        if (!label.matches()) return Optional.empty();
        String name = label.group("name");
        for (int i = 0; i < item.lore().size(); i++) {
            var next = NEXT.compiled().matcher(item.lore().get(i).strip());
            if (!next.matches() || i + 1 == item.lore().size()) continue;
            var count = COUNT.compiled().matcher(item.lore().get(i + 1));
            if (!count.matches()) continue;
            double have = amount(count.group("have"));
            long need = (long) amount(count.group("need"));
            if (need <= have) return Optional.empty();
            return Optional.of(new CollectionProgress(item.skyblockId().orElse("@" + next.group("name")), next.group("name"),
                    CollectionProgress.number(next.group("tier")) - 1, have, 0, List.of(need), reward(item.lore()), now, false));
        }
        // Finished: only items have a tier and an id here, buttons and the page's own icon do not.
        if (item.skyblockId().isEmpty() || label.group("tier") == null) return Optional.empty();
        int tier = CollectionProgress.number(label.group("tier"));
        var total = total(item.lore());
        if (total.isPresent()) {
            return Optional.of(new CollectionProgress(item.skyblockId().get(), name, tier, total.get(), 0, List.of(), "", now, false));
        }
        double sum = 0;
        double error = 0;
        int coop = 0;
        for (String line : item.lore()) {
            if (coop == 0) {
                if (COOP.compiled().matcher(line.strip()).matches()) coop = 1;
                continue;
            }
            var member = MEMBER.compiled().matcher(line.strip());
            if (!member.matches()) break;
            coop++;
            sum += amount(member.group("have"));
            error += rounding(member.group("have"));
        }
        return coop < 2 ? Optional.empty()
                : Optional.of(new CollectionProgress(item.skyblockId().get(), name, tier, sum, error, List.of(), "", now, false));
    }

    private static Optional<CollectionProgress> single(Menu menu, long now) {
        var icon = menu.item(4).orElse(null);
        if (icon == null || icon.skyblockId().isEmpty()) return Optional.empty();
        var label = NAME.compiled().matcher(icon.name().strip());
        var total = total(icon.lore());
        if (!label.matches() || total.isEmpty()) return Optional.empty();
        String name = label.group("name");
        int tier = label.group("tier") == null ? 0 : CollectionProgress.number(label.group("tier"));
        var goals = new ArrayList<Long>();
        String reward = "";
        for (MenuItem item : menu.items()) {
            var step = NAME.compiled().matcher(item.name().strip());
            if (item.slot() == 4 || !step.matches() || step.group("tier") == null || !step.group("name").equals(name)) continue;
            for (String line : item.lore()) {
                var count = COUNT.compiled().matcher(line);
                if (!count.matches()) continue;
                long need = (long) amount(count.group("need"));
                if (need > total.get()) {
                    if (goals.isEmpty() || need < goals.stream().mapToLong(Long::longValue).min().orElse(0)) reward = reward(item.lore());
                    goals.add(need);
                }
                break;
            }
        }
        goals.sort(null);
        return Optional.of(new CollectionProgress(icon.skyblockId().get(), name, tier, total.get(), 0, goals, reward, now, false));
    }

    private static Optional<Double> total(List<String> lore) {
        for (String line : lore) {
            var match = TOTAL.compiled().matcher(line.strip());
            if (match.matches()) return Optional.of(amount(match.group("have")));
        }
        return Optional.empty();
    }

    /** The first reward, with a line that only says {@code Recipe} joined to the one above it. */
    private static String reward(List<String> lore) {
        for (int i = 0; i + 1 < lore.size(); i++) {
            if (!REWARDS.compiled().matcher(lore.get(i).strip()).matches()) continue;
            String first = lore.get(i + 1).strip();
            String more = i + 2 < lore.size() ? lore.get(i + 2).strip() : "";
            return more.equals("Recipe") || more.equals("Recipes") ? first + " " + more : first;
        }
        return "";
    }

    public static double amount(String text) {
        String digits = text.replace(",", "");
        int power = "kmb".indexOf(Character.toLowerCase(digits.charAt(digits.length() - 1))) + 1;
        double value = Double.parseDouble(power == 0 ? digits : digits.substring(0, digits.length() - 1));
        return Math.rint(value * Math.pow(1000, power) * 1000) / 1000;
    }

    /** How far a shortened number can be off: one of its last digits. */
    private static double rounding(String text) {
        int power = "kmb".indexOf(Character.toLowerCase(text.charAt(text.length() - 1))) + 1;
        return power == 0 ? 0 : Math.pow(1000, power) / 10;
    }
}
