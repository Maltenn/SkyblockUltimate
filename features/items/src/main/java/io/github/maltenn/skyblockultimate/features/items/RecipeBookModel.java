package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import java.util.*;
import java.util.function.Consumer;

final class RecipeBookModel implements ClientMenus.Model {
    private static final Setting<Boolean> BUY_LIST = Setting.toggle("items.shopping_list.enabled", true);
    private static final int PAGE = 45;
    private static final int GAME_PAGE = 42;
    private static final int MARK = 0xFF5AA9FF;
    /** The game's own mob a SkyBlock mob looks like, by a word of its name; the first that fits. */
    private static final String[][] MOBS = {
        {"cave_spider", "cave spider"}, {"spider", "spider", "tarantula", "arachne", "brood", "broodfather"},
        {"wither_skeleton", "wither skeleton", "wither miner"}, {"zombified_piglin", "zombie pigman", "pigman"},
        {"magma_cube", "magma cube"}, {"iron_golem", "golem", "automaton", "construct"}, {"snow_golem", "snowman"},
        {"wolf", "wolf", "sven", "hound"}, {"skeleton", "skeleton", "skeletor"},
        {"zombie", "zombie", "revenant", "ghoul", "crypt", "undead"},
        {"enderman", "enderman", "zealot", "voidgloom", "voidling"}, {"endermite", "endermite"},
        {"ender_dragon", "dragon"}, {"blaze", "blaze", "inferno"}, {"ghast", "ghast"}, {"slime", "slime", "sludge"},
        {"witch", "witch"}, {"bat", "bat"}, {"creeper", "creeper"}, {"silverfish", "silverfish", "worm", "scatha"},
        {"elder_guardian", "elder guardian"}, {"guardian", "guardian"}, {"squid", "squid"}, {"cow", "cow", "bull", "minotaur"},
        {"pig", "pig"}, {"sheep", "sheep"}, {"chicken", "chicken", "harpy"}, {"rabbit", "rabbit"}, {"frog", "frog"},
        {"ocelot", "lynx", "siamese"}, {"villager", "jerry"}, {"phantom", "phantom"}, {"parched", "parched"},
        {"bee", "bee"}, {"horse", "horse"}, {"polar_bear", "bear"}, {"wither", "wither", "necron"},
    };
    private final RecipeBookSearch index;
    private final RecipeBookDetails details;
    private final Settings settings;
    /** Null without the service. */
    private final Waypoints waypoints;
    private final Consumer<Map<String, Object>> viewed;
    private final Runnable close, release, refresh;
    private final java.time.InstantSource clock;
    private final Deque<Page> history = new ArrayDeque<>();
    private final List<MenuItem> items = new ArrayList<>();
    private final Map<Integer, Runnable> actions = new HashMap<>();
    private Page page;
    private long version;
    private Map<String, Object> pending;
    /** The recipe with a button to the game's own page, null without one. */
    private Recipe shown;
    private String typed;
    private Map<String, ? extends RecipeBookNow.Listed> now = Map.of();
    /** What {@link #now} was made for. */
    private RecipeBookCommand listed;
    private ForgeTime listedTime;
    private PlayerProgress progress;
    private String profile, mode;

    private List<String> listedKeys;
    private RecipeBookNow.Sort sort = RecipeBookNow.Sort.PROFIT;
    /** Whether "Can craft now" also lists what needs parts made first. Only a view: it crafts and sends nothing. */
    private RecipeBookNow.Reach reach = RecipeBookNow.Reach.READY;

    /** @param sources where the item comes from instead of its recipes */
    private record Page(RecipeBookCommand request, List<String> keys, String key, int number, boolean sources) {
        Page at(int n) { return new Page(request, keys, key, n, sources); }
    }

