package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.*;
import java.util.function.Function;
import java.util.regex.Pattern;

/** Reads the fusion menus. Keep one per feature: an icon that did not change is not read again. */
final class FusionRead {
    enum Kind {
        BOX, PICK, CONFIRM;

        /** The value of {@code foraging.fusion_open}. */
        final String word = name().toLowerCase(Locale.ROOT);
    }
    record Page(Kind kind, int page, int pages) {}
    record Icon(int slot, String name, OptionalLong owned) {
        String id() { return ShardIds.productId(name); }
    }
    record Input(Icon icon, long required) {}
    record Output(String name, boolean fresh) {}
    record Plan(List<Input> inputs, Optional<Output> output) {}

    private static final Optional<Icon> NONE = Optional.empty();
    /** Where Confirm Fusion shows what comes out. Source: SkyHanni FusionData.kt; OBSERVED */
    private static final int OUTPUT_SLOT = 31;

    private final Function<TextPattern, Pattern> compiled;
    private final TitleMatch<Optional<Page>> title;
    private final IconMemo<Optional<Icon>> icons;

    FusionRead(Function<TextPattern, Pattern> compiled) {
        this.compiled = compiled;
        title = new TitleMatch<>(compiled, List.of(FusionPatterns.BOX, FusionPatterns.PICK, FusionPatterns.CONFIRM),
                this::page);
        icons = new IconMemo<>(compiled, List.of(BoxPatterns.NAME, BoxPatterns.OWNED), FusionRead::icon);
    }

    Optional<Page> kind(String text) {
        return title.get(text);
    }

    private Optional<Page> page(String title) {
        var box = compiled.apply(FusionPatterns.BOX).matcher(title);
        if (box.matches()) {
            return Optional.of(box.group("page") == null ? new Page(Kind.BOX, 1, 1)
                    : new Page(Kind.BOX, Integer.parseInt(box.group("page")), Integer.parseInt(box.group("pages"))));
        }
        if (compiled.apply(FusionPatterns.PICK).matcher(title).matches()) return Optional.of(new Page(Kind.PICK, 1, 1));
        if (compiled.apply(FusionPatterns.CONFIRM).matcher(title).matches()) return Optional.of(new Page(Kind.CONFIRM, 1, 1));
        return Optional.empty();
    }

    private static boolean counts(MenuItem item, Menu menu) {
        return item.slot() < menu.slots() && !item.itemId().endsWith("_pane") && !item.lore().isEmpty();
    }

    /**
     * The shards of a full page lie in the rows between the buttons (Search, Sort, page arrows). Source: our
     * recordings of the Hunting Box; for the Fusion Box, which has the same pages, UNVERIFIED
     */
    private static boolean inPage(MenuItem item, Menu menu) {
        return menu.slots() != 54 || item.slot() >= 9 && item.slot() < 45;
    }

    private static OptionalLong count(MenuItem item, TextPattern pattern, PageMatchers lines) {
        for (String line : item.lore()) {
            var match = lines.of(pattern, line.strip());
            if (match != null) return OptionalLong.of(Long.parseLong(match.group("count").replace(",", "")));
        }
        return OptionalLong.empty();
    }

    private static Optional<Icon> icon(MenuItem item, PageMatchers lines) {
        var match = lines.of(BoxPatterns.NAME, item.name().strip());
        if (match == null || match.group("name").chars().noneMatch(Character::isLetter)) return NONE;
        return Optional.of(new Icon(item.slot(), match.group("name"), count(item, BoxPatterns.OWNED, lines)));
    }

    /** Confirm Fusion names the shard in the first line. Source: SkyHanni ItemResolutionQuery.kt; OBSERVED */
    private static Optional<Icon> input(MenuItem item, PageMatchers lines) {
        var named = lines.of(FusionPatterns.RESULT, item.lore().getFirst().strip());
        if (named == null || named.group("name").endsWith(" Family")) return icon(item, lines);
        return Optional.of(new Icon(item.slot(), named.group("name"), count(item, BoxPatterns.OWNED, lines)));
    }

    List<Icon> shards(Menu menu) {
        var page = kind(menu.title()).filter(p -> p.kind != Kind.CONFIRM);
        if (page.isEmpty()) return List.of();
        boolean box = page.get().kind == Kind.BOX;
        var result = new ArrayList<Icon>();
        icons.begin();
        for (var item : menu.items()) {
            if (counts(item, menu) && (!box || inPage(item, menu))) icons.get(item).ifPresent(result::add);
        }
        return List.copyOf(result);
    }

    Optional<Plan> confirm(Menu menu) {
        if (kind(menu.title()).filter(p -> p.kind == Kind.CONFIRM).isEmpty()) return Optional.empty();
        var inputs = new LinkedHashMap<String, Input>();
        // Two inputs at most: their slots need no set, this runs for every icon the server repaints.
        int first = -1, second = -1;
        var results = new ArrayList<Output>();
        Output shown = null;
        var lines = new PageMatchers(compiled);
        for (var item : menu.items()) {
            if (!counts(item, menu)) continue;
            var required = count(item, FusionPatterns.REQUIRED, lines);
            if (required.isPresent()) {
                if (item.slot() == first || item.slot() == second) continue;
                if (second >= 0) return Optional.empty();
                if (first < 0) first = item.slot();
                else second = item.slot();
                var icon = input(item, lines);
                if (icon.isEmpty() || required.getAsLong() == 0) return Optional.empty();
                inputs.merge(icon.get().id(), new Input(icon.get(), required.getAsLong()),
                        (a, b) -> new Input(a.icon.owned.isPresent() ? a.icon : b.icon, a.required + b.required));
            } else {
                var match = lines.of(FusionPatterns.RESULT, item.lore().getFirst().strip());
                if (match == null) continue;
                var output = new Output(match.group("name"), match.group("fresh") != null);
                results.add(output);
                if (item.slot() == OUTPUT_SLOT) shown = output;
            }
        }
        return inputs.isEmpty() ? Optional.empty() : Optional.of(new Plan(List.copyOf(inputs.values()),
                shown != null ? Optional.of(shown) : results.size() == 1 ? Optional.of(results.getFirst()) : Optional.empty()));
    }
}
