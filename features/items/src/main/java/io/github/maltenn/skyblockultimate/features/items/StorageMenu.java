package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.ClientMenus;
import io.github.maltenn.skyblockultimate.api.item.ItemPages;
import io.github.maltenn.skyblockultimate.api.item.ItemTip;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.items.StorageLayout.PageId;
import io.github.maltenn.skyblockultimate.features.items.StoragePage.Slot;
import io.github.maltenn.skyblockultimate.features.items.StoragePlaces.Elsewhere;
import io.github.maltenn.skyblockultimate.features.items.StoragePlaces.Kind;
import io.github.maltenn.skyblockultimate.features.items.StoragePlaces.Match;
import io.github.maltenn.skyblockultimate.features.items.StoragePlaces.Section;
import io.github.maltenn.skyblockultimate.features.items.StoragePlaces.Thing;
import io.github.maltenn.skyblockultimate.features.items.StorageSearch.Found;
import io.github.maltenn.skyblockultimate.features.items.StorageSearch.Hit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.stream.Collectors;

/**
 * {@code /sbu storage}: every remembered page without opening one, and with words every other place too. Either all of them at once as item grids,
 * where the words dim what they do not mean, or as a list: the pages, the results merged over pages, or the
 * inside of one page. A left click asks the platform to open the real page with one command.
 */
final class StorageMenu implements ClientMenus.Model {
    private static final int PAGE = 45;
    private static final int PLACES = 6;
    private static final long MINUTE = 60_000;
    /** Lines of one place at first, and after the last one was pressed: more is found with one word more. */
    private static final int LINES = 6, ALL_LINES = 100;
    /** The slots of places and their lines, after those of the pages. */
    private static final int PLACE = 100, LINE = 200;
    /** The pages of the Accessory Bag nobody has looked at. */
    private static final int UNREAD = PLACE + PLACE / 2 - 1;
    /** Ticks between looks at what the player holds. */
    private static final int LOOK = 20;
    /** The button for the other view. */
    private static final int VIEW = 53;

    private static final class Group {
        private final List<Hit> hits = new ArrayList<>();
        private final List<Match> matches = new ArrayList<>();
        private long count;
        private double worth;
        private boolean named;
        private boolean exact = true;
    }

    /** @param press what a press does, empty for nothing */
    private record Press(Optional<MenuButton> command, Optional<Runnable> action, String says) {
        static final Press NONE = new Press(Optional.empty(), Optional.empty(), "");
    }

    private static final Press ACCESSORY_BAG = open("Accessory Bag", "minecraft:gold_nugget", "accessories");

    /** A page's items as pictures, kept until the page holds something else. */
    private record Pictures(List<Slot> slots, List<ItemPages.Item> items) {}

    private final StorageStore store;
    private final StorageSearch finder;
    private final StoragePlaces places;
    private final Values values;
    private final Settings settings;
    private final LongSupplier clock;
    private final BooleanSupplier rift;
    private final Consumer<String> opened;
    private final Runnable close;
    private final Runnable closed;
    private final List<MenuItem> items = new ArrayList<>();
    private final Map<Integer, PageId> targets = new HashMap<>();
    private final Map<Integer, Runnable> actions = new HashMap<>();
    private final Map<Integer, MenuButton> commands = new HashMap<>();
    private final Map<Integer, Match> lines = new HashMap<>();
    private final Set<Kind> whole = EnumSet.noneOf(Kind.class);
    private final Map<PageId, Pictures> pictures = new HashMap<>();
    private Optional<ItemPages> all = Optional.empty();
    private String words;
    private PageId inside;
    private int offset;
    private long version;
    private long drawnVersion;
    private long drawnAt;
    private long drawnPlaces;
    private boolean drawnRift;
    private boolean drawnHome;
    private int ticks;

    /**
     * @param opened told the words after the command of a page went out
     * @param close closes the screen
     * @param closed told that it closed
     */
    StorageMenu(StorageStore store, StorageSearch finder, StoragePlaces places, Values values, Settings settings,
                LongSupplier clock, BooleanSupplier rift, String words, Consumer<String> opened, Runnable close, Runnable closed) {
        this.store = store;
        this.finder = finder;
        this.places = places;
        this.values = values;
        this.settings = settings;
        this.clock = clock;
        this.rift = rift;
        this.words = words;
        this.opened = opened;
        this.close = close;
        this.closed = closed;
        places.look(true, rift.getAsBoolean());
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
        whole.clear();
        inside = null;
        offset = 0;
        render();
    }

