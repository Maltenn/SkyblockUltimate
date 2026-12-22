package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.SupercraftPatterns.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.Function;
import java.util.regex.Pattern;

final class SupercraftReading {
    static final int BUTTON_SLOT = 32;
    private static final int RESULT = 25;
    private static final int[] GRID = {10, 11, 12, 19, 20, 21, 28, 29, 30};

    enum Source { GAME, ESTIMATE, UNKNOWN }
    record Ingredient(String name, Optional<String> id, long perCraft, OptionalLong have,
                      Source source, OptionalLong gameTimes) {
        Ingredient {
            perCraft = Math.max(1, perCraft);
        }
    }
    record Reading(String item, Optional<String> itemId, int perCraft, List<Ingredient> ingredients,
                   OptionalLong setAmount, boolean locked) {}
    private record Resource(long have, long need, OptionalLong times) {}
    private record Stack(String name, Optional<String> id, long count) {}

    private SupercraftReading() {}

    static boolean matches(Menu menu, Function<TextPattern, Pattern> compiled) {
        var title = compiled.apply(TITLE);
        return (!title.pattern().equals(TITLE.regex()) || menu.title().contains(TITLE.anchor().orElseThrow()))
                && title.matcher(menu.title()).matches()
                && menu.item(BUTTON_SLOT).filter(b -> compiled.apply(BUTTON).matcher(b.name()).matches()).isPresent();
    }

    static Optional<Reading> read(Menu menu, Function<String, Optional<String>> lookup,
                                  Function<TextPattern, Pattern> compiled) {
        if (!matches(menu, compiled)) return Optional.empty();
        var title = compiled.apply(TITLE).matcher(menu.title());
        title.matches();
        String item = title.group("item");
        var result = menu.item(RESULT);
        int output = Math.max(1, result.map(MenuItem::count).orElse(1));
        var grid = new LinkedHashMap<String, Stack>();
        for (int slot : GRID) {
            var stack = menu.item(slot).orElse(null);
            if (stack == null || stack.count() <= 0 || stack.name().isBlank()) continue;
            String name = stack.name().strip();
            grid.merge(stack.skyblockId().orElse(name), new Stack(name, stack.skyblockId(), stack.count()),
                    (a, b) -> new Stack(a.name(), a.id(), a.count() + b.count()));
        }

        var resources = new LinkedHashMap<String, Resource>();
        boolean locked = false;
        OptionalLong amount = OptionalLong.empty();
        for (String line : menu.item(BUTTON_SLOT).orElseThrow().lore()) {
            locked |= compiled.apply(LOCKED).matcher(line).matches();
            var count = compiled.apply(AMOUNT).matcher(line);
            if (count.matches()) {
                var parsed = number(count.group("count"));
                if (parsed.isPresent()) amount = parsed;
                continue;
            }
            var m = compiled.apply(HAVE).matcher(line);
            if (!m.matches()) {
                m = compiled.apply(SHORT).matcher(line);
                if (!m.matches()) continue;
            }
            var have = number(m.group("have"));
            var need = number(m.group("need"));
            if (have.isPresent() && need.isPresent()) {
                resources.put(m.group("item").strip(), new Resource(have.getAsLong(), need.getAsLong(), number(m.group("times"))));
            }
        }
        var ingredients = new ArrayList<Ingredient>();
        for (Stack stack : grid.values()) {
            Resource r = resources.remove(stack.name());
            var id = stack.id().or(() -> lookup.apply(stack.name()));
            ingredients.add(r == null
                    ? new Ingredient(stack.name(), id, stack.count(), OptionalLong.empty(), Source.UNKNOWN, OptionalLong.empty())
                    : new Ingredient(stack.name(), id, stack.count(), OptionalLong.of(r.have()), Source.GAME, r.times()));
        }
        long crafts = Math.max(1, amount.orElse(output) / output);
        resources.forEach((name, r) -> ingredients.add(new Ingredient(name, lookup.apply(name),
                Math.ceilDiv(r.need(), crafts), OptionalLong.of(r.have()), Source.GAME, r.times())));
        if (ingredients.isEmpty()) return Optional.empty();
        return Optional.of(new Reading(item, result.flatMap(MenuItem::skyblockId).or(() -> lookup.apply(item)),
                output, List.copyOf(ingredients), amount, locked));
    }

    private static OptionalLong number(String text) {
        if (text == null) return OptionalLong.empty();
        try {
            return OptionalLong.of(Long.parseLong(text.replace(",", "")));
        } catch (NumberFormatException ignored) {
            return OptionalLong.empty();
        }
    }
}
