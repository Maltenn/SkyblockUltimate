package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.ClientMenus;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.features.items.StorageLayout.Kind;
import io.github.maltenn.skyblockultimate.features.items.StorageLayout.PageId;
import io.github.maltenn.skyblockultimate.features.items.StoragePage.Slot;
import io.github.maltenn.skyblockultimate.features.items.StorageSearch.Hit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/**
 * {@code /sbu storage}: every remembered page without opening one, all pages at first, then what the words
 * find or the inside of one page. A left click asks the platform to open the real page with one command.
 */
final class StorageMenu implements ClientMenus.Model {
    private static final int PAGE = 45;
    private static final int PLACES = 6;
    private static final long MINUTE = 60_000;

    private record Group(List<Hit> hits, long count, double worth, boolean named) {}

    private final StorageStore store;
    private final StorageSearch finder;
    private final LongSupplier clock;
    private final BooleanSupplier rift;
    private final Consumer<String> opened;
    private final Runnable close;
    private final Runnable closed;
    private final List<MenuItem> items = new ArrayList<>();
    private final Map<Integer, PageId> targets = new HashMap<>();
    private final Map<Integer, Runnable> actions = new HashMap<>();
    private String words;
    private PageId inside;
    private int offset;
    private long version;
    private long drawnVersion;
    private long drawnAt;
    private boolean drawnRift;

    /**
     * @param opened told the words after the command of a page went out
     * @param close closes the screen
     * @param closed told that it closed
     */
    StorageMenu(StorageStore store, StorageSearch finder, LongSupplier clock, BooleanSupplier rift, String words,
                Consumer<String> opened, Runnable close, Runnable closed) {
        this.store = store;
        this.finder = finder;
        this.clock = clock;
        this.rift = rift;
        this.words = words;
        this.opened = opened;
        this.close = close;
        this.closed = closed;
        render();
    }

    @Override public int rows() { return 6; }
    @Override public String title() { return inside == null ? "Stored items" : inside.label(); }
    @Override public long version() { return version; }
    @Override public List<MenuItem> items() { return List.copyOf(items); }
    @Override public Optional<String> searchText() { return Optional.of(words); }
    @Override public void closed() { closed.run(); }

    @Override public void search(String text) {
        words = text;
        inside = null;
        offset = 0;
        render();
    }

    @Override public void tick() {
        if (!store.ready()) close.run();
        else if (store.version() != drawnVersion || clock.getAsLong() - drawnAt >= MINUTE
                || rift.getAsBoolean() != drawnRift) render();
    }

    @Override public Optional<MenuButton> command(int slot) {
        var id = targets.get(slot);
        return id == null || rift.getAsBoolean() ? Optional.empty() : id.open();
    }

    @Override public void sent(int slot) {
        if (!words.isBlank()) opened.accept(words.strip());
    }

    @Override public void click(int slot, int button) {
        var action = button == 0 ? actions.get(slot) : null;
        if (action != null) action.run();
        else if (targets.containsKey(slot) && inside == null && store.get(targets.get(slot)).isPresent()) {
            inside = targets.get(slot);
        } else return;
        render();
    }

    private void render() {
        version++;
        drawnVersion = store.version();
        drawnAt = clock.getAsLong();
        drawnRift = rift.getAsBoolean();
        items.clear();
        targets.clear();
        actions.clear();
        if (inside != null && store.get(inside).isEmpty()) inside = null;
        if (inside != null) inside(store.get(inside).get());
        else if (words.isBlank()) pages();
        else results();
    }

    /** Ender Chest, Backpacks and Rift Storage in rows of nine, as the Storage menu has them. */
    private void pages() {
        var known = new TreeMap<PageId, Optional<StoragePage>>();
        store.unseen().forEach(id -> known.put(id, Optional.empty()));
        store.pages().forEach(page -> known.put(page.id(), Optional.of(page)));
        known.forEach((id, page) -> {
            int row = switch (id.kind()) {
                case ENDER -> 0;
                case BACKPACK -> 9;
                case RIFT -> 27;
            };
            var lore = new ArrayList<>(grey(StoragePanel.about(page, id, drawnAt, false)));
            lore.add("");
            hints(lore, id, page.isPresent());
            String icon = StoragePanel.icon(page, id);
            boolean plain = icon.startsWith("minecraft:");
            items.add(new MenuItem(row + id.number() - 1, plain ? icon : "minecraft:chest",
                    plain ? Optional.empty() : Optional.of(icon), id.number(), "§f" + id.label(), lore));
            targets.put(row + id.number() - 1, id);
        });
        if (known.isEmpty()) button(22, "paper", "§fNothing seen yet", List.of("§7Open your storage once"), null);
        else about(List.of("§7" + StoragePanel.pages(store.pages().size()) + " · "
                + store.pages().stream().mapToInt(StoragePage::free).sum() + " slots free"));
    }

    private void hints(List<String> lore, PageId id, boolean seen) {
        if (id.open().isPresent() && !drawnRift) lore.add("§eLeft click: open");
        if (seen) lore.add("§eRight click: look inside");
    }

