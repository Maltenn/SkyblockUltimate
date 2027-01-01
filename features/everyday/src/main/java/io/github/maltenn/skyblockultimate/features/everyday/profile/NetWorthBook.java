package io.github.maltenn.skyblockultimate.features.everyday.profile;

import static io.github.maltenn.skyblockultimate.features.everyday.profile.NetWorth.Category.*;
import com.google.gson.Gson;
import io.github.maltenn.skyblockultimate.api.estimate.ItemEstimate;
import io.github.maltenn.skyblockultimate.api.estimate.UpgradeValue;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.features.everyday.profile.NetWorth.*;
import io.github.maltenn.skyblockultimate.features.everyday.profile.NetWorth.Stack;
import java.util.*;
import java.util.regex.Pattern;

final class NetWorthBook {
    private static final Gson JSON = new Gson();
    /** The age is shown in minutes. */
    private static final long REFRESH = 60_000;
    private record Page(Category category, int index) {
        Page { Objects.requireNonNull(category); }
    }
    private static final Page STORAGE_SUM = new Page(STORAGE, -1);
    private record Reading(Page page, Holding data) {}
    private final Map<Page, Holding> pages = new LinkedHashMap<>();
    private final Prices prices;
    /** Pages of the Pets menu from before its order was changed, above the number of any real page. */
    private static final int BEFORE = 1_000;
    private int worn;
    /** What the Sort button said when the pets were read. */
    private List<String> petOrder;
    private NetWorthPrices live;
    /** The carried items as last read, by slot: one stack changes at a time, and reading one goes through its lore. */
    private final SkyblockItem[] carried = new SkyblockItem[36];
    private final Stack[] carriedStacks = new Stack[36];
    private Pattern soulbound;
    private ItemUpgrades costs;
    private boolean healed;
    private boolean sharedStorage;
    // Only the current reading of each page, never serialized. Revisit it when late quotes arrive.
    private final Map<Page, List<SkyblockItem>> sources = new HashMap<>();

    void costs(ItemUpgrades costs) { this.costs = costs; }

    boolean healed() {
        boolean result = healed;
        healed = false;
        return result;
    }

    boolean reprice() {
        boolean changed = false;
        // Keep the existing slot cache warm. Bare stacks need no new key, lore scan or allocation.
        for (int i = 0; i < carried.length; i++) {
            if (carried[i] == null) continue;
            var value = ItemEstimate.resale(carried[i], prices, costs);
            var old = carriedStacks[i];
            if (value.equals(old.upgrades())) continue;
            carriedStacks[i] = new Stack(old.key(), old.uuid(), old.name(), old.count(), old.soulbound(), value);
            changed = true;
        }
        if (changed) {
            var page = new Page(INVENTORY, 0);
            var stacks = Arrays.stream(carriedStacks).filter(Objects::nonNull).toList();
            pages.put(page, new Holding(pages.get(page).seen(), stacks, null));
        }
        for (var entry : sources.entrySet()) {
            var page = entry.getKey();
            var old = pages.get(page);
            if (old == null) continue;
            var items = entry.getValue().stream().map(this::stack).toList();
            changed |= put(page.category, page.index, old.seen(), items, old.lump());
        }
        return changed;
    }

    void pricing(NetWorthPrices pricer) { live = pricer; }
    /** @param baitPages false in older files, where the Bait Bag was saved over the Fishing Bag's pages */
    private record Saved(int worn, List<Reading> readings, boolean baitPages, List<String> petOrder) {}

    NetWorthBook(Prices prices) { this.prices = prices; }

    static NetWorthBook load(Prices prices, String json) {
        var book = new NetWorthBook(prices);
        if (json.isBlank()) return book;
        try {
            var saved = JSON.fromJson(json, Saved.class);
            book.worn = saved.worn;
            book.petOrder = saved.petOrder;
            for (var r : saved.readings) {
                // Nobody can tell which of the two bags this was. Kept, the Bait Bag would soon count twice.
                if (!saved.baitPages && r.page != null && r.page.category == FISHING_BAG) continue;
                book.pages.put(Objects.requireNonNull(r.page), Objects.requireNonNull(r.data));
            }
            return book;
        } catch (RuntimeException malformed) {
            return new NetWorthBook(prices);
        }
    }