    RecipeBookModel(RecipeBookSearch index, RecipeBookCommand request, RecipeBookSearch.Matches results,
                    RecipeBookDetails details, Settings settings, Waypoints waypoints,
                    Consumer<Map<String, Object>> viewed,
                    Runnable close, Runnable release, java.time.InstantSource clock, Runnable refresh) {
        this.clock = clock;
        this.refresh = refresh;
        this.index = index;
        this.details = details;
        this.settings = settings;
        this.waypoints = waypoints;
        this.viewed = viewed;
        this.close = close;
        this.release = release;
        page = new Page(request, request.listed() ? List.of() : results.keys(), null, 0, false);
        typed = request.query();
        if (results.exact() != null && !request.listed()) select(results.exact(), request);
        render();
    }

    private void saved(int start) {
        var choices = CraftChoices.SESSION.of(details.values());
        var rows = new ArrayList<>(choices.saved(details).entrySet());
        items.clear();
        shown = null;
        actions.clear();
        version++;
        for (int i = start; i < Math.min(start + PAGE, rows.size()); i++) {
            var entry = rows.get(i);
            var row = entry.getKey();
            item(i - start, CraftChoices.key(row), row.outputs().getFirst().count(),
                    List.of(entry.getValue(), "Guide at crafting table"), () -> guide(row));
        }
        if (start > 0) button(45, "arrow", "Previous", () -> saved(start - PAGE));
        if (rows.size() > start + PAGE) button(53, "arrow", "Next", () -> saved(start + PAGE));
        button(51, "oak_door", "Back", this::render);
        button(52, "barrier", "Close", close);
    }

    private void guide(Recipe row) {
        if (settings.get(CraftChoices.ENABLED))
            CraftChoices.SESSION.of(details.values()).select(row, clock.millis());
        refresh.run();
        close.run();
    }

    void opened() {
        if (pending != null) {
            var fields = pending;
            pending = null;
            viewed.accept(fields);
        }
    }

    private boolean accessChanged() {
        var values = details.values();
        return progress != values.get(PlayerProgress.VALUE).orElse(PlayerProgress.NONE)
                || !Objects.equals(profile, values.get(SkyblockValues.PROFILE_ID).orElse(null))
                || !Objects.equals(mode, values.get(SkyblockValues.PROFILE_MODE).orElse(null));
    }

    @Override public void tick() {
        if (page.key == null && page.request.now() && accessChanged()) render();
    }

    @Override public int rows() { return 6; }
    @Override public String title() { return page.key == null ? "Recipe book"
            : RecipeBookSearch.mob(page.key).isPresent() ? "Mob drops" : page.sources ? "Sources" : "Recipe details"; }
    @Override public long version() { return version; }
    @Override public List<MenuItem> items() { return List.copyOf(items); }
    @Override public Optional<String> searchText() { return Optional.of(typed); }

    @Override public void search(String text) {
        typed = text;
        var old = page.request;
        // From an item the box starts a search of its own, and Back still leads to the item.
        boolean results = page.key == null;
        if (!results) push();
        var request = new RecipeBookCommand(text.strip().replaceAll("\\s+", " "), results && old.uses(),
                results ? old.kind() : null, "", results && old.drops(), results && old.now(), results && old.profit());
        open(request);
    }

    private void open(RecipeBookCommand request) {
        listed = null;
        page = new Page(request, request.listed() ? List.of() : index.find(request).keys(), null, 0, false);
        render();
    }

    /** The Forge has recipes of its own, which the crafting filter would leave out. */
    private RecipeBookCommand wide(RecipeBookCommand request) {
        return !request.now() || reach != RecipeBookNow.Reach.FORGE ? request
                : new RecipeBookCommand(request.query(), false, null, "", false, true, false);
    }

