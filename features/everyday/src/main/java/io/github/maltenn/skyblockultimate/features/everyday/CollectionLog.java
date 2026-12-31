package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.GameContextLeaving;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.OneVoice;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.item.CatalogFacts;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.DropOdds;
import io.github.maltenn.skyblockultimate.api.skyblock.InFight;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.MagicFind;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import io.github.maltenn.skyblockultimate.api.skyblock.ProgressReading;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.KillCredited;
import java.time.InstantSource;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The collection log (docs/collection-log.md): every rare drop on the profile, filed into the slot
 * of the boss, floor or place it came from, with kill counts, how lucky it was and a banner for
 * each new slot. Drops that fit no slot are kept under "Discovered".
 *
 * <p>It reads no chat itself: it listens to the drop triggers other features fire from their
 * checked patterns ({@code drop.rare}, {@code slayer.drop}, fishing and Garden drops), counts kills
 * from their kill triggers, and credits reward-chest loot when an item arrives right after a dungeon
 * or Kuudra chest menu was open.
 */
@RegisterFeature(id = "everyday.collection_log")
public final class CollectionLog implements Feature {
    /** When the banner shows: a new slot only (default), every logged drop, or never. */
    public static final Setting<String> BANNER = Setting.choice("everyday.collection_log.banner", "new", "new", "all", "off");
    public static final Setting<Double> SECONDS = Setting.number("everyday.collection_log.seconds", 6, 2, 20).onlyIfNot(BANNER, "off");
    /**
     * Each of them ends with the item flying into its slot of the log. {@code look}: door or card, as the theme has it.
     * {@code door}: two stone doors slide apart; Overhaul and Lite start with it, and Classic with {@code card}
     * (presets/appearance.json). {@code party}: a large name without a panel. {@code slot}: only the
     * log's row. {@code card}: a card with the item, its row and how lucky it was.
     */
    public static final Setting<String> BANNER_LOOK = Setting.choice("everyday.collection_log.banner_look", "door", "look", "slot", "card", "party", "door")
            .onlyIfNot(BANNER, "off");
    private static final Setting<String> THEME = Setting.choice("appearance.style.theme", "modern", "modern", "lite", "vanilla");
    /** After an island change, for the drops that still wait: the new island comes first. */
    static final int SETTLE_TICKS = 60;
    /** The sound for a new slot (SoundChoice grammar), {@code none} for silence. */
    public static final Setting<String> SOUND = Setting.text("everyday.collection_log.sound", "level_up");
    /** A local chat line for each new slot, with the details on hover; off by default, the banner says it all. */
    public static final Setting<Boolean> CHAT = Setting.toggle("everyday.collection_log.chat", false);

    /** Fired for every logged drop; {@code first} marks a new slot. Rules, quests and achievements can listen. */
    public static final Id LOGGED = Id.of("collection.logged");
    public static final Id NEW_SLOT = Id.of("collection.new_slot");
    /** Sent by {@code /sbu log}: fields {@code action} (kc, add, remove, pin) and its arguments. */
    public static final Id EDIT = Id.of("collection.edit");
    public static final ValueKey<Long> FILLED = ValueKey.of("collection.filled", Long.class);
    public static final ValueKey<Long> SIZE = ValueKey.of("collection.size", Long.class);

    static final ValueKey<String> SLAYER = ValueKey.of("slayer.boss", String.class);
    static final ValueKey<String> FLOOR = ValueKey.of("dungeon.floor", String.class);
    /** The same drop reported by two features (a chat line and a tracker) is logged once. */
    static final long SAME_DROP_MS = 1500;
    /** Two features reading one chat line. */
    static final long SAME_LINE_MS = 200;
    /** How long after a reward chest closes an arriving item still counts as its loot. */
    static final long CHEST_MS = 4000;
    /** How long a run's floor stays the context for its chests. */
    static final long RUN_MS = 10 * 60_000;

    /** By source: how the slayer tracker names the boss in {@code bosses_<word>_<tier>}. */
    private static final Map<String, String> SLAYER_WORDS = Map.of("revenant", "revenant", "tarantula", "tarantula",
            "sven", "sven", "voidgloom", "voidgloom", "inferno", "inferno", "bloodfiend", "riftstalker");