    void merge(NetWorthBook early) {
        if (early.petOrder != null) reorder(early.petOrder);
        early.pages.forEach((page, reading) -> pages.merge(page, reading,
                (saved, recent) -> saved.seen() > recent.seen() || recent.seen() - saved.seen() < REFRESH
                        && recent.items().equals(saved.items()) && Objects.equals(recent.lump(), saved.lump())
                        ? saved : recent));
        early.sources.forEach((page, items) -> {
            if (pages.get(page).items().equals(early.pages.get(page).items())) sources.put(page, items);
        });
        var inventory = new Page(INVENTORY, 0);
        if (early.pages.containsKey(inventory) && pages.get(inventory).items().equals(early.pages.get(inventory).items())) {
            System.arraycopy(early.carried, 0, carried, 0, carried.length);
            System.arraycopy(early.carriedStacks, 0, carriedStacks, 0, carried.length);
        }
        sharedStorage = early.sharedStorage;
        island = early.island;
        if (early.worn > 0) worn = early.worn;
        settled();
        if (itemized()) pages.remove(STORAGE_SUM);
    }

    String save(Sheet sheet) {
        var names = new HashSet<Stack>();
        for (var part : sheet.parts()) part.top().forEach(r -> names.add(r.stack()));
        var readings = new ArrayList<Reading>();
        // A single sum cannot be repriced or split when upgrades are disabled.
        boolean keepStorage = !sharedStorage || pages.entrySet().stream().anyMatch(e -> opened(e.getKey())
                && e.getValue().items().stream().anyMatch(s ->
                        s.uuid() != null && newest.getOrDefault(s.uuid(), 0L) <= e.getValue().seen()
                                || s.upgrades() != null && !s.upgrades().equals(UpgradeValue.NONE)));
        pages.forEach((page, h) -> {
            if (page.category == ISLAND_CHESTS || opened(page) && !keepStorage) return;
            var compact = h.items().stream().map(s -> page.category == EQUIPMENT || names.contains(s) || s.key().isEmpty() ? s :
                    new Stack(s.key(), s.uuid(), null, s.count(), s.soulbound(), s.upgrades())).toList();
            readings.add(new Reading(page, new Holding(h.seen(), compact, h.lump())));
        });
        if (itemized() && !keepStorage) {
            sheet.parts().stream().filter(part -> part.category() == STORAGE).findFirst().ifPresent(part ->
                    readings.add(new Reading(STORAGE_SUM, new Holding(part.seen(), List.of(), (double) part.value()))));
        }
        return JSON.toJson(new Saved(worn, readings, true, petOrder));
    }

    private final Map<String, Long> newest = new HashMap<>();

    /** The last answer, with the pages it came from in their order. */
    private Map<Category, Holding> held;
    private Page[] heldPages = {};
    private Holding[] heldFrom = {};
    private int heldWorn;

    /** The purse changes with every coin, the items rarely: only a change to those resolves the copies again. */
    Map<Category, Holding> holdings() {
        if (held != null && onlyPurse()) return held;
        held = resolve();
        heldPages = pages.keySet().toArray(Page[]::new);
        heldFrom = pages.values().toArray(Holding[]::new);
        heldWorn = worn;
        return held;
    }

    /** Whether nothing but the purse is different since then, which is taken over here. Pages and holdings never change in place. */
    private boolean onlyPurse() {
        if (heldWorn != worn || heldPages.length != pages.size()) return false;
        int i = 0;
        Holding purse = null;
        for (var entry : pages.entrySet()) {
            if (entry.getKey() != heldPages[i]) return false;
            if (entry.getKey().category == PURSE) purse = entry.getValue();
            else if (entry.getValue() != heldFrom[i]) return false;
            i++;
        }
        if (purse != null) held.put(PURSE, purse);
        return true;
    }