    /** Read again each time the list is made; it does not move below the pointer while it is open. */
    private List<String> craftable(RecipeBookCommand request, ForgeTime time) {
        progress = details.values().get(PlayerProgress.VALUE).orElse(PlayerProgress.NONE);
        profile = details.values().get(SkyblockValues.PROFILE_ID).orElse(null);
        mode = details.values().get(SkyblockValues.PROFILE_MODE).orElse(null);
        listedTime = time;
        listed = request;
        // With margins of a few percent, prices of an hour ago say nothing about what pays now.
        now = request.profit() && oldPrices().isPresent() ? Map.of() : request.profit()
                ? RecipeBookProfit.list(index.find(request).keys(), details, request.kind(), settings.get(RecipeBook.PRICE).equals("order"), time)
                : RecipeBookNow.list(index.find(wide(request)).keys(), details, sort, reach, time);
        listedKeys = List.copyOf(now.keySet());
        return listedKeys;
    }

    private Optional<String> oldPrices() {
        return clock == null ? Optional.empty() : FairPrice.bazaarNote(details.prices(), clock.instant());
    }

    /** A list of what can be crafted now may have been made again since, with other rows. */
    private void relist() {
        var time = ForgeTime.of(details.values());
        if (time.equals(listedTime) && page.request.equals(listed) && page.keys == listedKeys && (!page.request.now() || !accessChanged())) return;
        var keys = craftable(page.request, time);
        page = new Page(page.request, keys, null, Math.min(page.number, Math.max(0, (keys.size() - 1) / PAGE)), false);
    }