    @Override public void tick() {
        if (!store.ready()) {
            close.run();
            return;
        }
        if (++ticks % LOOK == 0) places.look(true, rift.getAsBoolean());
        if (store.version() != drawnVersion || !words.isBlank() && (places.version() != drawnPlaces
                || places.atHome() != drawnHome) || clock.getAsLong() - drawnAt >= MINUTE
                || rift.getAsBoolean() != drawnRift) render();
    }

    @Override public Optional<MenuButton> command(int slot) {
        var id = targets.get(slot);
        if (commands.containsKey(slot)) return Optional.of(commands.get(slot));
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
        drawnPlaces = places.version();
        drawnHome = places.atHome();
        drawnAt = clock.getAsLong();
        drawnRift = rift.getAsBoolean();
        items.clear();
        targets.clear();
        actions.clear();
        commands.clear();
        lines.clear();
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
            var found = finder.find(words.strip(), places);
            var elsewhere = places.find(words.strip());
            // Lines are short and say the most, so places come first; what only mentions the words comes after.
            for (boolean named : new boolean[] {true, false}) {
                elsewhere.sections().stream().filter(section -> section.named() == named).map(this::section).forEach(pages::add);
                for (var hits : found.pages()) {
                    if (hits.named() > 0 != named) continue;
                    pages.add(page(store.get(hits.page()).orElseThrow(), Optional.of(hits.hits().stream()
                            .map(hit -> hit.slot().index()).collect(Collectors.toSet()))));
                }
            }
            summary = total(found, elsewhere, "");
            if (summary.isEmpty()) summary = "Not found";
            if (store.namesOnly() > 0) summary += " · " + StoragePanel.pages(store.namesOnly()) + " by name only";
        }
        int bag = words.isBlank() ? 0 : places.unread(), unread = store.unseen().size() + bag;
        if (unread > 0) summary += " · " + unread + " never opened";
        for (var id : store.unseen()) {
            targets.put(place(id), id);
            pages.add(new ItemPages.Page(place(id), id.label(), "Never opened", Tone.NEUTRAL, 0, List.of(),
                    Optional.empty(), closed(id)));
        }
        if (bag > 0) {
            if (!drawnRift) press(UNREAD, ACCESSORY_BAG);
            pages.add(new ItemPages.Page(UNREAD, Kind.ACCESSORIES.label, (bag > 1 ? bag + " pages n" : "Page n") + "ever opened",
                    Tone.NEUTRAL, 0, List.of(), Optional.empty(), drawnRift ? "Not from the Rift" : ""));
        }
        actions.put(VIEW, () -> view(false));
        return new ItemPages(summary, words.isBlank() ? "Open your storage once" : "Not in anything you have opened so far", pages,
                Optional.of(new ItemPages.Action(VIEW, "List")));
    }

    /** How many in how many places, and their worth; empty when there is none. */
    private String total(Found found, Elsewhere elsewhere, String gold) {
        int spots = found.pages().size() + elsewhere.spots();
        if (spots == 0) return "";
        double worth = elsewhere.worth() + found.hits().stream()
                .mapToDouble(hit -> finder.worth(hit.slot()).orElse(0)).sum();
        return (elsewhere.exact() ? "" : "~") + Format.shortNumber(found.items() + elsewhere.items()) + " in "
                + (elsewhere.isEmpty() ? StoragePanel.pages(spots) : spots == 1 ? "1 place" : spots + " places")
                + (worth > 0 ? " · " + gold + Format.coins(worth) : "");
    }

    static String count(long count, boolean exact) {
        return "×" + (exact ? "" : "~") + Format.shortNumber(count);
    }

    /** A place without known slots: its items as lines, the first few until its last line is pressed. */
    private ItemPages.Page section(Section section) {
        Kind kind = section.kind();
        int slot = PLACE + kind.ordinal();
        var matches = section.matches();
        int shown = Math.min(matches.size(), whole.contains(kind) ? ALL_LINES : LINES);
        // One hidden line needs as much room as saying so.
        if (matches.size() == shown + 1) shown++;
        var rows = new ArrayList<ItemPages.Row>();
        for (var match : matches.subList(0, shown)) {
            int line = LINE + lines.size();
            lines.put(line, match);
            var press = press(match);
            press(line, press);
            rows.add(new ItemPages.Row(line, match.thing.icon(), match.thing.name(),
                    match.count > 1 || !match.thing.exact() ? count(match.count, match.thing.exact()) : "", where(match),
                    age(match.thing), old(match.thing) ? Tone.WARNING : Tone.NEUTRAL, press.says));
        }
        int more = matches.size() - shown;
        if (more > 0) {
            int line = slot + PLACE / 2;
            boolean most = whole.contains(kind);
            if (!most) actions.put(line, () -> whole.add(kind));
            rows.add(new ItemPages.Row(line, "", "+" + more + " more", "", most ? "One more word finds less" : "Press to show",
                    "", Tone.NEUTRAL, most ? "" : "Show more"));
        }
        if (kind == Kind.CHESTS) {
            if (drawnHome) actions.put(slot, () -> outline(matches));
        } else if (kind != Kind.CARRIED && !drawnRift) {
            press(slot, press(matches.getFirst()));
        }
        boolean opens = actions.containsKey(slot) || commands.containsKey(slot);
        String closed = opens ? "" : switch (kind) {
            case CARRIED -> "You have it with you";
            case CHESTS -> "Outlined at home";
            case HUNTAXE -> "Absorbed by your Huntaxe";
            default -> "Not from the Rift";
        };
        return ItemPages.Page.list(slot, kind.label, count(section.count(), section.exact()), Tone.NEUTRAL, rows, closed,
                kind == Kind.CHESTS ? "outline" : "open");
    }

    private void press(int slot, Press press) {
        press.command.ifPresent(command -> commands.put(slot, command));
        press.action.ifPresent(action -> actions.put(slot, action));
    }

    /**
     * The one thing a press does there. The commands are those of quick navigation, the wardrobe's page buttons
     * and the equipment card.
     */
    private Press press(Match match) {
        Thing thing = match.thing;
        if (thing.kind() == Kind.CHESTS) {
            return drawnHome ? new Press(Optional.empty(), Optional.of(() -> outline(List.of(match))), "Outline the chest")
                    : Press.NONE;
        }
        if (thing.kind() == Kind.CARRIED ? thing.seenMillis() == StoragePlaces.NOW : drawnRift) return Press.NONE;
        return switch (thing.kind()) {
            case SACKS -> open("Sacks", "minecraft:bundle", "sacks");
            case ACCESSORIES -> ACCESSORY_BAG;
            case TOOLKIT -> open("Hunting Toolkit", "minecraft:lead", "huntingtoolkit");
            case HUNTING_BOX -> open("Hunting Box", "minecraft:prismarine_shard", "huntingbox");
            // No command opens it: it is a button of the Huntaxe.
            case HUNTAXE -> Press.NONE;
            case WARDROBE -> thing.armor() ? open("Wardrobe page " + thing.page(), "minecraft:leather_chestplate",
                    "wd " + thing.page()) : open("Equipment", "minecraft:iron_chestplate", "equipment");
            default -> open("Equipment", "minecraft:iron_chestplate", "equipment");
        };
    }

    private static Press open(String label, String icon, String command) {
        return new Press(Optional.of(new MenuButton("open_place", "Open " + label, icon, command, MenuButtons.State.NORMAL,
                false)), Optional.empty(), "Open " + label);
    }

    /** As {@code /sbu find} does, and the words stay for the chest's own search box. */
    private void outline(List<Match> chests) {
        places.mark(chests);
        opened.accept(words.strip());
        close.run();
    }

    private String where(Match match) {
        Thing thing = match.thing;
        return switch (thing.kind()) {
            case SACKS -> thing.spot().isEmpty() ? "Sacks" : thing.spot();
            case CHESTS -> {
                if (match.distance() >= 0) {
                    long blocks = Math.round(match.distance());
                    yield blocks == 1 ? "1 block away" : blocks + " blocks away";
                }
                var at = thing.chest().min();
                // Where the island's chests stand is nobody's business on a stream.
                yield values.get(DisplayMasks.STREAMER).orElse(false) ? "On your island"
                        : "At " + (int) at.x() + " " + (int) at.y() + " " + (int) at.z();
            }
            default -> thing.spot();
        };
    }

    private String age(Thing thing) {
        return thing.seenMillis() == StoragePlaces.NOW ? "now" : thing.seenMillis() < 0 ? "age unknown"
                : StorageCard.age(Math.max(0, drawnAt - thing.seenMillis()));
    }

    private boolean old(Thing thing) {
        long limit = thing.kind() == Kind.CHESTS ? settings.get(IslandChests.STALE) * 86_400_000L
                : StorageBrowser.stale(settings);
        return thing.seenMillis() != StoragePlaces.NOW && (thing.seenMillis() < 0 || drawnAt - thing.seenMillis() > limit);
    }

    /** What an item says, then where it is and how sure that is. */
    private ItemTip tip(Match match) {
        Thing thing = match.thing;
        var lore = new ArrayList<>(thing.tip().subList(1, thing.tip().size()));
        if (!lore.isEmpty()) lore.add("");
        lore.add("§b" + (thing.kind() == Kind.CHESTS ? "Island chest" : thing.kind().label) + " §8(" + where(match) + ")");
        if (thing.seenMillis() != StoragePlaces.NOW) {
            lore.add(thing.seenMillis() < 0 ? "§6Not known when it was seen" : (old(thing) ? "§6" : "§7") + "Seen "
                    + StoragePanel.ago(drawnAt - thing.seenMillis()));
        }
        if (!thing.exact()) lore.add("§6The count can be off, open the " + (thing.kind() == Kind.SACKS ? "sack" : "box") + " to be sure");
        if (match.worth() > 0) lore.add("§7Worth §6" + Format.coins(match.worth()));
        return new ItemTip(thing.icon(), thing.tip().getFirst(), lore);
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
        return id.open().isPresent() && !drawnRift ? "" : id.kind() == StorageLayout.Kind.RIFT ? "Opens in the Rift" : "Not from the Rift";
    }

    @Override public Optional<ItemTip> tip(int page, int place) {
        if (page >= PLACE) {
            return all.flatMap(shown -> shown.pages().stream().filter(at -> at.slot() == page).findFirst())
                    .filter(at -> place < at.rows().size()).map(at -> lines.get(at.rows().get(place).slot())).map(this::tip);
        }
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
        var found = finder.find(words.strip(), places);
        var elsewhere = places.find(words.strip());
        var groups = new LinkedHashMap<String, Group>();
        for (var hit : found.hits()) {
            var slot = hit.slot();
            var group = groups.computeIfAbsent(slot.priceKey().orElse(slot.itemId()) + "\n" + slot.name(), key -> new Group());
            group.hits.add(hit);
            group.count += slot.count();
            group.worth += finder.worth(slot).orElse(0);
            group.named |= hit.named();
        }
        for (var section : elsewhere.sections()) {
            for (var match : section.matches()) {
                var group = groups.computeIfAbsent(match.thing.priceKey() + "\n" + match.thing.name(), key -> new Group());
                group.matches.add(match);
                group.count += match.count;
                group.worth += match.worth();
                group.named |= match.named;
                group.exact &= match.thing.exact();
            }
        }
        var sorted = groups.values().stream().sorted(Comparator.comparing((Group group) -> !group.named)
                .thenComparing(Comparator.comparingDouble((Group group) -> group.worth).reversed())).toList();
        offset = Math.clamp(offset, 0, Math.max(0, (sorted.size() - 1) / PAGE));
        for (int i = offset * PAGE; i < Math.min(sorted.size(), (offset + 1) * PAGE); i++) show(i % PAGE, sorted.get(i));
        if (offset > 0) button(48, "arrow", "§fPrevious", List.of(), () -> offset--);
        if ((offset + 1) * PAGE < sorted.size()) button(50, "arrow", "§fNext", List.of(), () -> offset++);
        if (sorted.isEmpty()) button(22, "barrier", "§fNot found", List.of(), null);
        String total = total(found, elsewhere, "§6");
        about(total.isEmpty() ? List.of() : List.of("§7" + total));
    }

    private void show(int position, Group group) {
        var pages = new TreeMap<PageId, Long>();
        for (var hit : group.hits) pages.merge(hit.page(), (long) hit.slot().count(), Long::sum);
        // The page with the most of it first: that is the one a left click opens.
        var order = pages.entrySet().stream().sorted(Map.Entry.<PageId, Long>comparingByValue().reversed()).toList();
        var where = new ArrayList<String>();
        // The closing bracket keeps each place on its own line: the item card joins lines that look wrapped.
        order.forEach(place -> where.add("§b" + place.getKey().label()
                + (group.count > 1 ? " §f×" + place.getValue() : "") + " §8(" + age(place.getKey()) + ")"));
        for (var match : group.matches.subList(0, Math.min(PLACES, group.matches.size()))) {
            where.add("§b" + (match.thing.kind() == Kind.CHESTS ? "Island chest, " : match.thing.kind().label + ", ")
                    + where(match) + (group.count > 1 ? " §f" + count(match.count, match.thing.exact()) : "")
                    + " §8(" + age(match.thing) + ")");
        }
        int all = order.size() + group.matches.size();
        var lore = new ArrayList<>(where.subList(0, Math.min(PLACES, where.size())));
        if (all > PLACES) lore.add("§8+" + (all - PLACES) + " more");
        if (group.worth > 0) lore.add("§7Worth §6" + Format.coins(group.worth));
        lore.add("");
        String icon;
        String title;
        List<String> said;
        if (order.isEmpty()) {
            Match first = group.matches.getFirst();
            icon = first.thing.icon();
            title = first.thing.tip().getFirst();
            said = first.thing.tip().subList(1, first.thing.tip().size());
            var press = press(first);
            press(position, press);
            if (press != Press.NONE) lore.add("§eLeft click: " + press.says.substring(0, 1).toLowerCase(Locale.ROOT)
                    + press.says.substring(1));
        } else {
            PageId most = order.getFirst().getKey();
            Slot slot = group.hits.getFirst().slot();
            icon = slot.icon();
            title = slot.title();
            said = slot.lore();
            if (most.open().isPresent() && !drawnRift) lore.add("§eLeft click: open " + most.label());
            lore.add("§eRight click: look inside");
            targets.put(position, most);
        }
        if (lore.getLast().isEmpty()) lore.removeLast();
        if (!said.isEmpty()) {
            lore.add("");
            lore.addAll(said);
        }
        int split = icon.indexOf('|');
        String known = split < 0 ? icon : icon.substring(0, split), plain = split < 0 ? "minecraft:paper" : icon.substring(split + 1);
        items.add(new MenuItem(position, known.startsWith("minecraft:") ? known : plain,
                group.hits.isEmpty() ? Optional.of(known).filter(id -> !id.isEmpty() && !id.startsWith("minecraft:"))
                        : group.hits.getFirst().slot().priceKey(),
                (int) Math.min(64, group.count),
                title + (group.count > 1 || !group.exact ? " §7" + count(group.count, group.exact) : ""), lore));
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
            button(53, page.id().kind() == StorageLayout.Kind.ENDER ? "ender_chest" : "chest", "§fOpen " + page.id().label(), List.of(), null);
            targets.put(53, page.id());
        }
    }

    /** The line below: what was counted, and what it cannot know. */
    private void about(List<String> first) {
        var lore = new ArrayList<>(first);
        store.pages().stream().min(Comparator.comparingLong(StoragePage::seenMillis)).ifPresent(page -> lore.add(
                "§7Oldest: " + page.id().label() + ", " + StoragePanel.ago(drawnAt - page.seenMillis())));
        if (!store.unseen().isEmpty()) lore.add("§6" + StoragePanel.pages(store.unseen().size()) + " never opened");
        if (!words.isBlank() && places.unread() > 0) {
            lore.add("§6" + StoragePanel.pages(places.unread()) + " of the Accessory Bag never opened");
        }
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