    /** The slot of an item the item list has no rarity for. */
    private static final int NO_RARITY = 0x9A94FF;

    private CollectionCatalog catalog;
    private CollectionBook book;
    private Trackers trackers;
    private Tracker tracker;
    private Values values;
    private Settings settings;
    private Alerts alerts;
    private OneVoice voice;
    private Triggers triggers;
    private InstantSource clock;
    private Prices prices;
    private ValuePublisher<CollectionView> view;
    private ValuePublisher<CollectionBanner> banner;
    private ValuePublisher<CollectionPins> pinned;
    /** What decided which pins show, so they are only worked out again when that changed. */
    private Context place;
    /** Another kill or another Magic Find changes the chances of the pins. */
    private boolean pinsOld;
    private CollectionOdds odds;
    private ValuePublisher<Long> filled, size;
    private boolean betweenProfiles;
    /** What waits for its turn: also over an island change, on the same profile. */
    private static final Kept<ArrayDeque<CollectionBanner>> WAITING = new Kept<>(ArrayDeque::new);
    private ArrayDeque<CollectionBanner> queue = new ArrayDeque<>();
    private int settling;
    /** Between two islands: what comes in now waits for the next one. */
    private boolean leaving;
    private ItemUpgrades items;
    private CollectionBanner shown;
    private boolean visible;
    private final Set<String> unseen = new HashSet<>();
    private long bannerUntil;
    private final Map<String, Long> recent = new LinkedHashMap<>();
    /** The run whose chests are open or were last finished: {@code F7}, {@code M3}, {@code K5}. */
    private String run;
    private long runAt;
    private long chestOpenUntil;
    private boolean chestOpen;
    /** "RARE DROP! Enchanted Book" names no enchant: the book that arrives next says which. */
    private long bookPendingUntil;
    private long bookPendingCount;
    /** A named book was logged before the feature that only says "Enchanted Book" told of the same one. */
    private long bookNamedUntil;