    /** Hypixel's own page of the recipe, where Supercraft is. The platform sends it for the click. */
    @Override public Optional<MenuButtons.MenuButton> command(int slot) {
        return slot == GAME_PAGE && shown != null ? Optional.of(new MenuButtons.MenuButton(
                "game_recipe", "Hypixel's recipe page", "minecraft:golden_pickaxe",
                "viewrecipe " + shown.outputs().getFirst().key(), MenuButtons.State.NORMAL, false)) : Optional.empty();
    }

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
        push();
        boolean recipes = RecipeBookSearch.mob(key).isEmpty() && !request.drops()
                && !index.rows(key, request.uses(), request.kind()).isEmpty();
        page = new Page(request, List.of(), key, 0, !recipes);
    }

    private void push() {
        if (history.size() == 32) history.removeLast();
        history.push(page);
    }

    private void go(String key, RecipeBookCommand request) {
        select(key, request);
        render();
    }

    private void render() {
        version++;
        items.clear();
        shown = null;
        actions.clear();
        int pages;
        var request = page.request;
        if (page.key == null) {
            if (request.listed()) relist();
            pages = Math.max(1, Math.ceilDiv(page.keys.size(), PAGE));
            int start = page.number * PAGE;
            for (int i = start; i < Math.min(start + PAGE, page.keys.size()); i++) {
                String key = page.keys.get(i);
                if (request.listed()) {
                    var row = now.get(key);
                    var opens = wide(request);
                    item(i - start, key, row.shown(), row.lore(), () -> {
                        select(key, opens);
                        page = page.at(Math.max(0, index.rows(key, false, opens.kind()).indexOf(row.recipe())));
                        render();
                    });
                    continue;
                }
                if (RecipeBookSearch.mob(key).isPresent()) {
                    mob(i - start, key, List.of());
                    continue;
                }
                int count = index.rows(key, request.uses(), request.kind()).size();
                int from = request.uses() || request.kind() != null ? 0 : index.sources.count(key);
                var lore = new ArrayList<String>();
                if (count > 0 && !request.drops()) lore.add(count + (count == 1 ? " recipe" : " recipes"));
                if (from > 0) lore.add(from + (from == 1 ? " source" : " sources"));
                item(i - start, key, 1, lore, () -> go(key, request));
            }
            if (request.profit()) {
                pays(request);
            } else if (request.now()) {
                if (page.keys.isEmpty()) items.add(new MenuItem(22, "minecraft:barrier", Optional.empty(), 1,
                        "Nothing to craft now", details.values().get(SackStock.STOCK).isPresent() ? List.of()
                                : List.of("Open your sacks once to count them")));
                button(46, "comparator", "Sort: " + sort.label, () -> {
                    sort = sort.next();
                    open(request);
                });
                button(48, "crafting_table", reach.label, () -> {
                    reach = reach.next();
                    open(request);
                });
                button(47, "hopper", "Show every recipe", () -> filter(false, null, false));
                button(50, "gold_ingot", "Crafts that pay", () -> open(paying(request, RecipeKind.CRAFTING)));
            } else {
                if (page.keys.isEmpty()) button(22, "barrier", "No matches", null);
                button(46, "crafting_table", "Can craft now", () -> {
                    push();
                    open(new RecipeBookCommand(request.query(), false, RecipeKind.CRAFTING, "", false, true, false));
                });
                button(47, "hopper", "Kind: " + (request.drops() ? "Drop" : kind(request.kind())), () -> {
                int next = request.kind() == null ? 0 : request.kind().ordinal() + 1;
                boolean last = next == RecipeKind.values().length;
                filter(request.uses(), request.drops() || last ? null : RecipeKind.values()[next],
                        last && !request.uses());
            });
                button(48, "compass", request.uses() ? "Showing: what uses it" : "Showing: what makes it",
                        () -> filter(!request.uses(), request.kind(), false));
            }
        } else if (RecipeBookSearch.mob(page.key).isPresent()) {
            pages = drops(index.sources.mobs.get(RecipeBookSearch.mob(page.key).getAsInt()));
        } else if (page.sources) {
            pages = sources();
        } else {
            var rows = index.rows(page.key, request.uses(), request.kind());
            pages = rows.size();
            recipe(rows.get(page.number));
            int from = request.uses() ? 0 : index.sources.count(page.key);
            if (from > 0) button(46, "iron_sword", from + (from == 1 ? " source" : " sources"), () -> {
                push();
                page = new Page(request, List.of(), page.key, 0, true);
                render();
            });
        }
        if (clock != null && !(page.key == null && request.listed()) && !CraftChoices.SESSION.of(details.values()).saved(details).isEmpty())
            button(50, "chest", "Pinned, shopping list and recent", () -> saved(0));
        if (page.number > 0) button(45, "arrow", "Previous", () -> move(-1));
        if (page.number + 1 < pages) button(53, "arrow", "Next", () -> move(1));
        button(49, "paper", "Page " + (page.number + 1) + "/" + pages, null);
        button(51, "oak_door", "Back", () -> {
            if (!history.isEmpty()) {
                page = history.pop();
                if (page.key == null) {
                    typed = page.request.query();
                }
                render();
            } else close.run();
        });
        button(52, "barrier", "Close", close);
    }

    private static RecipeBookCommand paying(RecipeBookCommand request, RecipeKind kind) {
        return new RecipeBookCommand(request.query(), false, kind, "", false, false, true);
    }

    /** The buttons under what pays, or why there is nothing. */
    private void pays(RecipeBookCommand request) {
        if (page.keys.isEmpty()) {
            boolean npc = details.prices().valuation() == Valuation.NPC;
            boolean market = details.prices().bazaarUpdated().isPresent();
            items.add(new MenuItem(22, "minecraft:barrier", Optional.empty(), 1,
                    npc ? "No market on this profile" : market ? oldPrices().orElse("Nothing pays now") : "No Bazaar prices yet",
                    npc ? List.of("NPCs pay less than the materials cost", "Can craft now counts what you own") : List.of()));
        }
        boolean orders = settings.get(RecipeBook.PRICE).equals("order");
        button(46, "comparator", orders ? "Buy orders, sell offers" : "Buy and sell at once", () -> {
            settings.set(RecipeBook.PRICE, orders ? "instant" : "order");
            open(request);
        });
        button(47, "hopper", "Show every recipe", () -> filter(false, null, false));
        boolean forge = request.kind() == RecipeKind.FORGE;
        button(48, forge ? "anvil" : "crafting_table", forge ? "In the Forge" : "At the crafting table", () ->
                open(paying(request, forge ? RecipeKind.CRAFTING : RecipeKind.FORGE)));
        button(50, "chest", "Can craft now", () ->
                open(new RecipeBookCommand(request.query(), false, RecipeKind.CRAFTING, "", false, true, false)));
    }

    private void move(int delta) {
        page = page.at(page.number + delta);
        render();
    }

    private void filter(boolean uses, RecipeKind kind, boolean drops) {
        open(new RecipeBookCommand(page.request.query(), uses, kind, "", drops));
    }

    /** Every mob and trade the item comes from, best chance first. */
    private int sources() {
        var from = index.sources.drops(page.key);
        var trades = index.sources.trades(page.key);
        int size = from.size() + trades.size();
        int start = page.number * PAGE;
        for (int i = start; i < Math.min(start + PAGE, size); i++) {
            if (i < from.size()) {
                var lore = new ArrayList<String>();
                details.odds().chance(index.sources.mobs.get(from.get(i).mob()), from.get(i).drop(), index.name(page.key), lore, false);
                mob(i - start, RecipeBookSearch.mob(from.get(i).mob()), lore);
            } else {
                var cost = trades.get(i - from.size()).cost();
                item(i - start, cost.key(), cost.count(), List.of("Trade"), openable(cost.key()));
            }
        }
        return Math.max(1, Math.ceilDiv(size, PAGE));
    }

    private int drops(ItemSources.Mob mob) {
        int start = page.number * PAGE;
        for (int i = start; i < Math.min(start + PAGE, mob.drops().size()); i++) {
            var drop = mob.drops().get(i);
            var lore = new ArrayList<String>();
            details.odds().chance(mob, drop, index.name(drop.key()), lore, true);
            double worth = details.worth(mob, drop);
            if (worth > 0) lore.add("~" + Format.coins(worth) + " coins per kill");
            item(i - start, drop.key(), drop.count(), lore, openable(drop.key()));
        }
        double total = mob.drops().stream().mapToDouble(d -> Math.max(0, details.worth(mob, d))).sum();
        var lore = about(mob);
        if (total > 0) lore.add("~" + Format.coins(total) + " coins per kill");
        String basis = details.odds().basis(mob);
        if (!basis.isEmpty()) lore.add(basis);
        String held = details.odds().heldBack(mob);
        if (!held.isEmpty()) lore.add(held);
        items.add(new MenuItem(48, icon(mob), Optional.empty(), 1, mob.name(), lore));
        return Math.max(1, Math.ceilDiv(mob.drops().size(), PAGE));
    }

    private List<String> about(ItemSources.Mob mob) {
        var lore = new ArrayList<String>();
        if (!mob.place().isEmpty()) lore.add(mob.place());
        if (mob.level() > 0) lore.add("Level " + mob.level());
        lore.addAll(mob.needs());
        String needs = details.odds().needs(mob);
        if (!needs.isEmpty()) lore.add(needs);
        return lore;
    }

    private static String icon(ItemSources.Mob mob) {
        String name = " " + mob.name().toLowerCase(Locale.ROOT).replace("'s", "") + " ";
        for (String[] rule : MOBS) {
            for (int i = 1; i < rule.length; i++) {
                if (name.contains(" " + rule[i] + " ")) return "minecraft:" + rule[0] + "_spawn_egg";
            }
        }
        return "minecraft:" + (mob.fished() ? "fishing_rod" : mob.place().equals("The End") ? "enderman_spawn_egg" : "iron_sword");
    }

    private void mob(int slot, String key, List<String> first) {
        var mob = index.sources.mobs.get(RecipeBookSearch.mob(key).getAsInt());
        var lore = new ArrayList<>(first);
        lore.addAll(about(mob));
        items.add(new MenuItem(slot, icon(mob), Optional.empty(), 1, mob.name(), lore));
        if (!key.equals(page.key)) actions.put(slot, () -> go(key, new RecipeBookCommand("", false, null, "")));
    }

    /** Opens the item's own page, null when there is none. */
    private Runnable openable(String key) {
        var request = new RecipeBookCommand(key, false, null, "");
        return key.equals(page.key) || !index.shown(key, request) ? null : () -> go(key, request);
    }

    private void npc(ItemSources.Npc npc) {
        if (waypoints == null) return;
        String place = npc.x() + ", " + npc.y() + ", " + npc.z();
        String name = npc.name().substring(0, Math.min(32, npc.name().length()));
        boolean marked = waypoints.savedOn(npc.island()).stream().anyMatch(w -> w.name().equalsIgnoreCase(name));
        items.add(new MenuItem(48, "minecraft:compass", Optional.empty(), 1,
                (marked ? "Unmark " : "Mark ") + npc.name(), List.of(place)));
        actions.put(48, () -> {
            if (marked) waypoints.remove(npc.island(), name);
            else waypoints.put(npc.island(), new Waypoint(name, npc.x(), npc.y(), npc.z(), MARK));
            render();
        });
    }

    private void recipe(Recipe recipe) {
        for (var part : recipe.inputs()) stack(10 + part.slot() / 3 * 9 + part.slot() % 3, part, true);
        var output = recipe.outputs().getFirst();
        stack(25, output, page.request.uses());
        button(23, "arrow", kind(recipe.kind()), null);
        var lore = new ArrayList<String>();
        pending = details.describe(recipe, lore);
        recipe.where().flatMap(index.sources::npc).ifPresent(this::npc);
        items.add(new MenuItem(40, "minecraft:book", Optional.empty(), 1, kind(recipe.kind()), lore));
        if (clock != null && recipe.kind() == RecipeKind.CRAFTING && !recipe.inputs().isEmpty()) {
            var choices = CraftChoices.SESSION.of(details.values());
            button(39, "crafting_table", "Guide at crafting table", () -> guide(recipe));
            button(41, "tripwire_hook", choices.pinned(recipe) ? "Unpin recipe" : "Pin recipe", () -> {
                choices.toggle(recipe);
                render();
                pending = null;
            });
        }
        if (recipe.kind() == RecipeKind.CRAFTING && output.key().matches("[A-Z0-9_]+(:[0-9]+)?")) {
            shown = recipe;
            button(GAME_PAGE, "golden_pickaxe", "Open Hypixel's recipe page", null);
        }
        if (settings.get(BUY_LIST)) buy(output);
    }

    private void buy(RecipeStack output) {
        String current = settings.get(ShoppingList.ITEMS);
        var pins = PinList.parse(current, ShoppingListBook.MOST).pins();
        String key = ShoppingListBook.targetKey(output.key());
        if (pins.stream().anyMatch(p -> p.query().equalsIgnoreCase(key))) {
            button(47, "emerald", "On shopping list", null);
        } else if (pins.size() >= ShoppingListBook.MOST) {
            button(47, "chest", "Shopping list is full", null);
        } else button(47, "emerald", "Add to shopping list", () -> {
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
        boolean recipes = !index.rows(key, false, null).isEmpty();
        var action = link ? openable(key) : null;
        item(slot, key, stack.count(), action == null ? List.of()
                : List.of(recipes ? "View recipes" : "View sources"), action);
    }

    private void item(int slot, String key, long count, List<String> lore, Runnable action) {
        String icon = key.startsWith("ENCHANTMENT_") ? "enchanted_book" : RecipeBook.petKey(key) ? "player_head" : "paper";
        items.add(new MenuItem(slot, "minecraft:" + icon, Optional.of(key), (int) Math.min(64, count),
                (count > 1 ? count + "× " : "") + index.name(key), lore));
        if (action != null) actions.put(slot, action);
    }

    private void button(int slot, String icon, String name, Runnable action) {
        items.add(new MenuItem(slot, "minecraft:" + icon, Optional.empty(), 1, name, List.of()));
        if (action != null) actions.put(slot, action);
    }
}
