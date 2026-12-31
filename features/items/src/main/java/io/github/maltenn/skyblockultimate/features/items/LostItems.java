package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.PetInfo;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.StorageStock;
import io.github.maltenn.skyblockultimate.api.item.WornSnapshot;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.AuctionPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.InFight;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.NpcSalePatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.items.LostItem.Why;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * What happened to a valuable item: remembers where each one with an id of its own was seen last, also after it is gone,
 * and why it went where the game said so. {@code /sbu find} lists it below what it finds.
 *
 * <p>In doubt an item is still where it was. It counts as missing only when its place was looked at again in full and it
 * is neither there nor with the player, and one sighting anywhere takes that back.
 */
@RegisterFeature(id = "items.lost_items")
public final class LostItems implements Feature, LostSearch.Source {
    public static final Setting<Long> MIN_WORTH = Setting.wholeNumber("items.lost_items.min_worth", 100_000, 0, 1_000_000_000L);
    public static final Setting<Boolean> BUY_BACK = Setting.toggle("items.lost_items.buy_back", true);
    public static final Setting<Long> BUY_BACK_LOSS = Setting.wholeNumber("items.lost_items.buy_back_loss", 1_000_000, 0,
            10_000_000_000L).more().onlyIf(BUY_BACK);
    private static final String ITEMS = "items", SALES = "sales";
    private static final String STAR = "SKYBLOCK_MENU";
    /** A place on the screen for less may have been half read. */
    private static final long LOOKED = 1_000;
    /** Missing for less may be lag, or a swap that is still on its way. */
    private static final long MISSED = 3_000;
    /** So many at once and nothing left: another inventory is on, not an accident. */
    private static final int OTHER_INVENTORY = 4;
    private static final long REPEAT = 600_000;
    /** An NPC that pays at least this share takes nothing away. */
    private static final double FAIR = 0.5;
    private static final int MOST_KNOWN = 600;
    private static final int MOST_EARLY = 20;

    /** Where an item may have gone without anybody seeing it. A warp right after a menu must not forget it. */
    private static final class Unsure {
        /** Menus that keep items and were open since everything was last where it belongs. */
        private String kept = "";
        private String swallowed = "";
    }

    private static final Kept<Unsure> UNSURE = new Kept<>(Unsure::new);

    /** What an item is, worked out once for each stack. */
    private record Known(String print, String id, String name, long worth, boolean valuable) {
        static final Known NONE = new Known("", "", "", 0, false);
    }

    /** What a menu means for the items in it. */
    private enum Role {
        UNREAD, NONE,
        /** All of it is on the screen: what is not there lies somewhere else. */
        PROVES,
        /** It has more pages or sets than this. */
        KEEPS,
        AUCTION, SALVAGE, DONATION, TRADE
    }

    /** One menu from its first contents until it closes. */
    private static final class Visit {
        private Menu menu;
        private Role role = Role.UNREAD;
        /** Empty for a menu that is no place. */
        private String place = "";
        /** When its contents were seen first. */
        private long since;
        private boolean filled, whole;
        private Set<String> prints = Set.of();

        private Visit(Menu menu) { this.menu = menu; }
    }

