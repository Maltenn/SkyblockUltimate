package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.CatalogFacts;
import io.github.maltenn.skyblockultimate.api.item.IslandChestStock;
import io.github.maltenn.skyblockultimate.api.item.IslandChestStock.Chest;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.StorageStock;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockChanged;
import io.github.maltenn.skyblockultimate.api.world.BlockChanges;
import io.github.maltenn.skyblockultimate.api.world.BlockUsed;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

// Search is available across SkyBlock. Only dynamic (private_island) can supply observations.
@RegisterFeature(id = "items.island_chests")
public final class IslandChests implements Feature {
    static final Set<String> BLOCKS = Set.of("minecraft:chest", "minecraft:trapped_chest");
    public static final Setting<Long> STALE = Setting.wholeNumber("items.island_chests.stale_days", 7, 1, 365);
    public static final Setting<Boolean> CHANGES = Setting.toggle("items.island_chests.changes", true);
    public static final Setting<Long> CHANGES_WORTH = Setting.wholeNumber("items.island_chests.changes_worth", 100_000, 0, 1_000_000_000L)
            .more().onlyIf(CHANGES);
    public static final ValueKey<Long> KNOWN = ValueKey.of("items.island_chests_known", Long.class);
    public static final ValueKey<Long> FREE = ValueKey.of("items.island_chests_free", Long.class);
    private static final Setting<Boolean> VIEW = Setting.toggle("items.storage.enabled", true);
    private static final Id SAVED = Id.of("items.island_chest_saved");
    private static final String DETAILS = "chest_facts";
    private static final String LABEL = "chests";
    /** The chests whose remembered contents were seen in full. */
    private static final String WHOLE = "seen_whole";