    private Map<Category, Holding> resolve() {
        var items = new EnumMap<Category, List<Stack>>(Category.class);
        var seen = new EnumMap<Category, Long>(Category.class);
        var lumps = new EnumMap<Category, Double>(Category.class);
        boolean before = pages.keySet().stream().anyMatch(NetWorthBook::before);
        // Resolve moves before collapsing pages to their oldest age. Equal timestamps retain
        // the usual category precedence in NetWorth.compute.
        newest.clear();
        pages.forEach((page, h) -> {
            if (before && page.category == PETS && !before(page) || page.category == WARDROBE && page.index == worn) return;
            for (var stack : h.items()) if (stack.uuid() != null) newest.merge(stack.uuid(), h.seen(), Math::max);
        });
        pages.forEach((page, h) -> {
            Category c = page.category;
            if (before && c == PETS && !before(page)) return;
            if (h.items().isEmpty() && h.lump() == null) return;
            var list = items.computeIfAbsent(c, ignored -> new ArrayList<>());
            if (c != WARDROBE || page.index != worn) {
                int start = list.size();
                for (var stack : h.items()) {
                    if (stack.uuid() == null || newest.get(stack.uuid()) == h.seen()) list.add(stack);
                }
                if (start == list.size() && h.lump() == null) return;
            }
            seen.merge(c, h.seen(), Math::min);
            if (h.lump() != null) lumps.put(c, h.lump());
        });
        var result = new EnumMap<Category, Holding>(Category.class);
        // The wardrobe estimate includes the worn pieces. If a newer reading displaced one,
        // adding this fallback would count it a second time.
        if (pages.entrySet().stream().anyMatch(e -> e.getKey().category == ARMOR
                && e.getValue().items().stream().anyMatch(s -> s.uuid() != null
                        && newest.get(s.uuid()) > e.getValue().seen()))) lumps.remove(ARMOR);
        seen.forEach((c, time) -> result.put(c, new Holding(time, items.get(c), lumps.get(c))));
        return result;
    }

    /**
     * Read from the game itself just now. The others are what another feature remembers, handed out again
     * after every warp.
     */
    private static boolean seenNow(Category c, int index) {
        return c == PURSE || index >= 0 && c != EQUIPMENT;
    }

    /** An Ender Chest page or Backpack whose items are known, in place of the sum of all. */
    private static boolean opened(Page page) { return page.category == STORAGE && page.index > 0; }

    private static boolean before(Page page) { return page.category == PETS && page.index > BEFORE; }

    /**
     * Another order puts other pets on every page. The pets read before count until as many pages are read again, or pets
     * worth billions would be missing or count twice.
     */
    private void reorder(List<String> order) {
        if (petOrder != null && !petOrder.equals(order)) {
            var old = new LinkedHashMap<Page, Holding>();
            pages.forEach((page, h) -> { if (page.category == PETS && !before(page)) old.put(page, h); });
            boolean kept = pages.keySet().stream().anyMatch(NetWorthBook::before);
            old.forEach((page, h) -> {
                pages.remove(page);
                if (!kept) pages.put(new Page(PETS, BEFORE + page.index), h);
            });
        }
        petOrder = order;
    }

    /** Whether the pets of the old order were let go. */
    private boolean settled() {
        long read = pages.keySet().stream().filter(page -> page.category == PETS && !before(page)).count();
        long old = pages.keySet().stream().filter(NetWorthBook::before).count();
        return old > 0 && read >= old && pages.keySet().removeIf(NetWorthBook::before);
    }

    private boolean itemized() { return pages.keySet().stream().anyMatch(NetWorthBook::opened); }

    // The island book owns persistence. A publication replaces the entire set, including
    // forgotten and broken chests. Never stamp a warp with the time of the warp.
    private IslandChestStock island;

    /** Only requested for the few ranked rows on the open page. Equal stacks may have different ages. */
    long chestSeen(Stack stack) {
        for (var entry : pages.entrySet()) {
            if (entry.getKey().category != ISLAND_CHESTS) continue;
            for (var item : entry.getValue().items()) if (item == stack) return entry.getValue().seen();
        }
        return 0;
    }

    private boolean chests(IslandChestStock stock) {
        if (Objects.equals(island, stock)) return false;
        island = stock;
        boolean changed = pages.keySet().removeIf(p -> p.category == ISLAND_CHESTS);
        if (stock == null) return changed;
        int index = 0;
        for (var chest : stock.chests()) {
            if (chest.entries().isEmpty()) continue;
            var stacks = chest.entries().stream().map(e -> new Stack(e.copyKey(), e.fingerprint().orElse(null),
                    e.name(), e.count(), e.soulbound(), e.upgrades())).toList();
            pages.put(new Page(ISLAND_CHESTS, index++), new Holding(chest.seenMillis(), stacks, null));
        }
        return changed || index > 0;
    }