    private void results() {
        var found = finder.find(words.strip());
        var groups = new LinkedHashMap<String, List<Hit>>();
        for (var hit : found.hits()) {
            var slot = hit.slot();
            groups.computeIfAbsent(slot.priceKey().orElse(slot.itemId()) + "\n" + slot.name(), key -> new ArrayList<>())
                    .add(hit);
        }
        var sorted = groups.values().stream().map(hits -> new Group(hits,
                        hits.stream().mapToLong(hit -> hit.slot().count()).sum(),
                        hits.stream().mapToDouble(hit -> finder.worth(hit.slot()).orElse(0)).sum(), hits.getFirst().named()))
                .sorted(Comparator.comparing((Group group) -> !group.named)
                        .thenComparing(Comparator.comparingDouble(Group::worth).reversed())).toList();
        offset = Math.clamp(offset, 0, Math.max(0, (sorted.size() - 1) / PAGE));
        for (int i = offset * PAGE; i < Math.min(sorted.size(), (offset + 1) * PAGE); i++) show(i % PAGE, sorted.get(i));
        if (offset > 0) button(48, "arrow", "§fPrevious", List.of(), () -> offset--);
        if ((offset + 1) * PAGE < sorted.size()) button(50, "arrow", "§fNext", List.of(), () -> offset++);
        if (found.isEmpty()) button(22, "barrier", "§fNot found", List.of(), null);
        double worth = sorted.stream().mapToDouble(Group::worth).sum();
        var lines = new ArrayList<String>();
        if (!found.isEmpty()) lines.add("§7" + Format.shortNumber(found.items()) + " in "
                + StoragePanel.pages(found.pages().size()) + (worth > 0 ? " · §6" + Format.coins(worth) : ""));
        about(lines);
    }

    private void show(int position, Group group) {
        var places = new TreeMap<PageId, Long>();
        for (var hit : group.hits) places.merge(hit.page(), (long) hit.slot().count(), Long::sum);
        // The page with the most of it first: that is the one a left click opens.
        var order = places.entrySet().stream().sorted(Map.Entry.<PageId, Long>comparingByValue().reversed()).toList();
        PageId most = order.getFirst().getKey();
        var lore = new ArrayList<String>();
        // The closing bracket keeps each place on its own line: the item card joins lines that look wrapped.
        order.stream().limit(PLACES).forEach(place -> lore.add("§b" + place.getKey().label()
                + (group.count > 1 ? " §f×" + place.getValue() : "") + " §8(" + age(place.getKey()) + ")"));
        if (places.size() > PLACES) lore.add("§8+" + (places.size() - PLACES) + " more");
        if (group.worth > 0) lore.add("§7Worth §6" + Format.coins(group.worth));
        lore.add("");
        if (most.open().isPresent() && !drawnRift) lore.add("§eLeft click: open " + most.label());
        lore.add("§eRight click: look inside");
        Slot slot = group.hits.getFirst().slot();
        if (!slot.lore().isEmpty()) {
            lore.add("");
            lore.addAll(slot.lore());
        }
        item(position, slot, (int) Math.min(64, group.count),
                slot.title() + (group.count > 1 ? " §7×" + Format.shortNumber(group.count) : ""), lore);
        targets.put(position, most);
    }

    private String age(PageId id) {
        return store.get(id).map(page -> StoragePanel.ago(drawnAt - page.seenMillis())).orElse("");
    }

    private void inside(StoragePage page) {
        for (Slot slot : page.slots()) {
            var lore = new ArrayList<>(slot.lore());
            finder.worth(slot).ifPresent(worth -> {
                lore.add("");
                lore.add("§7Worth §6" + Format.coins(worth));
            });
            item(slot.index(), slot, slot.count(), slot.title(), lore);
        }
        var all = store.pages().stream().map(StoragePage::id).toList();
        int at = all.indexOf(page.id());
        if (at > 0) button(48, "arrow", "§f" + all.get(at - 1).label(), List.of(), () -> inside = all.get(at - 1));
        if (at + 1 < all.size()) button(50, "arrow", "§f" + all.get(at + 1).label(), List.of(), () -> inside = all.get(at + 1));
        button(45, "oak_door", "§fBack", List.of(), () -> inside = null);
        button(49, "clock", "§f" + page.id().label(), grey(StoragePanel.about(Optional.of(page), page.id(), drawnAt, false)), null);
        if (page.id().open().isPresent() && !drawnRift) {
            button(53, page.id().kind() == Kind.ENDER ? "ender_chest" : "chest", "§fOpen " + page.id().label(), List.of(), null);
            targets.put(53, page.id());
        }
    }

    /** The line below: what was counted, and what it cannot know. */
    private void about(List<String> first) {
        var lore = new ArrayList<>(first);
        store.pages().stream().min(Comparator.comparingLong(StoragePage::seenMillis)).ifPresent(page -> lore.add(
                "§7Oldest: " + page.id().label() + ", " + StoragePanel.ago(drawnAt - page.seenMillis())));
        if (!store.unseen().isEmpty()) lore.add("§6" + StoragePanel.pages(store.unseen().size()) + " never opened");
        if (store.namesOnly() > 0) lore.add("§6" + StoragePanel.pages(store.namesOnly()) + " known by names only");
        button(49, "clock", "§fAs last seen", lore, null);
    }

    private static List<String> grey(List<String> lines) {
        return lines.stream().map(line -> line.startsWith("§") ? line : "§7" + line).toList();
    }

    private void item(int position, Slot slot, int count, String name, List<String> lore) {
        items.add(new MenuItem(position, slot.itemId(), slot.priceKey(), count, name, lore));
    }

    private void button(int slot, String icon, String name, List<String> lore, Runnable action) {
        items.add(new MenuItem(slot, "minecraft:" + icon, Optional.empty(), 1, name, lore));
        if (action != null) actions.put(slot, action);
    }
}
