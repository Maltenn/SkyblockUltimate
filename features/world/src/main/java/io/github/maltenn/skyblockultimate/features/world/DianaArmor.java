package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.CraftQuote;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/** What the worn armor and equipment still take, against SBO's Diana guide (diana_armor.csv). */
final class DianaArmor {
    /** One slot of the guide. Either of the reforges is right. */
    private record Goal(List<String> reforges, List<DianaBlade.Enchant> enchants) {}
    static final Map<String, Goal> GOALS = load();

    private final Map<String, SkyblockItem> worn = new HashMap<>();

    void wear(String slot, SkyblockItem item) {
        if (item == null) worn.remove(slot);
        else worn.put(slot, item);
    }

    void clear() { worn.clear(); }

    /** For the piece worn in this slot, empty when nothing is left or it was not seen. */
    List<Element> rows(String slot, Function<String, Optional<CraftQuote>> quotes) {
        var goal = GOALS.get(slot);
        var item = worn.get(slot);
        if (goal == null || item == null) return List.of();
        var levels = new HashMap<String, Integer>();
        item.enchantments().forEach((id, level) -> levels.put(id.toLowerCase(Locale.ROOT), level));
        var steps = new ArrayList<DianaBlade.Step>();
        for (var enchant : goal.enchants()) {
            int level = levels.getOrDefault(enchant.id(), 0);
            if (level < enchant.top())
                steps.add(new DianaBlade.Step(enchant.name(), level, enchant.top(), DianaBlade.price(enchant, quotes)));
        }
        steps.sort(Comparator.comparing(DianaBlade.Step::cost, Comparator.nullsLast(Comparator.naturalOrder())));
        var rows = new ArrayList<Element>(DianaBlade.rows(steps));
        String reforge = item.reforge().orElse("");
        if (!goal.reforges().isEmpty() && goal.reforges().stream().noneMatch(reforge::equalsIgnoreCase))
            rows.add(Ui.row("Reforge", String.join(" or ", goal.reforges())));
        if (!item.recombobulated()) rows.add(Ui.hint("Not recombobulated"));
        return rows;
    }

    private static Map<String, Goal> load() {
        var goals = new HashMap<String, Goal>();
        try (var in = DianaArmor.class.getResourceAsStream("/data/world/diana_armor.csv")) {
            new String(Objects.requireNonNull(in).readAllBytes(), StandardCharsets.UTF_8).lines()
                    .filter(line -> !line.startsWith("#")).skip(1).map(line -> line.split(",", -1)).forEach(f -> {
                        if (f[2].isEmpty()) goals.put(f[0], new Goal(f[1].isEmpty() ? List.of() : List.of(f[1].split("\\|")),
                                new ArrayList<>()));
                        else goals.get(f[0]).enchants().add(new DianaBlade.Enchant(f[2], f[3], Integer.parseInt(f[4]), f[2]));
                    });
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return Map.copyOf(goals);
    }
}
