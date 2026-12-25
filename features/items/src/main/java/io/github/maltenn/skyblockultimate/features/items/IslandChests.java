package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.IslandChestStock;
import io.github.maltenn.skyblockultimate.api.item.IslandChestStock.Chest;
import io.github.maltenn.skyblockultimate.api.item.StorageStock;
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
import java.util.List;
import java.util.Map;
import java.util.Set;

// Search is available across SkyBlock. Only dynamic (private_island) can supply observations.
@RegisterFeature(id = "items.island_chests")
public final class IslandChests implements Feature {
    static final Set<String> BLOCKS = Set.of("minecraft:chest", "minecraft:trapped_chest");
    public static final Setting<Long> STALE = Setting.wholeNumber("items.island_chests.stale_days", 7, 1, 365);
    public static final ValueKey<Long> KNOWN = ValueKey.of("items.island_chests_known", Long.class);
    public static final ValueKey<Long> FREE = ValueKey.of("items.island_chests_free", Long.class);
    private static final Setting<Boolean> VIEW = Setting.toggle("items.storage.enabled", true);
    private static final Id SAVED = Id.of("items.island_chest_saved");
    private static final String LABEL = "chests";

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
    private BlockUsed pending;
    private BlockUsed open;
    private Menu latest;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        player = context.service(PlayerPosition.class);
        changes = context.service(BlockChanges.class);
        checks = new ChestChecks(context.service(Mobs.class));
        context.own(ChestMarks.of(values).serve(this::mark));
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
        latest = null;
        clearMarks();
        checks.reset();
        if (watch != null) watch.close();
        watch = null;
    }

    private void identify(String id) {
        if (java.util.Objects.equals(profile, id)) return;
        stop();
        profile = id;
        if (id == null) {
            chests = List.of();
            book = new ChestBook();
            known.clear();
            free.clear();
            stock.clear();
        } else {
            book = tracker.label(LABEL).map(ChestBook::load).orElseGet(ChestBook::new);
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
            if (open != null && latest != null) {
                Chest chest = ChestBook.snapshot(open, latest, clock.millis());
                if (chest != null && book.put(chest)) {
                    save();
                    triggers.fire(SAVED, Map.of("used", (long) chest.size() - chest.free(),
                            "free", (long) chest.free(), "double", chest.size() == 54));
                }
            }
            open = null;
            latest = null;
            return;
        }
        Menu menu = change.menu().orElseThrow();
        if (change.opened()) {
            open = null;
            latest = null;
            if (use == null || clock.millis() - use.atMillis() > 3000 || clock.millis() < use.atMillis()) return;
            if (MinionChests.TITLE.compiled().matcher(menu.title()).matches()) {
                if (book.forget(use.position()) | use.otherHalf().map(book::forget).orElse(false)) save();
                return;
            }
            if (!"storage_chest".equals(menu.type()) || menu.slots() != (use.otherHalf().isPresent() ? 54 : 27)) return;
            open = use;
            if (marks.removeIf(hit -> hit.chest().includes(use.position()))) draw();
        } else if (open != null) {
            // The opening event has placeholder slots. Only contents updates are snapshots.
            latest = menu;
        }
    }

    private String command(String input) {
        String query = input.strip();
        clearMarks();
        if (query.equalsIgnoreCase("clear")) return "Chest outlines removed.";
        if (query.isEmpty()) return "Type what you look for: /sbu find diamond. Remove the outlines: /sbu find clear";
        if (profile == null) return "Your SkyBlock profile is not known yet. Try again in a moment.";
        if (query.equalsIgnoreCase("forget all")) {
            stop();
            book = new ChestBook();
            tracker.removeLabel(LABEL);
            publish();
            location();
            return "Forgot this profile’s island chests.";
        }
        var pages = values.get(StorageStock.STOCK).map(StorageStock::pages).orElse(List.of());
        var result = new ChestSearch(query, clock.millis(), settings.get(STALE))
                .find(chests, pages, home() ? player.feet().orElse(null) : null);
        mark(result.marks());
        String text = result.text() + (settings.get(VIEW) ? "\nEvery place: /sbu storage " + query : "");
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