    @Override
    public void activate(FeatureContext context) {
        catalog = CollectionCatalog.bundled();
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        voice = OneVoice.of(context);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        prices = context.service(Prices.class);
        try {
            items = context.service(ItemUpgrades.class);
        } catch (IllegalStateException unavailable) {
            items = null; // Only the colour of the rarity comes from it.
        }
        for (var setting : List.of(BANNER, BANNER_LOOK, SOUND)) settings.get(setting);
        settings.get(SECONDS);
        settings.get(CHAT);
        trackers = context.service(Trackers.class);
        tracker = trackers.tracker(Id.of("collection_log"));
        odds = new CollectionOdds(values, settings, trackers);
        MagicFind.READING.join(context);
        ProgressReading.READING.join(context);
        context.own(values.observe(PlayerProgress.VALUE, ignored -> pinsOld = true));
        context.own(values.observe(MagicFind.TOTAL, ignored -> pinsOld = true));
        context.own(settings.onChange(DropOdds.SHOWN, ignored -> pinsOld = true));
        context.on(KillCredited.class, ignored -> pinsOld = true);
        view = context.own(values.publish(CollectionView.VIEW));
        banner = context.own(values.publish(CollectionBanner.VIEW));
        pinned = context.own(values.publish(CollectionPins.VIEW));
        context.own(context.service(Hud.class).add(CollectionPins.widget()));
        filled = context.own(values.publish(FILLED));
        size = context.own(values.publish(SIZE));
        visible = false;
        queue = WAITING.open(context);
        settling = SETTLE_TICKS;
        context.own(context.service(Hud.class).add(CollectionBanner.widget(this::look), this::visible));
        reload();
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            betweenProfiles = id.isEmpty();
            reload();
        }));
        context.own(values.observe(InFight.WHAT, what -> {
            // A fight that ends because the player leaves is not the moment either: the drop waits for the next island.
            if (what.isEmpty() && settling <= 0 && values.get(SkyblockValues.ISLAND).isPresent()) next(false);
        }));

        drops(context, "drop.rare", "item", "count");
        drops(context, "slayer.drop", "item", "count");
        drops(context, "fishing.treasure_catch", "item", "count");
        drops(context, "fishing.area_drop", "item", "count");
        drops(context, "garden.pest_drop", "item", "count");
        drops(context, "garden.fever_drop", "item", "amount");
        drops(context, "garden.visitor_rare_reward", "item", "");
        drops(context, "mining.corpse_valuable", "item", "count");
        // These tell of common loot too, which is no discovery: only what has a slot counts.
        context.own(triggers.listen(Id.of("foraging.tree_gift"), f -> {
            for (String name : String.valueOf(f.getOrDefault("bonus", "")).split(", ")) known(name, "", 1);
        }));
        context.own(triggers.listen(Id.of("gifts.reward"), f -> {
            String item = String.valueOf(f.getOrDefault("item", ""));
            known(item, item, f.get("amount") instanceof Number n ? n.longValue() : 1);
        }));
        context.own(triggers.listen(Id.of("dragon.loot"), f -> known(String.valueOf(f.getOrDefault("item", "")),
                String.valueOf(f.getOrDefault("id", "")), f.get("count") instanceof Number n ? n.longValue() : 1)));
        context.own(triggers.listen(CakeCounter.SOUL_FOUND, f -> drop("Cake Soul", "", 1, Optional.empty())));
        context.own(triggers.listen(Id.of("zealots.eye_dropped"), f -> drop("Summoning Eye", "",
                f.get("count") instanceof Number n ? n.longValue() : 1, Optional.empty())));

        var counted = new HashMap<String, List<CollectionCatalog.Source>>();
        for (var tab : catalog.tabs()) {
            for (var source : tab.sources()) {
                source.count().ifPresent(c -> counted.computeIfAbsent(c.trigger(), k -> new ArrayList<>()).add(source));
            }
        }
        counted.forEach((trigger, sources) -> context.own(triggers.listen(Id.of(trigger), f -> kill(sources, f))));
        context.own(triggers.listen(Id.of("dungeon.run_finished"), f -> setRun(String.valueOf(f.getOrDefault("floor", "")))));
        context.own(triggers.listen(Id.of("kuudra.run_done"), f -> setRun("K" + f.getOrDefault("tier", ""))));
        context.own(triggers.listen(EDIT, this::edit));

        context.on(MenuChanged.class, event -> {
            boolean wasOpen = chestOpen;
            chestOpen = event.menu().map(m -> CollectionPatterns.rewardChest(m.title())).orElse(false);
            event.menu().flatMap(m -> CollectionPatterns.runPage(m.title())).ifPresent(this::setRun);
            if (wasOpen && !chestOpen) chestOpenUntil = clock.millis() + CHEST_MS;
        });
        context.on(ItemGained.class, this::gained);
        // Last: what the other features still held arrives first.
        context.on(GameContextLeaving.class, EventPriority.LATE, ignored -> leave());
        context.scheduler().every(10, this::tick);
        // Last, so that it closes first: what it still holds belongs in the log.
        RareDrops.READING.join(context);
    }

    private void drops(FeatureContext context, String trigger, String itemField, String countField) {
        context.own(triggers.listen(Id.of(trigger), f -> {
            Object item = f.get(itemField);
            if (item == null) return;
            long count = countField.isEmpty() || !(f.get(countField) instanceof Number n) ? 1 : Math.max(1, n.longValue());
            Object id = f.get("item_id");
            drop(String.valueOf(item), id == null ? "" : String.valueOf(id), count, Optional.empty());
        }));
    }

    private void reload() {
        queue = WAITING.of(values);
        unseen.clear();
        recent.clear();
        shown = null;
        bookPendingCount = 0;
        bookNamedUntil = 0;
        banner.clear();
        if (betweenProfiles) {
            book = new CollectionBook();
            view.clear();
            pinned.clear();
            filled.clear();
            size.clear();
            return;
        }
        String label = tracker.label("log").orElse("");
        book = CollectionBook.load(label).orElseGet(() -> {
            // Keep the damaged log so nothing is lost; the next save starts a fresh one.
            tracker.setLabel("log.damaged", label);
            return new CollectionBook();
        });
        if (repair()) tracker.setLabel("log", book.save());
        publish();
    }

    /** What an older version filed wrong: drops whose slot came later, and kill counts of slayers and sea creatures. */
    private boolean repair() {
        boolean changed = book.fileDiscovered(catalog);
        if (!tracker.label("kills").orElse("").isEmpty()) return changed;
        tracker.setLabel("kills", "2");
        var slayer = trackers.tracker(Id.of("slayer"));
        var creatures = trackers.tracker(Id.of("sea_creature_species"));
        var fishing = new ArrayList<CollectionCatalog.Source>();
        for (var tab : catalog.tabs()) {
            for (var source : tab.sources()) {
                String trigger = source.count().map(CollectionCatalog.Count::trigger).orElse("");
                if (trigger.equals("fishing.species_caught")) fishing.add(source);
                if (!trigger.equals("slayer.boss_slain")) continue;
                // No slayer boss was counted here before: the slayer card's own count knows them.
                double kills = 0;
                for (int tier = 1; tier <= 5; tier++) kills += slayer.total("bosses_" + SLAYER_WORDS.get(source.id()) + "_" + tier);
                changed |= book.raiseKills(source.id(), Math.round(kills));
            }
        }
        // Every catch counted for every water. A larger number than the rest was set by the player and stays.
        long everywhere = fishing.stream().mapToLong(source -> book.kills(source.id())).min().orElse(0);
        if (everywhere == 0) return changed;
        for (var source : fishing) {
            if (book.kills(source.id()) != everywhere) continue;
            double caught = 0;
            for (String species : source.count().orElseThrow().match().orElseThrow().pattern().split("\\|")) {
                caught += creatures.total("species." + species);
            }
            book.correctKills(source.id(), Math.round(caught));
        }
        return true;
    }

    private void publish() {
        if (betweenProfiles) return;
        show(CollectionView.of(catalog, book, this::idForName));
    }

    private String idForName(String name) {
        return prices.idForName(name).orElse("");
    }

    private void show(CollectionView v) {
        view.set(v);
        filled.set((long) v.filled());
        size.set((long) v.size());
        pins(context(Optional.empty(), clock.millis()));
    }

    /** Pinned drops of this place, floor or slayer; one that can come from anywhere always shows. */
    private void pins(Context now) {
        place = now;
        pinsOld = false;
        var pins = new ArrayList<CollectionPins.Pin>();
        for (String key : book.pins()) {
            catalog.slot(key).filter(s -> !s.source().where().any() || score(s.source().where(), now) > 0).ifPresent(s -> {
                long since = book.kills(s.source().id()) - book.slot(key).map(CollectionBook.Entry::lastKc).orElse(0L);
                pins.add(new CollectionPins.Pin(s.item().id(), s.item().name(),
                        s.source().count().map(CollectionCatalog.Count::label).orElse(""), Math.max(0, since),
                        odds.rate(s), book.slot(key).isPresent() ? -1 : odds.byNow(s)));
            });
        }
        if (pins.isEmpty()) pinned.clear();
        else pinned.set(new CollectionPins(List.copyOf(pins)));
    }

    private void save() {
        tracker.setLabel("log", book.save());
        publish();
    }

    /** Kills come all evening and change one number: only the parts of the log they touch are built again. */
    private void save(List<CollectionCatalog.Source> changed, boolean drop) {
        tracker.setLabel("log", book.save());
        var v = values.get(CollectionView.VIEW).orElseThrow();
        for (var source : changed) v = v.with(catalog, book, this::idForName, source, drop);
        show(v);
    }

    private void setRun(String value) {
        if (value == null || value.isBlank() || value.equals("K")) return;
        run = value.toUpperCase(Locale.ROOT);
        runAt = clock.millis();
    }

    private void kill(List<CollectionCatalog.Source> sources, Map<String, Object> fields) {
        if (betweenProfiles) return;
        var changed = new ArrayList<CollectionCatalog.Source>(sources.size());
        for (var source : sources) {
            if (source.count().orElseThrow().counts(fields)) {
                book.addKill(source.id());
                if (slayer(source)) slayerCountedAt = clock.millis();
                changed.add(source);
            }
        }
        if (!changed.isEmpty()) save(changed, false);
    }

    private static boolean slayer(CollectionCatalog.Source source) {
        return source.count().map(CollectionCatalog.Count::trigger).orElse("").equals("slayer.boss_slain");
    }

    /**
     * A slayer boss drops a moment before "SLAYER QUEST COMPLETE!" counts it (recording of 2026-12-30: 5 ticks), so its
     * drop belongs to the kill that is still to come. The sidebar is a second late, hence the look at the last count.
     */
    private boolean beforeItsBoss(CollectionCatalog.Source source, long now) {
        return slayer(source) && values.get(InFight.WHAT).filter(InFight.SLAYER::equals).isPresent()
                && now - slayerCountedAt > SIDEBAR_LATE_MS;
    }

    private void gained(ItemGained event) {
        long now = clock.millis();
        boolean chest = chestOpen || now <= chestOpenUntil;
        boolean waitingBook = bookPendingCount > 0 && now <= bookPendingUntil;
        if (!chest && !waitingBook) return;
        String key = event.priceKey() == null || event.priceKey().isBlank() ? event.id() : event.priceKey();
        var slots = catalog.find(event.name(), key);
        if (slots.isEmpty()) return;
        if (waitingBook && !chest) bookPendingCount = 0;
        drop(event.name(), key, Math.max(1, event.count()), chest ? Optional.ofNullable(currentRun(now)) : Optional.empty());
    }

    private static final long SIDEBAR_LATE_MS = 2000;
    private long slayerCountedAt = Long.MIN_VALUE / 2;

    private String currentRun(long now) {
        return run != null && now - runAt <= RUN_MS ? run : null;
    }

    /** Logs loot that may be common: only when the log has a slot for it. */
    private void known(String name, String id, long count) {
        if (!catalog.find(name, id).isEmpty()) drop(name, id, Math.max(1, count), Optional.empty());
    }

    /** Logs one drop; {@code forcedRun} is the floor or tier of the reward chest it came from. */
    void drop(String name, String id, long count, Optional<String> forcedRun) {
        if (betweenProfiles || name.isBlank() || name.equalsIgnoreCase("coins")) return;
        long now = clock.millis();
        var keys = CollectionCatalog.keys(name);
        var slots = catalog.findById(id);
        if (slots.isEmpty()) slots = catalog.findByName(keys);
        // One book is "Smite VI" in chat and "Enchanted Book" in the inventory.
        String dedupe = String.join(" ", slots.isEmpty() ? keys : CollectionCatalog.keys(slots.getFirst().item().name()));
        recent.values().removeIf(t -> now - t > SAME_DROP_MS);
        if (recent.containsKey(dedupe)) return;
        recent.put(dedupe, now);
        if (DropNames.bookTitle(name).isPresent()) {
            if (bookPendingCount == 0) bookNamedUntil = now + SAME_LINE_MS;
            bookPendingCount = 0;
        }
        if (slots.isEmpty() && name.equalsIgnoreCase("Enchanted Book") && forcedRun.isEmpty()) {
            if (now <= bookNamedUntil) {
                bookNamedUntil = 0;
                recent.remove(dedupe);
                return;
            }
            bookPendingUntil = now + 3000;
            bookPendingCount += count;
            recent.remove(dedupe);
            return;
        }
        if (slots.isEmpty()) {
            discover(name, count, now, dedupe);
            return;
        }
        var slot = choose(slots, context(forcedRun, now), book);
        var source = slot.source();
        long kc = book.kills(source.id()) + (beforeItsBoss(source, now) ? 1 : 0);
        var result = book.record(slot.key(), count, now, kc);
        save(List.of(source), true);
        var tab = catalog.tabs().stream().filter(t -> t.name().equals(source.tab())).findFirst().orElseThrow();
        int sourceFilled = 0;
        for (var candidate : catalog.slots(source)) {
            if (book.slot(candidate.key()).isPresent()) sourceFilled++;
        }
        var fields = new HashMap<String, Object>();
        fields.put("item", slot.item().name());
        fields.put("item_id", slot.item().id());
        fields.put("count", count);
        fields.put("total", result.entry().count());
        fields.put("source", source.name());
        fields.put("tab", tab.name());
        fields.put("filled", sourceFilled);
        fields.put("size", source.items().size());
        fields.put("log_filled", book.filled());
        fields.put("log_size", catalog.size());
        fields.put("kc", kc);
        fields.put("first", result.first());
        result.sinceLast().ifPresent(n -> fields.put("kills_since_last", n));
        slot.item().oneIn().ifPresent(n -> fields.put("one_in", n));
        triggers.fire(LOGGED, Map.copyOf(fields));
        if (result.first()) triggers.fire(NEW_SLOT, Map.copyOf(fields));
        var card = new CollectionBanner(slot.item().id(), slot.item().name(), source.name(), sourceFilled,
                source.items().size(), source.count().map(CollectionCatalog.Count::label).orElse(""), kc,
                slot.item().oneIn(), result.first(), result.entry().count(), book.filled(), catalog.size(), row(source, slot.item().id()),
                rarity(slot.item().id()), stay());
        String mode = settings.get(BANNER);
        if (mode.equals("all") || mode.equals("new") && result.first()) show(card, name, slot.item().name());
        if (result.first()) {
            String spec = settings.get(SOUND);
            SoundChoice.parse(spec.isBlank() ? SOUND.defaultValue() : spec).ifPresent(alerts::play);
            if (settings.get(CHAT)) {
                String luck = card.luck();
                alerts.chat("Collection log · " + slot.item().name() + " · " + source.name() + " " + sourceFilled + "/"
                        + source.items().size(), (luck.isEmpty() ? "" : luck + "\n") + "Log " + book.filled() + "/"
                        + catalog.size() + "\nOpen it with /sbu log");
            }
        }
    }

    /** Doors and party need a little more time than the shortest a player can pick: the item still has to reach its slot. */
    private static final long SHOW_MS = 4500;

    private long stay() {
        long picked = Math.round(settings.get(SECONDS) * 1000);
        String look = look();
        return look.equals("door") || look.equals("party") ? Math.max(SHOW_MS, picked) : picked;
    }

    /** slot, card, party or door. */
    private String look() {
        String look = settings.get(BANNER_LOOK);
        return !look.equals("look") ? look : settings.get(THEME).equals("vanilla") ? "card" : "door";
    }

    private int rarity(String itemId) {
        return items == null ? NO_RARITY : items.facts(itemId).flatMap(CatalogFacts::tier).map(Rarity::rgb).orElse(NO_RARITY);
    }

    /** The row of the log a drop falls into, or null when the log does not show it. */
    private CollectionBanner.Row row(CollectionCatalog.Source source, String itemId) {
        return values.get(CollectionView.VIEW).stream().flatMap(v -> v.tabs().stream()).flatMap(t -> t.sources().stream())
                .filter(s -> s.id().equals(source.id())).findFirst()
                .map(s -> CollectionBanner.Row.of(s.items(), itemId, rarity(itemId))).orElse(null);
    }

    private void discover(String name, long count, long now, String key) {
        String where = values.get(SkyblockValues.ISLAND).map(Islands::id).orElse("");
        book.discover(name, count, now, where, key);
        tracker.setLabel("log", book.save());
        show(values.get(CollectionView.VIEW).orElseThrow().withDiscovered(catalog, book, this::idForName));
        triggers.fire(LOGGED, Map.of("item", name, "count", count, "source", "", "first", false, "discovered", true));
    }

    /** What the player is doing now, for choosing between slots that share an item. */
    record Context(String island, String slayer, String run) {}

    private Context context(Optional<String> forcedRun, long now) {
        String island = values.get(SkyblockValues.ISLAND).map(Islands::id).orElse("");
        String floor = forcedRun.orElseGet(() -> values.get(FLOOR).filter(f -> !f.isBlank()).orElse(currentRun(now)));
        if (floor != null && floor.startsWith("K")) island = "kuudras_hollow";
        else if (floor != null && forcedRun.isPresent()) island = "dungeon";
        return new Context(island, values.get(SLAYER).orElse(""), floor == null ? "" : floor);
    }

    /**
     * The slot a drop fills when several sources share the item: one whose place matches what the
     * player is doing (slayer, floor, island) wins; then an empty slot before a filled one; then
     * the first in log order.
     */
    static CollectionCatalog.Slot choose(List<CollectionCatalog.Slot> slots, Context now, CollectionBook book) {
        if (slots.size() == 1) return slots.getFirst();
        CollectionCatalog.Slot best = slots.getFirst();
        int bestScore = Integer.MIN_VALUE;
        for (var slot : slots) {
            int score = score(slot.source().where(), now);
            if (book.slot(slot.key()).isEmpty()) score += 1;
            if (score > bestScore) {
                bestScore = score;
                best = slot;
            }
        }
        return best;
    }

    private static int score(CollectionCatalog.Where where, Context now) {
        int score = 0;
        if (where.slayer().isPresent()) {
            score += !now.slayer().isEmpty() && where.slayer().get().matcher(now.slayer()).matches() ? 8 : -8;
        }
        if (where.floor().isPresent()) {
            score += !now.run().isEmpty() && where.floor().get().matcher(now.run()).matches() ? 8 : -8;
        }
        if (!where.islands().isEmpty()) {
            score += where.islands().contains(now.island()) ? 4 : -4;
        }
        return score;
    }

    /** The player may have hidden the banner, so it counts as told only once it is on screen. */
    private void visible(boolean now) {
        visible = now;
        if (!now) return;
        unseen.stream().filter(voice::promised).forEach(voice::tell);
        unseen.clear();
    }

    private void show(CollectionBanner card, String... names) {
        for (String name : names) {
            String news = OneVoice.drop(name);
            voice.promise(news);
            if (visible) voice.tell(news);
            else unseen.add(news);
        }
        queue.addLast(card);
        while (queue.size() > 5) queue.removeFirst();
        next(false);
    }

    /**
     * The next banner, when its turn has come: not in a run or a boss fight, where the drop waits for the end. A chest
     * that is open says the run is over, whatever else does not know it yet.
     *
     * @param over the one on screen has had its time
     */
    private void next(boolean over) {
        if (leaving || shown != null && !over) return;
        if (settings.get(BANNER).equals("off")) queue.clear();
        long now = clock.millis();
        boolean danger = InFight.now(values) && !chestOpen && now >= chestOpenUntil;
        shown = danger || betweenProfiles ? null : queue.pollFirst();
        if (shown == null) {
            banner.clear();
            return;
        }
        banner.set(shown);
        bannerUntil = clock.millis() + stay();
    }

    private void tick() {
        long now = clock.millis();
        if (settling > 0) settling -= 10;
        if (settling <= 0) leaving = false;
        if (shown != null ? now >= bannerUntil : settling <= 0 && !queue.isEmpty()) next(true);
        if (!betweenProfiles && !book.pins().isEmpty()) {
            var here = context(Optional.empty(), now);
            if (pinsOld || !here.equals(place)) pins(here);
        }
        if (now > bookPendingUntil) bookWithoutName();
    }

    /** On the way out nothing new comes up, and a banner that had no second to be read comes again on the next island. */
    private void leave() {
        leaving = true;
        bookWithoutName();
        settling = SETTLE_TICKS;
        if (shown != null && bannerUntil - clock.millis() > Math.round(settings.get(SECONDS) * 1000) - 1000) {
            queue.addFirst(shown);
            shown = null;
            banner.clear();
        }
    }

    /** No book arrived (a full inventory sends it to the stash, or a warp came first): keep it as a plain discovery. */
    private void bookWithoutName() {
        if (bookPendingCount == 0 || betweenProfiles) return;
        long count = bookPendingCount;
        bookPendingCount = 0;
        discover(DropNames.BOOK, count, clock.millis(), String.join(" ", CollectionCatalog.keys(DropNames.BOOK)));
    }

    private void edit(Map<String, Object> fields) {
        if (betweenProfiles) return;
        String action = String.valueOf(fields.getOrDefault("action", ""));
        switch (action) {
            case "kc" -> {
                String source = String.valueOf(fields.getOrDefault("source", ""));
                if (catalog.source(source).isEmpty() || !(fields.get("value") instanceof Number n)) return;
                book.setKills(source, n.longValue());
            }
            case "remove" -> {
                String item = String.valueOf(fields.getOrDefault("item", ""));
                for (var slot : catalog.find(item, "")) book.clear(slot.key());
            }
            case "pin" -> {
                String slot = String.valueOf(fields.getOrDefault("slot", ""));
                if (catalog.slot(slot).isEmpty()) return;
                book.pin(slot);
            }
            case "add" -> {
                String item = String.valueOf(fields.getOrDefault("item", ""));
                var slots = catalog.find(item, "");
                if (slots.isEmpty()) return;
                var slot = choose(slots, context(Optional.empty(), clock.millis()), book);
                book.record(slot.key(), 1, clock.millis(), book.kills(slot.source().id()));
            }
            default -> {
                return;
            }
        }
        save();
    }

    CollectionCatalog catalog() {
        return catalog;
    }
}