    private Settings settings;
    private Values values;
    private Prices prices;
    private InstantSource clock;
    private Alerts alerts;
    private Tracker tracker;
    private OpenChest chest;
    private String profile;
    private LostLedger ledger;
    private Map<Integer, SkyblockItem> slots, worn;
    private final IdentityHashMap<SkyblockItem, Known> known = new IdentityHashMap<>();
    private final Map<String, Known> carried = new HashMap<>();
    private boolean dirty, closed;
    /** A menu was open since the inventory was read. */
    private boolean stale;
    /** When the inventory was last looked at. */
    private long looked;
    private Visit visit;
    private Unsure unsure;
    /** Chat lines from before the profile was known, a moment after every warp. */
    private final List<Runnable> early = new ArrayList<>();
    /** What the game said about items that are about to be missed. */
    private final Map<String, Why> reasons = new HashMap<>();
    private Set<String> offer = Set.of();
    private final Map<String, Long> missing = new HashMap<>();
    /** Gone from a place that was looked at in full, and since when. */
    private final Map<String, Long> left = new HashMap<>();
    private final Map<String, Long> told = new HashMap<>();

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        prices = context.service(Prices.class);
        clock = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        chest = OpenChest.of(values);
        unsure = UNSURE.open(context);
        context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent()) identify(null);
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> identify(id.orElse(null))));
        context.own(values.observe(SkyblockValues.ALPHA, network -> {
            identify(null);
            identify(values.get(SkyblockValues.PROFILE_ID).orElse(null));
        }));
        identify(values.get(SkyblockValues.PROFILE_ID).orElse(null));
        context.own(LostSearch.of(values).serve(this));
        context.on(InventorySnapshot.class, event -> {
            slots = event.slots();
            dirty = true;
            stale = false;
            // What was bought, sold or moved a moment ago is known at once.
            if (closed) check();
        });
        context.on(WornSnapshot.class, event -> {
            worn = event.slots();
            dirty = true;
        });
        context.on(PricesUpdated.class, event -> {
            known.clear();
            dirty = true;
        });
        context.own(settings.onChange(MIN_WORTH, ignored -> {
            known.clear();
            dirty = true;
        }));
        context.on(MenuChanged.class, this::menu);
        context.service(SkyblockState.class).menu().ifPresent(menu -> {
            visit = new Visit(menu);
            visit.filled = !menu.items().isEmpty();
        });
        context.own(context.service(MenuPanels.class).add(context.featureId(), this::read));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), NpcSalePatterns.SOLD, line -> onceKnown(() -> sold(line))));
        context.own(chat.on(context.featureId(), NpcSalePatterns.BUYBACK, line -> onceKnown(() -> {
            ledger.boughtBack(line.group("item").strip(), line.number("amount"));
            save();
        })));
        context.own(chat.on(context.featureId(), TradePatterns.COMPLETED, line -> {
            offer.forEach(print -> reasons.put(print, Why.TRADED));
            offer = Set.of();
        }));
        context.own(chat.on(context.featureId(), TradePatterns.CANCELLED, line -> offer = Set.of()));
        context.own(chat.on(context.featureId(), AuctionPatterns.SOLD, line -> onceKnown(() -> auctioned(line))));
        context.own(chat.on(context.featureId(), AuctionPatterns.COLLECTED, line -> onceKnown(() -> auctioned(line))));
        context.scheduler().every(20, this::check);
        context.own(this::save);
    }

    @Override
    public LostLedger ledger() { return ledger; }

    @Override
    public void forget() {
        ledger.clear();
        tracker.removeLabel(ITEMS);
        tracker.removeLabel(SALES);
        tracker.erase();
        ledger.changed();
        dirty = true;
    }

    private void identify(String id) {
        if (Objects.equals(profile, id)) return;
        profile = id;
        ledger = null;
        carried.clear();
        reasons.clear();
        missing.clear();
        left.clear();
        offer = Set.of();
        unsure = UNSURE.of(values);
        dirty = true;
        if (id == null) return;
        ledger = LostLedger.load(tracker.label(ITEMS).orElse(""), tracker.label(SALES).orElse(""), clock.millis());
        var waiting = List.copyOf(early);
        early.clear();
        waiting.forEach(Runnable::run);
    }

    private void save() {
        if (ledger == null || !ledger.changed()) return;
        tracker.setLabel(ITEMS, ledger.items(clock.millis()));
        tracker.setLabel(SALES, ledger.sales());
    }

    /** Now, or when somebody knows whose items they are. */
    private void onceKnown(Runnable line) {
        if (ledger != null) line.run();
        else if (early.size() < MOST_EARLY) early.add(line);
    }

    /** The Rift has an inventory and storage of its own, and nothing there is for sale here. */
    private boolean here() {
        return ledger != null && values.get(SkyblockValues.ISLAND).isPresent() && !rift();
    }

    private boolean rift() { return values.get(SkyblockValues.ISLAND).map(Islands::id).filter("the_rift"::equals).isPresent(); }

    private Known known(SkyblockItem item) {
        var what = known.get(item);
        if (what != null) return what;
        if (known.size() > MOST_KNOWN) known.clear();
        String own = item.pet().flatMap(PetInfo::uuid).map(UUID::toString).or(item::uuid).orElse("");
        if (own.isBlank() || item.name().isBlank()) what = Known.NONE;
        else {
            var worth = prices.value(item);
            var rarity = item.pet().map(PetInfo::tier).or(item::rarity);
            // Nobody sells it, so no price says what it is worth.
            boolean rare = worth.isEmpty() && rarity.filter(tier -> tier.compareTo(Rarity.LEGENDARY) >= 0).isPresent();
            what = new Known(StorageStock.fingerprint(own), item.id(), item.name().strip(), Math.max(0, Math.round(worth.orElse(0))),
                    rare || worth.isPresent() && worth.getAsDouble() >= settings.get(MIN_WORTH));
        }
        known.put(item, what);
        return what;
    }

    private void see(Known item, String place, long now) {
        if (item.print.isEmpty() || !item.valuable && !ledger.knows(item.print)) return;
        ledger.see(new LostItem(item.print, item.id, item.name, item.worth, place, now, Why.THERE, 0, 0));
        left.remove(item.print);
        missing.remove(item.print);
    }

    // Menus

    private void menu(MenuChanged change) {
        if (change.menu().isEmpty() || change.opened()) finish();
        if (change.menu().isEmpty()) {
            closed = true;
            return;
        }
        Menu menu = change.menu().get();
        stale = true;
        if (visit == null) {
            visit = new Visit(menu);
            if (menu.type().equals("player_trade")) offer = Set.of();
        }
        visit.menu = menu;
        // The opening event has placeholder slots, contents come after it.
        if (!change.opened()) visit.filled = true;
    }

    /** Asked while a menu is open; nothing is drawn. */
    private Element read(MenuContents contents) {
        var menu = contents.menu().orElse(null);
        if (menu == null || visit == null || !visit.filled || visit.role == Role.NONE || !visit.menu.title().equals(menu.title())
                || !here()) return Element.EMPTY;
        if (visit.role == Role.UNREAD) visit.role = role(visit, menu);
        if (visit.role == Role.NONE) return Element.EMPTY;
        long now = clock.millis();
        if (visit.since == 0) visit.since = now;
        visit.whole = whole(menu, contents.items());
        if (visit.whole) items(menu, contents.items(), now);
        return Element.EMPTY;
    }

    private Role role(Visit visit, Menu menu) {
        switch (menu.type()) {
            case "manage_auctions", "create_bin_auction", "create_auction" -> { return Role.AUCTION; }
            case "salvage" -> { return Role.SALVAGE; }
            case "player_trade" -> { return Role.TRADE; }
            default -> { }
        }
        if (MuseumPatterns.CONFIRM.compiled().matcher(menu.title()).matches()) return Role.DONATION;
        var page = StorageLayout.page(menu.title());
        if (page.isPresent()) {
            // The Rift has its own, and somebody else's vault is no place of the player's.
            if (page.get().kind() == StorageLayout.Kind.RIFT || StorageLayout.visited(menu)) return Role.NONE;
            visit.place = LostPlace.page(page.get());
            return Role.PROVES;
        }
        if (menu.type().equals("storage_chest") && chest.corner().isPresent()) {
            visit.place = LostPlace.chest(chest.corner().get());
            return Role.PROVES;
        }
        visit.place = LostPlace.keeps(menu).orElse("");
        return visit.place.isEmpty() ? Role.NONE : Role.KEEPS;
    }

    private void items(Menu menu, List<SkyblockItem> items, long now) {
        if (visit.role == Role.TRADE) {
            var mine = new HashSet<String>();
            TradeSlots.assign(menu, items).placed().forEach((slot, item) -> {
                if (TradeSlots.side(slot) == TradeSlots.Side.YOU) mine.add(known(item).print);
            });
            // The last offer with something in it: the menu may be empty for a moment before it closes.
            if (!mine.isEmpty()) offer = mine;
            return;
        }
        var prints = new HashSet<String>();
        for (var item : items) {
            var what = known(item);
            if (what.print.isEmpty()) continue;
            prints.add(what.print);
            switch (visit.role) {
                case AUCTION -> {
                    left.remove(what.print);
                    missing.remove(what.print);
                    ledger.listed(what.print, now);
                }
                case DONATION -> reasons.put(what.print, Why.DONATED);
                case SALVAGE -> reasons.remove(what.print);
                default -> {
                    if (visit.role == Role.PROVES || ledger.knows(what.print)) see(what, visit.place, now);
                }
            }
        }
        // Taken out again it is with the player, and the reason is dropped there.
        if (visit.role == Role.SALVAGE) {
            for (String print : visit.prints) if (!prints.contains(print)) reasons.put(print, Why.SALVAGED);
        }
        visit.prints = prints;
    }

    /** Full items omit empty slots and buttons. Both lists name the same items, or the menu is half changed. */
    private static boolean whole(Menu menu, List<SkyblockItem> items) {
        var full = items.iterator();
        for (var slot : menu.items()) {
            if (slot.skyblockId().isEmpty()) continue;
            if (!full.hasNext() || !slot.skyblockId().get().equals(full.next().id())) return false;
        }
        return !full.hasNext();
    }

    private void finish() {
        var seen = visit;
        visit = null;
        // Before the profile is known it can hold something already, only nobody can look it up.
        if (seen == null || !here() && (ledger != null || rift())) return;
        long now = clock.millis();
        if (seen.role == Role.UNREAD) {
            seen.role = role(seen, seen.menu);
            // Which chest it was may be forgotten by now.
            if (seen.place.isEmpty() && seen.menu.type().equals("storage_chest")) seen.place = LostPlace.CHEST_UNREAD;
        }
        // An empty vault looks like one that still loads.
        boolean sure = ledger != null && seen.role == Role.PROVES && seen.whole && now - seen.since >= LOOKED
                && !(seen.menu.items().isEmpty() && StoragePatterns.VAULT.compiled().matcher(seen.menu.title()).matches());
        if (sure) {
            for (var item : ledger.in(seen.place)) if (!seen.prints.contains(item.print())) left.putIfAbsent(item.print(), now);
        } else if (!seen.place.isEmpty()) {
            unsure.kept = LostPlace.either(unsure.kept, seen.place);
        }
        LostPlace.swallows(seen.menu).filter(place -> seen.place.isEmpty()).ifPresent(place -> unsure.swallowed = place);
        save();
    }

    // The inventory

    private void check() {
        if (visit != null || stale) return;
        long now = clock.millis();
        if (slots == null || !here() || InFight.now(values) || slots.values().stream().noneMatch(item -> item.id().equals(STAR))) {
            // Another inventory, or one that is not there yet, says nothing about the player's own.
            missing.clear();
            return;
        }
        if (dirty) {
            dirty = false;
            carried.clear();
            carry(slots, now);
            if (worn != null) carry(worn, now);
        } else if (missing.isEmpty() && left.isEmpty() && !closed) {
            looked = now;
            return;
        }
        var gone = new ArrayList<LostItem>();
        int here = 0;
        for (var item : ledger.in(LostPlace.CARRIED)) {
            if (carried.containsKey(item.print())) here++;
            else gone.add(item);
        }
        moved(now);
        if (!gone.isEmpty()) miss(gone, here, now);
        if (missing.isEmpty() && left.isEmpty()) {
            unsure.kept = unsure.swallowed = "";
            reasons.clear();
            looked = now;
        }
        closed = false;
        save();
    }

    /** What was not in its place any more is not with the player either. */
    private void moved(long now) {
        if (left.isEmpty()) return;
        var gone = ledger.all().stream().filter(item -> item.there() && now - left.getOrDefault(item.print(), now) >= LOOKED).toList();
        left.values().removeIf(since -> now - since >= LOOKED);
        for (var item : unexplained(gone, now)) {
            if (unsure.kept.isEmpty()) ledger.gone(item.print(), Why.UNSEEN, item.place(), item.seen(), now);
            else ledger.put(item.print(), unsure.kept, now);
        }
    }

    /** Ends those that the game said something about, and returns the others. */
    private List<LostItem> unexplained(List<LostItem> gone, long now) {
        var open = new ArrayList<LostItem>();
        for (var item : gone) {
            var why = reasons.remove(item.print());
            if (why == null) open.add(item);
            else end(item, why, item.place(), now);
        }
        var sold = ledger.sell(open, Math.min(looked, now));
        missing.keySet().removeAll(sold);
        open.removeIf(item -> sold.contains(item.print()));
        return open;
    }

    private void carry(Map<Integer, SkyblockItem> stacks, long now) {
        for (var item : stacks.values()) {
            var what = known(item);
            if (what.print.isEmpty()) continue;
            carried.put(what.print, what);
            reasons.remove(what.print);
            see(what, LostPlace.CARRIED, now);
        }
    }

    /** @param here how many of the remembered items are still with the player */
    private void miss(List<LostItem> gone, int here, long now) {
        var open = unexplained(gone, now);
        boolean other = here == 0 && open.size() >= OTHER_INVENTORY && unsure.kept.isEmpty();
        for (var item : open) {
            long since = missing.computeIfAbsent(item.print(), id -> now);
            if (now - since < MISSED) continue;
            if (!unsure.kept.isEmpty()) {
                missing.remove(item.print());
                ledger.put(item.print(), unsure.kept, now);
            } else if (!other) {
                end(item, Why.UNSEEN, unsure.swallowed.isEmpty() ? LostPlace.CARRIED : unsure.swallowed, since);
            }
        }
    }

    private void end(LostItem item, Why why, String place, long now) {
        missing.remove(item.print());
        ledger.gone(item.print(), why, place, Math.min(looked, now), now);
    }

    // What the game says

    private void sold(TextMatch line) {
        String name = line.group("item").strip();
        long amount = line.number("amount"), coins = line.number("coins"), now = clock.millis();
        var own = amount == 1 ? ledger.carried(name) : Optional.<Long>empty();
        double worth = own.map(Long::doubleValue).orElseGet(() -> prices.idForName(name).map(id -> prices.valueOf(id).orElse(0)).orElse(0.0) * amount);
        ledger.sold(name, amount, coins, now);
        save();
        if (!settings.get(BUY_BACK) || worth - coins < settings.get(BUY_BACK_LOSS) || coins >= worth * FAIR) return;
        // Who sells several of them means it.
        Long before = told.put(name, now);
        if (before != null && now - before < REPEAT) return;
        alerts.line("Buy it back in any NPC shop within 1h · " + name + ", worth " + Format.coins(worth), 6);
    }

    private void auctioned(TextMatch line) {
        ledger.auctioned(line.group("item").strip(), line.number("coins"), clock.millis());
        save();
    }
}
