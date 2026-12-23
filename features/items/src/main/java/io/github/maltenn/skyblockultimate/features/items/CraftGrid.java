package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.*;

/** Sparse grid. Keep the catalogue's positions even for repeated stacks of one ingredient. */
record CraftGrid(boolean mirror, Map<Integer, RecipeStack> cells) {
    enum State { EMPTY, MISSING, SHORT, WRONG, EXTRA, RIGHT }
    record Cell(State state, long left) {}

    int slot(int index) {
        return (mirror ? 11 : 10) + index / 3 * 9 + index % 3;
    }

    int result() { return mirror ? 24 : 23; }

    static CraftGrid read(Menu menu, List<SkyblockItem> stacks, Prices prices, boolean mirror) {
        var cells = new HashMap<Integer, RecipeStack>();
        var grid = new CraftGrid(mirror, cells);
        // The two snapshots can arrive a frame apart. Only use richer variant keys when aligned.
        int next = 0;
        for (var item : menu.items()) {
            String key = item.skyblockId().orElse(item.itemId());
            if (item.skyblockId().isPresent() && next < stacks.size()) {
                var stack = stacks.get(next++);
                if (stack.id().equals(key) && stack.name().equals(item.name()) && stack.count() == item.count())
                    key = prices.priceKey(stack);
            }
            int offset = item.slot() - grid.slot(0);
            if (offset < 0 || offset > 20 || offset % 9 > 2 || item.count() <= 0) continue;
            int index = offset / 9 * 3 + offset % 9;
            cells.put(index, new RecipeStack(key, item.count(), index));
        }
        return grid;
    }

    Cell cell(int index, RecipeStack target) {
        var actual = cells.get(index);
        if (target == null) return new Cell(actual == null ? State.EMPTY : State.EXTRA, 0);
        if (actual == null) return new Cell(State.MISSING, target.count());
        if (!actual.key().equals(target.key())) return new Cell(State.WRONG, target.count());
        long left = Math.max(0, target.count() - actual.count());
        return new Cell(left > 0 ? State.SHORT : State.RIGHT, left);
    }

    static final class Matcher {
        private CraftGrid last;
        private long version;
        private List<Recipe> found = List.of();

        List<Recipe> matches(CraftGrid grid, Recipes recipes) {
            if (grid.equals(last) && version == recipes.version()) return found;
            last = grid;
            version = recipes.version();
            found = grid.find(recipes);
            return found;
        }
    }

    private List<Recipe> find(Recipes recipes) {
        if (cells.isEmpty()) return List.of();
        var candidates = cells.values().stream().map(s -> recipes.using(s.key()))
                .min(Comparator.comparingInt(List::size)).orElseThrow();
        var matches = new ArrayList<Recipe>();
        for (var recipe : candidates) {
            if (recipe.kind() != RecipeKind.CRAFTING || recipe.inputs().size() < cells.size()) continue;
            int hits = 0;
            for (var input : recipe.inputs()) {
                var actual = cells.get(input.slot());
                if (actual != null && input.key().equals(actual.key())) hits++;
            }
            if (hits == cells.size()) {
                matches.add(recipe);
                if (matches.size() > 3) return List.of();
            }
        }
        return List.copyOf(matches);
    }
}