    private boolean storage(StorageStock stock) {
        sharedStorage = true;
        sources.keySet().removeIf(NetWorthBook::opened);
        var now = new HashSet<Page>();
        boolean changed = false;
        for (var page : stock.pages()) {
            // The Rift's own pages hold nothing that sells for coins.
            int first = switch (page.storage()) {
                case "ender_chest" -> 0;
                case "backpack" -> 100;
                case "personal_vault" -> 200;
                default -> -1;
            };
            if (first < 0) continue;
            int index = first + page.number();
            now.add(new Page(STORAGE, index));
            changed |= put(STORAGE, index, page.readMillis(), page.entries().stream().map(entry -> new Stack(
                    entry.copyKey(), entry.fingerprint().orElse(null), entry.name(), Math.max(1, entry.count()),
                    entry.soulbound(), entry.upgrades())).toList(), null);
        }
        changed |= pages.keySet().removeIf(page -> opened(page) && !now.contains(page));
        if (!now.isEmpty()) changed |= pages.remove(STORAGE_SUM) != null;
        return changed;
    }

    private boolean put(Category c, int index, long now, List<Stack> stacks, Double lump) {
        var page = new Page(c, index);
        var old = pages.get(page);
        if (old != null && old.items().equals(stacks) && Objects.equals(old.lump(), lump)) {
            if (now == old.seen()) return false;
            // Even within a minute, the latest observation can change which copy counts.
            if (c != SACKS && (now - old.seen() < REFRESH || !seenNow(c, index))
                    && stacks.stream().noneMatch(s -> s.uuid() != null
                    && (c == STORAGE || newest.getOrDefault(s.uuid(), 0L) > old.seen()))) return false;
        }
        if (old != null) {
            for (var item : old.items()) {
                if (item.upgrades() != null) continue;
                healed |= stacks.stream().anyMatch(s -> s.upgrades() != null && s.upgrades().coins() > 0);
                break;
            }
        }
        pages.put(page, new Holding(now, stacks, lump));
        return true;
    }

    private Stack stack(SkyblockItem item) {
        String key = prices.copyKey(item);
        if (live != null) live.observe(key, item);
        return new Stack(key, item.uuid().filter(s -> !s.isBlank()).map(StorageStock::fingerprint)
                .orElse(null), item.name(), Math.max(1, item.count()), NetWorthPatterns.bound(item),
                ItemEstimate.resale(item, prices, costs));
    }

    private boolean read(Category category, int index, long now, List<SkyblockItem> items) {
        var page = new Page(category, index);
        var previous = sources.put(page, List.copyOf(items));
        var old = pages.get(page);
        var stacks = new ArrayList<Stack>(items.size());
        for (int i = 0; i < items.size(); i++) {
            var item = items.get(i);
            stacks.add(previous != null && old != null && i < previous.size() && item.equals(previous.get(i))
                    ? old.items().get(i) : stack(item));
        }
        return put(category, index, now, stacks, null);
    }

    boolean inventory(InventorySnapshot snapshot, long now) {
        if (soulbound != NetWorthPatterns.SOULBOUND.compiled()) {
            soulbound = NetWorthPatterns.SOULBOUND.compiled();
            Arrays.fill(carried, null);
        }
        var stacks = new ArrayList<Stack>(carried.length);
        for (int slot = 0; slot < carried.length; slot++) {
            var item = snapshot.slots().get(slot);
            // The arrow in the last slot only shows what the quiver holds, and that is counted on its own.
            if (item == null || item.attribute("quiver_arrow").isPresent()) {
                carried[slot] = null;
                carriedStacks[slot] = null;
                continue;
            }
            if (!item.equals(carried[slot])) {
                carriedStacks[slot] = stack(item);
                carried[slot] = item;
            } else if (live != null) live.observe(carriedStacks[slot].key(), item);
            stacks.add(carriedStacks[slot]);
        }
        return put(INVENTORY, 0, now, stacks, null);
    }

