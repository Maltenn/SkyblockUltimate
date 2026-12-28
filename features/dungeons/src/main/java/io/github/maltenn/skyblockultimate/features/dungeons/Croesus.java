package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventoryQuery;
import io.github.maltenn.skyblockultimate.api.item.MenuClick;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.SaleFees;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.Consumer;

@RegisterFeature(id = "dungeons.croesus")
public final class Croesus implements Feature {
    public static final Setting<String> FINISHED = Setting.choice("dungeons.croesus.finished", "dim", "keep", "dim", "hide");
    public static final ValueKey<Long> FINISHED_COUNT = ValueKey.of("dungeon.croesus_finished", Long.class);
    private static final Optional<MenuItem> BLANK = Optional.of(new MenuItem(0, "minecraft:gray_stained_glass_pane",
            Optional.empty(), 1, "", List.of()));
    private final Map<Integer, CroesusLore.Run> runs = new HashMap<>();
    private final Set<Integer> rerolled = new HashSet<>();
    /** Runs in which the player has seen that no chest left is worth a key. */
    private Set<Integer> poor = Set.of();
    private static final Kept<CroesusKeys> KEYS = new Kept<>(CroesusKeys::new);
    private CroesusKeys keys;
    private boolean atList;
    private Subscription blanks = () -> { };
    private boolean key;
    private boolean profileKnown;
    public static final ValueKey<Long> UNCLAIMED = ValueKey.of("dungeon.croesus_unclaimed", Long.class);
    public static final ValueKey<Long> LEFT = ValueKey.of("dungeon.croesus_capacity_left", Long.class);
    public static final ValueKey<Long> EXPIRY = ValueKey.of("dungeon.croesus_next_expiry_seconds", Long.class);
    public static final Setting<Long> THRESHOLD = Setting.wholeNumber("dungeons.croesus.threshold", 50, 1, 60);
    public static final Setting<Long> EXPIRY_HOURS = Setting.wholeNumber("dungeons.croesus.expiry_hours", 6, 0, 48);
    private CroesusPages pages;
    private CroesusPages.Counts counts;
    private InstantSource clock;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private ValuePublisher<Long> unclaimed;
    private ValuePublisher<Long> left;
    private ValuePublisher<Long> expiry;

