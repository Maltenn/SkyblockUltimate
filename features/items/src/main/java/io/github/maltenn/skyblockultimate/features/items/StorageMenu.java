package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.ClientMenus;
import io.github.maltenn.skyblockultimate.api.item.ItemPages;
import io.github.maltenn.skyblockultimate.api.item.ItemTip;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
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
import java.util.Set;
import java.util.TreeMap;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.stream.Collectors;

/**
 * {@code /sbu storage}: every remembered page without opening one. Either all of them at once as item grids,
 * where the words dim what they do not mean, or as a list: the pages, the results merged over pages, or the
 * inside of one page. A left click asks the platform to open the real page with one command.
 */
final class StorageMenu implements ClientMenus.Model {
    private static final int PAGE = 45;
    private static final int PLACES = 6;
    private static final long MINUTE = 60_000;
    /** The button for the other view. */
    private static final int VIEW = 53;

    private record Group(List<Hit> hits, long count, double worth, boolean named) {}

    /** A page's items as pictures, kept until the page holds something else. */
    private record Pictures(List<Slot> slots, List<ItemPages.Item> items) {}

    private final StorageStore store;
    private final StorageSearch finder;
    private final Settings settings;
    private final LongSupplier clock;
    private final BooleanSupplier rift;
    private final Consumer<String> opened;
    private final Runnable close;
    private final Runnable closed;
    private final List<MenuItem> items = new ArrayList<>();
    private final Map<Integer, PageId> targets = new HashMap<>();
    private final Map<Integer, Runnable> actions = new HashMap<>();
    private final Map<PageId, Pictures> pictures = new HashMap<>();
    private Optional<ItemPages> all = Optional.empty();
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
    StorageMenu(StorageStore store, StorageSearch finder, Settings settings, LongSupplier clock, BooleanSupplier rift,
                String words, Consumer<String> opened, Runnable close, Runnable closed) {
        this.store = store;
        this.finder = finder;
        this.settings = settings;
        this.clock = clock;
        this.rift = rift;
        this.words = words;
        this.opened = opened;
        this.close = close;
        this.closed = closed;
        render();
    }