    boolean value(String id, Object value, long now) {
        if (id.equals("items.island_chest_stock")) return chests((IslandChestStock) value);
        if (id.startsWith("skyblock.armor_")) {
            int i = ProfileCapture.ARMOR.indexOf(id.substring("skyblock.armor_".length()));
            if (i < 0) return false;
            if (value == null) {
                sources.remove(new Page(ARMOR, i));
                return pages.remove(new Page(ARMOR, i)) != null;
            }
            return read(ARMOR, i, now, List.of((SkyblockItem) value));
        }
        if (value == null) {
            if (id.equals("items.storage_stock")) sharedStorage = false;
            if (id.equals("wardrobe.slot")) {
                boolean changed = worn != 0;
                worn = 0;
                return changed;
            }
            if (id.equals("wardrobe.value")) return pages.remove(new Page(ARMOR, -1)) != null;
            if (id.equals("items.museum_value")) return pages.remove(new Page(MUSEUM, -1)) != null;
            return false;
        }
        if (id.startsWith("items.equipment_")) {
            int i = ProfileCapture.EQUIPMENT.indexOf(id.substring("items.equipment_".length()));
            if (i < 0) return false;
            String name = value.toString();
            var page = new Page(EQUIPMENT, i);
            var old = pages.get(page);
            if (old != null && old.items().getFirst().name() != null && old.items().getFirst().name().equals(name)) return false;
            sources.remove(page);
            if (name.isBlank() || name.equals("Empty")) return pages.remove(new Page(EQUIPMENT, i)) != null;
            return put(EQUIPMENT, i, now, List.of(new Stack(prices.idForName(name).orElse(""), null, name, 1, false)), null);
        }
        if (value instanceof StorageStock stock) return storage(stock);
        if (id.equals("items.essence_owned") && value instanceof Map<?, ?> owned) {
            var stacks = new ArrayList<Stack>();
            owned.forEach((type, amount) -> {
                if (amount instanceof Number n && n.longValue() > 0) {
                    stacks.add(new Stack("ESSENCE_" + type.toString().toUpperCase(Locale.ROOT), null, null, n.longValue(), false));
                }
            });
            stacks.sort(Comparator.comparing(Stack::key));
            return !stacks.isEmpty() && put(ESSENCE, -1, now, stacks, null);
        }
        if (id.equals("items.storage_base_value") && itemized()) return false;
        if (value instanceof SackStock stock) {
            long seen = now;
            var stacks = new ArrayList<Stack>();
            for (var entry : stock.entries()) {
                if (entry.amount() <= 0) continue;
                if (entry.readMillis() > 0) seen = Math.min(seen, entry.readMillis());
                stacks.add(new Stack(entry.itemId().or(() -> prices.idForName(entry.name())).orElse(""),
                        null, entry.name(), entry.amount(), false));
            }
            return put(SACKS, 0, seen, stacks, null);
        }
        if (id.equals("wardrobe.slot")) {
            int next = ((Number) value).intValue();
            boolean changed = next != worn;
            worn = next;
            return changed && pages.keySet().stream().anyMatch(p -> p.category == WARDROBE);
        }
        if (id.equals("skyblock.bank")) {
            var bank = NetWorth.bank(value.toString());
            return bank.isPresent() ? put(BANK, 0, now, List.of(), bank.getAsDouble())
                    : pages.remove(new Page(BANK, 0)) != null;
        }
        Category c = switch (id) {
            case "skyblock.purse" -> PURSE;
            case "items.storage_base_value" -> STORAGE;
            case "items.museum_value" -> MUSEUM;
            case "foraging.box_value" -> SHARDS;
            case "wardrobe.value" -> ARMOR;
            default -> null;
        };
        return c != null && put(c, -1, now, List.of(), ((Number) value).doubleValue());
    }

    /** When all storage readers are disabled, retain the full items supplied by the menu panel itself. */
    private boolean storage(MenuContents contents, Menu menu, long now) {
        int index;
        int first = 9;
        if (menu.type().equals("ender_chest")) {
            var match = StorageStock.ENDER.compiled().matcher(menu.title());
            if (!match.matches()) return false;
            index = match.group("page") == null ? 1 : Integer.parseInt(match.group("page"));
            if (index > 9) return false;
        } else if (menu.type().equals("backpack")) {
            var match = StorageStock.BACKPACK.compiled().matcher(menu.title());
            if (!match.matches()) return false;
            index = 100 + Integer.parseInt(match.group("slot"));
            if (index > 118) return false;
        } else {
            if (StorageStock.visited(menu)) return false;
            index = 201;
            first = 0;
        }
        if (menu.items().isEmpty()) return false;
        var full = contents.items().iterator();
        var items = new ArrayList<SkyblockItem>();
        for (var slot : menu.items()) {
            if (slot.skyblockId().isEmpty()) continue;
            if (!full.hasNext()) return false;
            var item = full.next();
            if (!slot.skyblockId().get().equals(item.id())) return false;
            if (slot.slot() >= first && slot.slot() < first + 45) items.add(item);
        }
        if (full.hasNext()) return false;
        pages.remove(STORAGE_SUM);
        return read(STORAGE, index, now, items);
    }

