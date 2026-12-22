package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.*;
import java.util.function.Consumer;

final class RecipeBookModel implements ClientMenus.Model {
    private static final Setting<Boolean> BUY_LIST = Setting.toggle("items.shopping_list.enabled", true);
    private static final int PAGE = 45;
    private final RecipeBookSearch index;
    private final RecipeBookDetails details;
    private final Settings settings;
    private final Consumer<Map<String, Object>> viewed;
    private final Runnable close, release;
    private final Deque<Page> history = new ArrayDeque<>();
    private final List<MenuItem> items = new ArrayList<>();
    private final Map<Integer, Runnable> actions = new HashMap<>();
    private Page page;
    private long version;
    private Map<String, Object> pending;

    private record Page(RecipeBookCommand request, List<String> keys, String key, int number) {
        Page at(int n) { return new Page(request, keys, key, n); }
    }

    RecipeBookModel(RecipeBookSearch index, RecipeBookCommand request, RecipeBookSearch.Matches results,
                    RecipeBookDetails details, Settings settings, Consumer<Map<String, Object>> viewed,
                    Runnable close, Runnable release) {
        this.index = index;
        this.details = details;
        this.settings = settings;
        this.viewed = viewed;
        this.close = close;
        this.release = release;
        page = new Page(request, results.keys(), null, 0);
        if (results.exact() != null) select(results.exact(), request);
        render();
    }

    void opened() {
        if (pending != null) {
            var fields = pending;
            pending = null;
            viewed.accept(fields);
        }
    }

    @Override public int rows() { return 6; }
    @Override public String title() { return page.key == null ? "Recipe book" : "Recipe details"; }
    @Override public long version() { return version; }
    @Override public List<MenuItem> items() { return List.copyOf(items); }
    @Override public void closed() { release.run(); }

    @Override public void click(int slot, int button) {
        var action = actions.get(slot);
        if (button == 0 && action != null) {
            action.run();
            opened();
        }
    }

    static String kind(RecipeKind kind) {
        if (kind == null) return "All";
        return switch (kind) {
            case CRAFTING -> "Craft";
            case FORGE -> "Forge";
            case NPC_SHOP -> "NPC";
            case KAT_UPGRADE -> "Kat";
        };
    }

    private void select(String key, RecipeBookCommand request) {
        if (history.size() == 32) history.removeLast();
        history.push(page);
        page = new Page(request, List.of(), key, 0);
    }

    private void render() {
        version++;
        items.clear();
        actions.clear();
        int pages;
        var request = page.request;
        if (page.key == null) {
            pages = Math.max(1, Math.ceilDiv(page.keys.size(), PAGE));
            int start = page.number * PAGE;
            for (int i = start; i < Math.min(start + PAGE, page.keys.size()); i++) {
                String key = page.keys.get(i);
                int count = index.rows(key, request.uses(), request.kind()).size();
                item(i - start, key, 1, List.of(key, count + (count == 1 ? " recipe" : " recipes")), () -> {
                    select(key, request);
                    render();
                });
            }
            if (page.keys.isEmpty()) button(22, "barrier", "No matches", null);
            button(47, "hopper", "Kind: " + kind(request.kind()), () -> {
                int next = request.kind() == null ? 0 : request.kind().ordinal() + 1;
                filter(request.uses(), next == RecipeKind.values().length ? null : RecipeKind.values()[next]);
            });
            button(48, "compass", request.uses() ? "Uses" : "Makes", () -> filter(!request.uses(), request.kind()));
        } else {
            var rows = index.rows(page.key, request.uses(), request.kind());
            pages = rows.size();
            recipe(rows.get(page.number));
        }
        if (page.number > 0) button(45, "arrow", "Previous", () -> move(-1));
        if (page.number + 1 < pages) button(53, "arrow", "Next", () -> move(1));
        button(49, "paper", (page.number + 1) + "/" + pages, null);
        button(51, "oak_door", "Back", () -> {
            if (!history.isEmpty()) {
                page = history.pop();
                render();
            } else close.run();
        });
        button(52, "barrier", "Close", close);
    }

    private void move(int delta) {
        page = page.at(page.number + delta);
        render();
    }

    private void filter(boolean uses, RecipeKind kind) {
        var request = new RecipeBookCommand(page.request.query(), uses, kind, "");
        page = new Page(request, index.find(request).keys(), null, 0);
        render();
    }

    private void recipe(Recipe recipe) {
        for (var part : recipe.inputs()) stack(10 + part.slot() / 3 * 9 + part.slot() % 3, part, true);
        var output = recipe.outputs().getFirst();
        stack(25, output, page.request.uses());
        button(23, "arrow", kind(recipe.kind()), null);
        var lore = new ArrayList<String>();
        pending = details.describe(recipe, lore);
        items.add(new MenuItem(40, "minecraft:book", Optional.empty(), 1, kind(recipe.kind()), lore));
        if (settings.get(BUY_LIST)) buy(output);
    }

    private void buy(RecipeStack output) {
        String current = settings.get(ShoppingList.ITEMS);
        var pins = PinList.parse(current).pins();
        String key = ShoppingListBook.targetKey(output.key());
        if (pins.stream().anyMatch(p -> p.query().equalsIgnoreCase(key))) {
            button(47, "emerald", "On buy list", null);
        } else if (pins.size() >= 12) {
            button(47, "chest", "Buy list full", null);
        } else button(47, "emerald", "Add to buy list", () -> {
            if (!settings.get(BUY_LIST) || !settings.get(ShoppingList.ITEMS).equals(current)) return;
            settings.set(ShoppingList.ITEMS, (current.isBlank() ? "" : current + "; ") + key + ":" + output.count());
            items.removeIf(i -> i.slot() == 47);
            actions.remove(47);
            buy(output);
            version++;
        });
    }

    private void stack(int slot, RecipeStack stack, boolean link) {
        String key = stack.key();
        boolean available = link && !index.rows(key, false, null).isEmpty();
        item(slot, key, stack.count(), available ? List.of(key, "View recipes") : List.of(key), available ? () -> {
            select(key, new RecipeBookCommand(key, false, null, ""));
            render();
        } : null);
    }

    private void item(int slot, String key, long count, List<String> lore, Runnable action) {
        String icon = key.startsWith("ENCHANTMENT_") ? "enchanted_book" : RecipeBook.petKey(key) ? "player_head" : "paper";
        items.add(new MenuItem(slot, "minecraft:" + icon, Optional.of(key), (int) Math.min(64, count),
                (count > 1 ? count + "x " : "") + index.name(key), lore));
        if (action != null) actions.put(slot, action);
    }

    private void button(int slot, String icon, String name, Runnable action) {
        items.add(new MenuItem(slot, "minecraft:" + icon, Optional.empty(), 1, name, List.of()));
        if (action != null) actions.put(slot, action);
    }
}