    @Override public int rows() { return 6; }
    @Override public String title() { return grid() ? "Storage" : inside == null ? "Stored items" : inside.label(); }
    @Override public long version() { return version; }
    @Override public List<MenuItem> items() { return List.copyOf(items); }
    @Override public Optional<String> searchText() { return Optional.of(words); }
    @Override public Optional<ItemPages> pages() { return all; }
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
        else if (!grid() && targets.containsKey(slot) && inside == null && store.get(targets.get(slot)).isPresent()) {
            inside = targets.get(slot);
        } else return;
        render();
    }

    private boolean grid() { return settings.get(StorageBrowser.GRID); }

    private void view(boolean grid) {
        settings.set(StorageBrowser.GRID, grid);
        inside = null;
        offset = 0;
    }

    private void render() {
        version++;
        drawnVersion = store.version();
        drawnAt = clock.getAsLong();
        drawnRift = rift.getAsBoolean();
        items.clear();
        targets.clear();
        actions.clear();
        all = Optional.empty();
        if (inside != null && store.get(inside).isEmpty()) inside = null;
        if (grid()) all = Optional.of(everything());
        else if (inside != null) inside(store.get(inside).get());
        else if (words.isBlank()) icons();
        else results();
    }

    /** Every known page with its items, only those with a match while there are words; unopened ones last. */
    private ItemPages everything() {
        var pages = new ArrayList<ItemPages.Page>();
        String summary;
        if (words.isBlank()) {
            store.pages().forEach(page -> pages.add(page(page, Optional.empty())));
            summary = pages.isEmpty() ? "Nothing seen yet" : StoragePanel.pages(pages.size()) + " · "
                    + store.pages().stream().mapToInt(StoragePage::free).sum() + " free";
        } else {
            var found = finder.find(words.strip());
            for (var hits : found.pages()) {
                pages.add(page(store.get(hits.page()).orElseThrow(), Optional.of(hits.hits().stream()
                        .map(hit -> hit.slot().index()).collect(Collectors.toSet()))));
            }
            double worth = found.hits().stream().mapToDouble(hit -> finder.worth(hit.slot()).orElse(0)).sum();
            summary = found.isEmpty() ? "Not found" : Format.shortNumber(found.items()) + " in "
                    + StoragePanel.pages(found.pages().size()) + (worth > 0 ? " · " + Format.coins(worth) : "");
            if (store.namesOnly() > 0) summary += " · " + StoragePanel.pages(store.namesOnly()) + " by name only";
        }
        if (!store.unseen().isEmpty()) summary += " · " + store.unseen().size() + " never opened";
        for (var id : store.unseen()) {
            targets.put(place(id), id);
            pages.add(new ItemPages.Page(place(id), id.label(), "Never opened", Tone.NEUTRAL, 0, List.of(),
                    Optional.empty(), closed(id)));
        }
        actions.put(VIEW, () -> view(false));
        return new ItemPages(summary, words.isBlank() ? "Open your storage once" : "Not found", pages,
                Optional.of(new ItemPages.Action(VIEW, "List")));
    }

    private ItemPages.Page page(StoragePage page, Optional<Set<Integer>> found) {
        var id = page.id();
        targets.put(place(id), id);
        var known = pictures.get(id);
        if (known == null || known.slots != page.slots()) {
            known = new Pictures(page.slots(), List.copyOf(page.slots().stream()
                    .map(slot -> new ItemPages.Item(slot.index(), slot.icon(), slot.count())).toList()));
            pictures.put(id, known);
        }
        long age = Math.max(0, drawnAt - page.seenMillis());
        String about = found.map(places -> places.size() + " found")
                .orElseGet(() -> page.full() ? "Full" : page.free() + " free");
        return new ItemPages.Page(place(id), id.label(), about + " · " + StorageCard.age(age),
                age > StorageBrowser.stale(settings) ? Tone.WARNING : Tone.NEUTRAL, page.size(), known.items, found,
                closed(id));
    }

    /** Why no press opens it, or nothing. */
    private String closed(PageId id) {
        return id.open().isPresent() && !drawnRift ? "" : id.kind() == Kind.RIFT ? "Opens in the Rift" : "Not from the Rift";
    }

    @Override public Optional<ItemTip> tip(int page, int place) {
        return Optional.ofNullable(targets.get(page)).flatMap(store::get)
                .flatMap(at -> at.slots().stream().filter(slot -> slot.index() == place).findFirst())
                .map(slot -> new ItemTip(slot.icon(), slot.title(), lore(slot)));
    }

    /** What the item says, and what it is worth. */
    private List<String> lore(Slot slot) {
        var lore = new ArrayList<>(slot.lore());
        finder.worth(slot).ifPresent(worth -> {
            lore.add("");
            lore.add("§7Worth §6" + Format.coins(worth));
        });
        return lore;
    }

    /** Its place in the list: Ender Chest, Backpacks and Rift Storage in rows of nine, as the Storage menu has them. */
    private static int place(PageId id) {
        return id.number() - 1 + switch (id.kind()) {
            case ENDER -> 0;
            case BACKPACK -> 9;
            case RIFT -> 27;
        };
    }

    /** One picture a page. */
    private void icons() {
        var known = new TreeMap<PageId, Optional<StoragePage>>();
        store.unseen().forEach(id -> known.put(id, Optional.empty()));
        store.pages().forEach(page -> known.put(page.id(), Optional.of(page)));
        known.forEach((id, page) -> {
            var lore = new ArrayList<>(grey(StoragePanel.about(page, id, drawnAt, false)));
            lore.add("");
            hints(lore, id, page.isPresent());
            String icon = StoragePanel.icon(page, id);
            boolean plain = icon.startsWith("minecraft:");
            items.add(new MenuItem(place(id), plain ? icon : "minecraft:chest",
                    plain ? Optional.empty() : Optional.of(icon), id.number(), "§f" + id.label(), lore));
            targets.put(place(id), id);
        });
        if (known.isEmpty()) {
            button(22, "paper", "§fNothing seen yet", List.of("§7Open your storage once"), null);
            everyPage();
        } else {
            about(List.of("§7" + StoragePanel.pages(store.pages().size()) + " · "
                    + store.pages().stream().mapToInt(StoragePage::free).sum() + " slots free"));
        }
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
            item(slot.index(), slot, slot.count(), slot.title(), lore(slot));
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
        everyPage();
    }

    private void everyPage() {
        button(VIEW, "ender_chest", "§fEvery page at once", List.of(), () -> view(true));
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