    private Values values;
    private Settings settings;
    private Tracker tracker;
    private Triggers triggers;
    private InstantSource clock;
    private PlayerPosition player;
    private BlockChanges changes;
    private Subscription watch;
    private ChestChecks checks;
    private WorldShapes.Handle shapes;
    private ValuePublisher<Long> known;
    private ValuePublisher<Long> free;
    private ValuePublisher<IslandChestStock> stock;
    private String profile;
    private ChestBook book = new ChestBook();
    private List<Chest> chests = List.of();
    private final List<ChestSearch.Hit> marks = new ArrayList<>();
    private long expires;
    /** Until when "forget all" counts as the second time it was typed. */
    private long forgetUntil;
    private BlockUsed pending;
    private BlockUsed open;
    private Menu latest;
    /** The open chest's items with all that the game knows about them. */
    private Menu fullMenu;
    private List<SkyblockItem> full = List.of();
    private Mobs mobs;
    private Prices prices;
    private ItemUpgrades upgrades;
    private MenuPanels panels;
    private Scheduler scheduler;
    private final Set<Vec3> whole = new HashSet<>();
    private ChestVisit visit;
    private ChestLook look;
    /** Tells {@link LostItems} which chest is open. */
    private OpenChest shown;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        player = context.service(PlayerPosition.class);
        changes = context.service(BlockChanges.class);
        mobs = context.service(Mobs.class);
        prices = context.service(Prices.class);
        upgrades = ItemValue.upgrades(context);
        scheduler = context.scheduler();
        panels = context.service(MenuPanels.class);
        checks = new ChestChecks(mobs);
        context.own(panels.add(context.featureId(), contents -> {
            if (open != null && contents.menu().isPresent()) {
                fullMenu = contents.menu().get();
                full = contents.items();
            }
            return look == null ? Element.EMPTY : look.card(clock.millis());
        }));
        context.own(ChestMarks.of(values).serve(this::mark));
        shown = OpenChest.of(values);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.category(MarkerLook.HELPERS);
        known = context.own(values.publish(KNOWN));
        free = context.own(values.publish(FREE));
        stock = context.own(values.publish(IslandChestStock.STOCK));
        context.own(context.service(ModCommands.class).add(context.featureId(), "find", this::command));
        context.own(this::stop);
        context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent()) identify(null);
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> identify(id.orElse(null))));
        context.own(values.observe(SkyblockValues.ALPHA, network -> {
            identify(null);
            identify(values.get(SkyblockValues.PROFILE_ID).orElse(null));
        }));
        context.own(values.observe(SkyblockValues.GUEST, ignored -> location()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> location()));
        identify(values.get(SkyblockValues.PROFILE_ID).orElse(null));
        context.on(BlockUsed.class, use -> {
            pending = home() && BLOCKS.contains(use.block()) ? use : null;
        });
        context.on(MenuChanged.class, this::menu);
        context.on(BlockChanged.class, event -> {
            if (!home() || !BLOCKS.contains(event.from()) || BLOCKS.contains(event.to())) return;
            Vec3 pos = event.position();
            if (touches(pending, pos)) pending = null;
            if (touches(open, pos)) {
                open = null;
                latest = null;
                leave();
            }
            if (book.forget(pos)) save();
        });
        context.scheduler().every(20, () -> {
            if (!marks.isEmpty() && clock.millis() >= expires) clearMarks();
            if (watch != null && !chests.isEmpty() && checks.check(player.feet().orElse(null), chests, book)) save();
        });
    }

    private static boolean touches(BlockUsed use, Vec3 pos) {
        return use != null && (pos.equals(use.position()) || pos.equals(use.otherHalf().orElse(null)));
    }

    private boolean home() {
        return profile != null && home(values);
    }

    /** On the player's own island, the only place where chests are read and marked. */
    static boolean home(Values values) {
        return !values.get(SkyblockValues.GUEST).orElse(true)
                && values.get(SkyblockValues.ISLAND).map(Islands::id).filter("private_island"::equals).isPresent();
    }

    private void location() {
        if (!home()) stop();
        else if (watch == null) watch = changes.watch(BLOCKS);
    }

    private void stop() {
        pending = open = null;
        fullMenu = null;
        full = List.of();
        latest = null;
        leave();
        clearMarks();
        checks.reset();
        if (watch != null) watch.close();
        watch = null;
    }

    private void identify(String id) {
        if (java.util.Objects.equals(profile, id)) return;
        stop();
        profile = id;
        forgetUntil = 0;
        whole.clear();
        if (id == null) {
            chests = List.of();
            book = new ChestBook();
            known.clear();
            free.clear();
            stock.clear();
        } else {
            book = tracker.label(LABEL).map(text -> ChestBook.load(text, tracker.label(DETAILS).orElse(""))).orElseGet(ChestBook::new);
            tracker.label(WHOLE).ifPresent(this::loadWhole);
            publish();
            location();
        }
    }

    private void publish() {
        chests = book.chests();
        known.set((long) chests.size());
        free.set(chests.stream().mapToLong(Chest::free).sum());
        stock.set(new IslandChestStock(chests));
    }

    private void save() {
        tracker.setLabel(LABEL, book.label());
        tracker.setLabel(DETAILS, book.details());
        publish();
        checks.reset();
        if (marks.removeIf(hit -> !chests.contains(hit.chest()))) draw();
    }

    private void menu(MenuChanged change) {
        if (pending == null && open == null) return;
        BlockUsed use = pending;
        pending = null;
        if (!home()) {
            stop();
            return;
        }
        if (change.menu().isEmpty()) {
            boolean all = visit != null && visit.whole();
            leave();
            if (open != null && latest != null) {
                Chest chest = ChestBook.snapshot(open, latest, clock.millis(),
                        latest.equals(fullMenu) ? full : List.of(), prices, upgrades);
                if (chest != null && book.put(chest)) {
                    save();
                    remember(chest, all);
                    triggers.fire(SAVED, Map.of("used", (long) chest.size() - chest.free(),
                            "free", (long) chest.free(), "double", chest.size() == 54));
                }
            }
            open = null;
            latest = null;
            fullMenu = null;
            full = List.of();
            return;
        }
        Menu menu = change.menu().orElseThrow();
        if (change.opened()) {
            open = null;
            latest = null;
            leave();
            if (use == null || clock.millis() - use.atMillis() > 3000 || clock.millis() < use.atMillis()) return;
            if (MinionChests.TITLE.compiled().matcher(menu.title()).matches()) {
                if (book.forget(use.position()) | use.otherHalf().map(book::forget).orElse(false)) save();
                return;
            }
            if (!"storage_chest".equals(menu.type()) || menu.slots() != (use.otherHalf().isPresent() ? 54 : 27)) return;
            open = use;
            shown.show(ChestBook.corner(use));
            full = List.of();
            visit = new ChestVisit(mobs, before(use));
            if (marks.removeIf(hit -> hit.chest().includes(use.position()))) draw();
        } else if (open != null) {
            // The opening event has placeholder slots. Only contents updates are snapshots.
            latest = menu;
            if (visit != null && visit.contents(menu)) scheduler.after(ChestVisit.SETTLE, settle(visit, open));
        }
    }

    /** Only a chest that others use too, and that was seen in full last time. */
    private Chest before(BlockUsed use) {
        if (!settings.get(CHANGES) || !values.get(SkyblockValues.COOP).orElse(false)) return null;
        int size = use.otherHalf().isPresent() ? 54 : 27;
        return chests.stream().filter(c -> c.includes(use.position()) && c.size() == size && whole.contains(c.min()))
                .findFirst().orElse(null);
    }

    private Runnable settle(ChestVisit now, BlockUsed use) {
        return () -> {
            if (visit != now) return;
            Menu seen = now.settle();
            Chest here = now.comparable() ? ChestBook.snapshot(use, seen, clock.millis()) : null;
            var found = here == null ? Optional.<ChestLook>empty() : ChestLook.between(now.before, here,
                    id -> prices.valueOf(id).orElse(0), this::rare, settings.get(CHANGES_WORTH));
            found.ifPresentOrElse(look -> show(now, look), now::close);
        };
    }

    /**
     * A pet, or a Legendary or better item that nobody sells. The price of a pet depends on its rarity, which the changes card
     * does not compare. What an NPC pays for such an item says nothing about its worth.
     */
    private boolean rare(String id) {
        if (id.equals("PET")) return true;
        return upgrades != null && prices.bazaarSell(id).isEmpty() && prices.lowestBin(id).isEmpty()
                && upgrades.facts(id).flatMap(CatalogFacts::tier).filter(t -> t.compareTo(Rarity.LEGENDARY) >= 0).isPresent();
    }

    /** As soon as the blocks around the chest are known. */
    private void show(ChestVisit now, ChestLook found) {
        if (visit != now) return;
        if (now.waits(5)) {
            scheduler.after(5, () -> show(now, found));
            return;
        }
        if (now.alone()) {
            look = found;
            panels.refresh();
        }
        now.close();
    }

    private void leave() {
        if (visit != null) visit.close();
        visit = null;
        look = null;
        shown.close();
    }

    private void remember(Chest chest, boolean all) {
        whole.removeIf(at -> chests.stream().noneMatch(c -> c.min().equals(at)));
        if (all) whole.add(chest.min());
        else whole.remove(chest.min());
        tracker.setLabel(WHOLE, whole.stream().map(at -> (int) at.x() + " " + (int) at.y() + " " + (int) at.z())
                .sorted().collect(Collectors.joining(";")));
    }

    private void loadWhole(String text) {
        for (String corner : text.split(";", 300)) {
            String[] at = corner.split(" ", 4);
            if (at.length != 3) continue;
            try {
                whole.add(new Vec3(Integer.parseInt(at[0]), Integer.parseInt(at[1]), Integer.parseInt(at[2])));
            } catch (NumberFormatException damaged) {
                // Nothing is said about that chest until it was opened once more.
            }
        }
    }

    private String command(String input) {
        String query = input.strip();
        clearMarks();
        if (query.equalsIgnoreCase("clear")) return "Chest outlines removed.";
        if (query.isEmpty()) return "Type what you look for: /sbu find diamond. Remove the outlines: /sbu find clear";
        if (profile == null) return "Your SkyBlock profile is not known yet. Try again in a moment.";
        if (query.equalsIgnoreCase("forget gone")) {
            return LostSearch.of(values).forget() ? "Forgot where your valuable items were." : "Nothing is remembered about lost items.";
        }
        boolean again = clock.millis() <= forgetUntil;
        forgetUntil = 0;
        if (query.equalsIgnoreCase("forget all")) {
            if (!again) {
                if (chests.isEmpty()) return "No island chests are remembered on this profile.";
                forgetUntil = clock.millis() + 10_000;
                return "Type it again within 10 seconds to forget " + (chests.size() == 1 ? "1 chest" : "all " + chests.size() + " chests")
                        + " of this profile.";
            }
            stop();
            book = new ChestBook();
            tracker.removeLabel(LABEL);
            tracker.removeLabel(DETAILS);
            tracker.removeLabel(WHOLE);
            whole.clear();
            publish();
            location();
            return "Forgot this profile’s island chests.";
        }
        var pages = values.get(StorageStock.STOCK).map(StorageStock::pages).orElse(List.of());
        var search = new ChestSearch(query, clock.millis(), settings.get(STALE));
        var result = search.find(chests, pages, home() ? player.feet().orElse(null) : null);
        mark(result.marks());
        String gone = LostSearch.of(values).text(search, values, values.get(SkyblockValues.COOP).orElse(false), clock.millis());
        String text = result.text() + (settings.get(VIEW) ? "\nEvery place: /sbu storage " + query : "") + gone;
        if (!book.acknowledgeTrim()) return text;
        tracker.setLabel(LABEL, book.label());
        return text + "\nToo many chests to remember, so the oldest were forgotten.";
    }

    private void mark(List<ChestSearch.Hit> hits) {
        clearMarks();
        if (!home()) return;
        hits.stream().filter(hit -> chests.contains(hit.chest())).limit(ChestSearch.MOST).forEach(marks::add);
        expires = clock.millis() + 60_000;
        if (!marks.isEmpty()) draw();
    }

    private void clearMarks() {
        if (marks.isEmpty()) return;
        marks.clear();
        draw();
    }

    private void draw() {
        var next = new ArrayList<Shape>();
        marks.forEach(hit -> hit.mark(next));
        shapes.set(next);
    }
}