    boolean menu(MenuContents contents, long now) {
        var menu = contents.menu().orElseThrow();
        if (!sharedStorage && (menu.type().equals("ender_chest") || menu.type().equals("backpack")
                || StorageStock.VAULT.compiled().matcher(menu.title()).matches())) return storage(contents, menu, now);
        if (menu.type().equals("equipment_and_stats")) {
            boolean changed = false;
            var pieces = new HashMap<Integer, SkyblockItem>();
            var ambiguous = new HashSet<Integer>();
            for (var item : contents.items()) {
                String type = item.type().toLowerCase(Locale.ROOT);
                int i = ProfileCapture.EQUIPMENT.indexOf(type.equals("bracelet") ? "gloves" : type);
                if (i >= 0 && pieces.put(i, item) != null) ambiguous.add(i);
            }
            for (var piece : pieces.entrySet()) {
                if (!ambiguous.contains(piece.getKey())) changed |= read(EQUIPMENT, piece.getKey(), now, List.of(piece.getValue()));
            }
            return changed;
        }
        Category c = switch (menu.type()) {
            case "wardrobe" -> WARDROBE;
            case "accessory_bag" -> ACCESSORIES;
            case "pets" -> PETS;
            case "quiver" -> QUIVER;
            default -> null;
        };
        String detail = menu.titleDetail().orElse("1/1");
        int first = 0;
        if (c == null) {
            var bag = NetWorthPatterns.BAG.compiled().matcher(menu.title());
            if (!bag.matches()) return false;
            c = bag.group("bag").equals("Potion Bag") ? POTION_BAG : FISHING_BAG;
            // The Bait Bag counts with the Fishing Bag but keeps pages of its own, or each would replace the other.
            if (bag.group("bag").equals("Bait Bag")) first = BAIT_PAGES;
            if (bag.group("page") != null) detail = bag.group("page") + "/" + bag.group("count");
            else if (bag.group("lastpage") != null) detail = bag.group("lastpage") + "/" + bag.group("lastcount");
        }
        return menu(contents, menu, c, detail, first, now);
    }

    /** The Bait Bag's pages start after this many of the Fishing Bag. */
    private static final int BAIT_PAGES = 50;

    private boolean menu(MenuContents contents, Menu menu, Category c, String detail, int first, long now) {
        if (menu.items().isEmpty() || c == PETS && menu.title().contains("\"")) return false;
        // The Forge's pet choice has the same title, without the title icon (SkyHanni PetStorageApi.kt mainMenuInventory).
        if (c == PETS && menu.item(4).filter(icon -> icon.name().strip().equals("Pets")).isEmpty()) return false;
        int slash = detail.indexOf('/');
        int page, count;
        try {
            page = Integer.parseInt(detail.substring(0, slash));
            count = Integer.parseInt(detail.substring(slash + 1));
        } catch (IllegalArgumentException | IndexOutOfBoundsException invalid) { return false; }
        List<String> order = c == PETS ? menu.items().stream().filter(item -> item.slot() >= menu.slots() - 9
                && item.name().equals("Sort")).findFirst().map(item -> item.lore()).orElse(null) : null;
        // Half loaded: nobody can tell yet in which order these are.
        if (c == PETS && order == null && petOrder != null) return false;
        if (page < 1 || page > count || count > (c == FISHING_BAG ? BAIT_PAGES : 99)) return false;
        int width = c == WARDROBE ? 9 : 1;
        var columns = new ArrayList<List<SkyblockItem>>();
        for (int i = 0; i < width; i++) columns.add(new ArrayList<>());
        // Full items omit empty slots. Pair in slot order and ignore transitional frames.
        var full = contents.items().iterator();
        for (var slot : menu.items()) {
            if (slot.skyblockId().isEmpty()) continue;
            if (!full.hasNext()) return false;
            var item = full.next();
            if (!slot.skyblockId().get().equals(item.id())) return false;
            if (c == WARDROBE && slot.slot() >= 36 || c == PETS && item.pet().isEmpty()) continue;
            if (slot.slot() < menu.slots() - 9) columns.get(slot.slot() % width).add(item);
        }
        if (full.hasNext()) return false;
        if (order != null) reorder(order);
        int end = c == FISHING_BAG ? first + BAIT_PAGES : c == PETS ? BEFORE : Integer.MAX_VALUE;
        boolean changed = pages.keySet().removeIf(p -> p.category == c && p.index > first + count * width
                && p.index <= end);
        for (int i = 0; i < width; i++) {
            changed |= read(c, first + (page - 1) * width + i + 1, now, columns.get(i));
        }
        if (c == PETS) changed |= settled();
        sources.keySet().retainAll(pages.keySet());
        return changed;
    }
}
