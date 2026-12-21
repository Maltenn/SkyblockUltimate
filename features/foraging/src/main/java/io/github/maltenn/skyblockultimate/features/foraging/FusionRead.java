package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.*;
import java.util.function.Function;
import java.util.regex.Pattern;

record FusionRead(Function<TextPattern, Pattern> compiled) {
    enum Kind { BOX, PICK, CONFIRM }
    record Page(Kind kind, int page, int pages) {}
    record Icon(int slot, String name, OptionalLong owned) {
        String id() { return ShardIds.productId(name); }
    }
    record Input(Icon icon, long required) {}
    record Output(String name, boolean fresh) {}
    record Plan(List<Input> inputs, Optional<Output> output) {}

    Optional<Page> kind(String title) {
        var box = compiled.apply(FusionPatterns.BOX).matcher(title);
        if (box.matches()) {
            return Optional.of(box.group("page") == null ? new Page(Kind.BOX, 1, 1)
                    : new Page(Kind.BOX, Integer.parseInt(box.group("page")), Integer.parseInt(box.group("pages"))));
        }
        if (compiled.apply(FusionPatterns.PICK).matcher(title).matches()) return Optional.of(new Page(Kind.PICK, 1, 1));
        if (compiled.apply(FusionPatterns.CONFIRM).matcher(title).matches()) return Optional.of(new Page(Kind.CONFIRM, 1, 1));
        return Optional.empty();
    }

    private List<MenuItem> items(Menu menu) {
        return menu.items().stream().filter(i -> i.slot() < menu.slots() && !i.itemId().endsWith("_pane")
                && !i.lore().isEmpty()).toList();
    }

    private OptionalLong count(MenuItem item, TextPattern pattern) {
        for (String line : item.lore()) {
            var match = compiled.apply(pattern).matcher(line.strip());
            if (match.matches()) return OptionalLong.of(Long.parseLong(match.group("count").replace(",", "")));
        }
        return OptionalLong.empty();
    }

    private Optional<Icon> icon(MenuItem item) {
        var match = compiled.apply(BoxPatterns.NAME).matcher(item.name().strip());
        if (!match.matches() || match.group("name").chars().noneMatch(Character::isLetter)) return Optional.empty();
        return Optional.of(new Icon(item.slot(), match.group("name"), count(item, BoxPatterns.OWNED)));
    }

    List<Icon> shards(Menu menu) {
        if (kind(menu.title()).filter(p -> p.kind != Kind.CONFIRM).isEmpty()) return List.of();
        return items(menu).stream().flatMap(i -> icon(i).stream()).toList();
    }

    Optional<Plan> confirm(Menu menu) {
        if (kind(menu.title()).filter(p -> p.kind == Kind.CONFIRM).isEmpty()) return Optional.empty();
        var inputs = new LinkedHashMap<String, Input>();
        var slots = new HashSet<Integer>();
        var results = new ArrayList<Output>();
        for (var item : items(menu)) {
            var required = count(item, FusionPatterns.REQUIRED);
            if (required.isPresent()) {
                if (!slots.add(item.slot())) continue;
                var icon = icon(item);
                if (slots.size() > 2 || icon.isEmpty() || required.getAsLong() == 0) return Optional.empty();
                inputs.merge(icon.get().id(), new Input(icon.get(), required.getAsLong()),
                        (a, b) -> new Input(a.icon.owned.isPresent() ? a.icon : b.icon, a.required + b.required));
            } else {
                var match = compiled.apply(FusionPatterns.RESULT).matcher(item.lore().getFirst().strip());
                if (match.matches()) results.add(new Output(match.group("name"), match.group("fresh") != null));
            }
        }
        return inputs.isEmpty() ? Optional.empty() : Optional.of(new Plan(List.copyOf(inputs.values()),
                results.size() == 1 ? Optional.of(results.getFirst()) : Optional.empty()));
    }
}