    @Override
    public void activate(FeatureContext context) {
        Values values = context.service(Values.class);
        unclaimed = context.own(values.publish(UNCLAIMED));
        left = context.own(values.publish(LEFT));
        expiry = context.own(values.publish(EXPIRY));
        clock = context.service(InstantSource.class);
        pages = new CroesusPages(context.service(Trackers.class).tracker(context.featureId()));
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        Prices prices = context.service(Prices.class);
        var overlays = context.service(SlotOverlays.class);
        var inventory = context.service(InventoryQuery.class);
        var game = context.service(SkyblockState.class);
        profileKnown = values.get(SkyblockValues.PROFILE_ID).isPresent();
        keys = KEYS.open(context);
        atList = false;
        var finished = context.own(values.publish(FINISHED_COUNT));
        context.own(overlays.addMenuSlots(context.featureId(), (item, menu) -> {
            var run = runs.get(item.slot());
            if (run == null || !menu.type().equals("croesus")) return Optional.empty();
            if (hidden(run)) return Optional.of(SlotDecoration.highlight(0));
            var mark = run.decoration(settings.get(FINISHED).equals("dim"),
                    key && !poor.contains(item.slot()));
            return Optional.of(mark.corner().isEmpty() && run.status() != CroesusLore.Status.DONE && rerolled.contains(item.slot())
                    ? mark.withCorner("K", 0xD58CFF) : mark);
        }));
        context.own(() -> blanks.close());
        context.own(overlays.addIcons(context.featureId(),
                (name, lore, menu) -> decorate(name, lore, menu, prices)));
        Consumer<Optional<Menu>> read = open -> {
            runs.clear();
            rerolled.clear();
            poor = Set.of();
            blanks.close();
            blanks = () -> { };
            var menu = open.filter(Croesus::storage).orElse(null);
            if (menu == null || !menu.type().equals("croesus")) finished.clear();
            boolean list = menu != null && menu.type().equals("croesus");
            if (list && !atList) keys.back();
            atList = list;
            open.filter(m -> m.type().equals("dungeon_rewards")).ifPresent(m -> remember(m, prices, SaleFees.of(values)));
            if (menu == null) return;
            pages.observe(menu, now(), runs);
            if (menu.type().equals("croesus")) {
                for (var entry : runs.entrySet()) {
                    var lines = game.struckLore(entry.getKey());
                    if (lines.isEmpty()) continue;
                    var run = entry.getValue();
                    if (run.status() == CroesusLore.Status.OPENED && struck(lines, ChestProfitPatterns.KEY)) {
                        entry.setValue(new CroesusLore.Run(CroesusLore.Status.DONE, run.label(), run.seconds()));
                    }
                    if (struck(lines, CroesusLore.KISMET)) rerolled.add(entry.getKey());
                }
                // Registered only while there is something to hide: menus are drawn plainly without it.
                if (runs.values().stream().anyMatch(this::hidden)) {
                    blanks = overlays.addMenuPictures(context.featureId(), (item, shown) -> {
                        var run = shown.type().equals("croesus") ? runs.get(item.slot()) : null;
                        return run != null && hidden(run) ? BLANK : Optional.empty();
                    });
                }
                finished.set(runs.values().stream().filter(r -> r.status() == CroesusLore.Status.DONE).count());
                key = runs.values().stream().anyMatch(r -> r.status() == CroesusLore.Status.OPENED)
                        && (inventory.contains(item -> item.id().equals(DungeonStock.KEY) && item.count() > 0)
                        || DungeonStock.reading(values, DungeonStock.KEY, "Dungeon Chest Key", clock.millis())
                                .filter(e -> e.amount() > 0).isPresent());
                if (key) poor = poor(menu);
            }
            refresh(false);
        };
        context.on(MenuChanged.class, event -> read.accept(event.menu()));
        context.on(MenuClick.class, click -> {
            var run = runs.get(click.slot());
            var menu = run == null ? null : game.menu().filter(m -> m.type().equals("croesus")).orElse(null);
            if (menu == null) return;
            var icon = menu.item(click.slot());
            var page = page(menu);
            if (icon.isPresent() && page.isPresent()) {
                keys.click(CroesusKeys.place(page.getAsInt(), click.slot()), icon.get(), run.label(), clock.millis());
            }
        });
        // Croesus keeps won runs only, and none of the Entrance.
        context.own(triggers.listen(DungeonStats.BOSS_DEFEATED, fields -> {
            if (!"E".equals(fields.get("floor"))) stored();
        }));
        context.own(triggers.listen(Id.of("kuudra.run_recorded"), fields -> stored()));
        context.own(values.observe(SkyblockValues.ISLAND, island -> refresh(inHub(values))));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            keys = KEYS.of(values);
            // After a warp the id arrives last. An open page is this profile's: read it again so it is saved there.
            if (!profileKnown && id.isPresent()) {
                read.accept(game.menu());
            } else {
                runs.clear();
                finished.clear();
            }
            profileKnown = id.isPresent();
            refresh(inHub(values));
        }));
        refresh(inHub(values));
        context.scheduler().every(20, () -> {
            long time = now();
            if (time >= counts.refreshAt()) refresh(false);
            else if (counts.unclaimed() > 0) expiry.set(counts.next() - time);
        });
    }

    private static boolean struck(List<String> lines, TextPattern pattern) {
        for (String line : lines) if (ChestProfitReader.matches(pattern, line)) return true;
        return false;
    }

    private boolean hidden(CroesusLore.Run run) {
        return run.status() == CroesusLore.Status.DONE && settings.get(FINISHED).equals("hide");
    }

    private void stored() {
        if (counts != null && now() >= counts.refreshAt()) refresh(false);
        pages.finished(now());
        keys.finished();
        refresh(true);
    }

    private static OptionalInt page(Menu menu) {
        String page = menu.titleDetail().orElse("1/1");
        return CluePatterns.PAGE.compiled().matcher(page).matches() ? OptionalInt.of(page.charAt(0) - '0') : OptionalInt.empty();
    }

    /** The marks that would send the player into a run for nothing. */
    private Set<Integer> poor(Menu menu) {
        var page = page(menu);
        if (keys.isEmpty() || page.isEmpty() || !settings.get(ChestProfit.KEY_ADVICE)) return Set.of();
        var icons = new HashMap<Integer, MenuItem>();
        var opened = new HashSet<Integer>();
        runs.forEach((slot, run) -> menu.item(slot).ifPresent(icon -> {
            icons.put(slot, icon);
            if (run.status() == CroesusLore.Status.OPENED) opened.add(slot);
        }));
        return keys.poor(page.getAsInt(), icons, opened, settings.get(ChestProfit.KEY_MARGIN));
    }

    private void remember(Menu menu, Prices prices, SaleFees fees) {
        var offers = new ArrayList<CroesusKeys.Offer>();
        var chests = new ArrayList<ChestProfitReader.Chest>();
        for (var item : menu.items()) {
            var chest = ChestProfitReader.icon(item);
            if (chest.isPresent()) chests.add(chest.get());
            else if (ChestProfitReader.matches(ChestProfitPatterns.CHEST_NAME, item.name())) {
                offers.add(new CroesusKeys.Offer(item.name().strip(), 0, false,
                        item.lore().stream().anyMatch(line -> ChestProfitReader.matches(ChestProfitPatterns.OPENED, line))));
            }
        }
        var options = ChestProfit.options(settings);
        var market = ChestProfitLedger.market(prices, options, ChestProfitLedger.npc(prices, settings.get(ChestProfit.PRICE)),
                fees);
        for (var row : ChestProfitLedger.rank(chests, market, options, true).rows()) {
            offers.add(new CroesusKeys.Offer(row.tier(), row.profit(), row.complete(), row.chest().opened()));
        }
        keys.list(ChestProfit.floor(menu.title()), offers, clock.millis());
    }

    private static boolean inHub(Values values) {
        return values.get(SkyblockValues.ISLAND).map(Islands::id).orElse("").equals("dungeon_hub");
    }

    private long now() {
        return clock.instant().getEpochSecond();
    }

    private void refresh(boolean checkpoint) {
        long time = now();
        counts = pages.counts(time);
        unclaimed.set(counts.unclaimed());
        left.set(CroesusPages.LIMIT - counts.stored());
        if (counts.unclaimed() > 0) expiry.set(counts.next() - time);
        else expiry.clear();
        long hours = settings.get(EXPIRY_HOURS);
        long soon = checkpoint && profileKnown && hours > 0 ? pages.expiring(counts, time, hours * 3600) : 0;
        if (soon > 0) {
            triggers.fire(Id.of("dungeon.croesus_expiring"), Map.of("count", soon, "seconds", counts.next() - time));
            alerts.chat("Croesus: " + soon + (soon == 1 ? " unopened run is" : " unopened runs are") + " gone within " + hours + "h.");
        }
        if (pages.warn(counts.stored(), settings.get(THRESHOLD), checkpoint)) {
            triggers.fire(Id.of("dungeon.croesus_near_full"),
                    Map.of("stored", counts.stored(), "unclaimed", counts.unclaimed()));
            alerts.chat("Croesus: " + counts.stored() + "/60 runs stored, " + counts.unclaimed() + " unclaimed.");
        }
    }

    private static boolean storage(Menu menu) {
        return menu.type().equals("croesus") || menu.type().equals("vesuvius");
    }

    static SlotDecoration decorate(ChestProfitLedger.Result row, ChestProfitLedger.Ranking ranking, boolean tint) {
        var highlight = java.util.OptionalInt.empty();
        if (tint && ranking.best() == row) highlight = java.util.OptionalInt.of(0x403adf86);
        else if (tint && ranking.second() == row) highlight = java.util.OptionalInt.of(0x28ffcf55);
        return new SlotDecoration(ChestProfitCard.slot(row), 0xffffff, highlight);
    }

    static Optional<SlotDecoration> decorate(String name, List<String> lore, Menu menu, Prices prices) {
        if (storage(menu)) return CroesusLore.run(name, lore).map(CroesusLore.Run::decoration);
        return Optional.empty();
    }
}
