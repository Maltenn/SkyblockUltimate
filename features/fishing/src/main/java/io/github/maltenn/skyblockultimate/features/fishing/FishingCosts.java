package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * What fishing uses up. The bait shown in the last hotbar slot counts down by itself; bait without that preview is
 * read from the inventory or from the sack message. Only small steps while fishing count, so bait that is moved,
 * bought or put away never does.
 */
final class FishingCosts {
    static final String BAIT_USED = "bait_used";
    static final String BAIT_COST = "bait_cost";
    /** Everything but bait. */
    static final String OTHER_COST = "other_cost";
    static final String UNPRICED = "cost_unpriced";
    private static final int PREVIEW_SLOT = 8;
    /** Hypixel takes one or two at once; anything larger was moved. */
    private static final int MAX_STEP = 4;
    /** Bait goes with the cast and comes back when that cast caught nothing, which can take a while. */
    private static final long PREVIEW_MS = 60_000, REFUND_MS = 60_000, IN_USE_MS = 180_000;
    private static final int LOSS_AFTER = 100;

    private record Preview(String id, long left, int stack) {}

    record Loss(String bait, long coins) {}

    private final Tracker tracker;
    private final Prices prices;
    private final FishingLoot loot;
    private final InstantSource clock;
    private Preview preview;
    /** The last preview seen: the slot shows the menu star again as soon as the rod is put away. */
    private Preview known;
    private boolean moved;
    private long previewAt = Long.MIN_VALUE;
    private String bait;
    private long baitAt = Long.MIN_VALUE;
    private long refundable;
    /** What the preview itself added to or took from the inventory in the last snapshot. */
    private final Map<String, Integer> shift = new HashMap<>();

    FishingCosts(Tracker tracker, Prices prices, FishingLoot loot, InstantSource clock) {
        this.tracker = tracker;
        this.prices = prices;
        this.loot = loot;
        this.clock = clock;
    }

    void reset() {
        preview = null;
        known = null;
        moved = false;
        previewAt = Long.MIN_VALUE;
        baitAt = Long.MIN_VALUE;
        bait = null;
        refundable = 0;
        shift.clear();
    }

    /** A menu that can hold bait was open: the next count is a new start. */
    void moved() {
        moved = true;
    }

    private boolean within(long time, long millis) {
        return time != Long.MIN_VALUE && clock.millis() - time <= millis;
    }

    /**
     * @param caught whether a catch line just named this bait, so that one more is a catch and not a refund
     * @return whether the costs changed
     */
    boolean snapshot(InventorySnapshot inventory, boolean fishing, Predicate<String> caught) {
        var item = inventory.slots().get(PREVIEW_SLOT);
        long left = item != null && BaitReadings.bait(item) ? BaitReadings.remaining(item) : -1;
        Preview next = left < 0 ? null : new Preview(item.id(), left, item.count());
        shift.clear();
        if (preview != null) shift.merge(preview.id(), -preview.stack(), Integer::sum);
        if (next != null) shift.merge(next.id(), next.stack(), Integer::sum);
        preview = next;
        if (next == null) return false;
        boolean changed = false;
        if (known != null && known.id().equals(next.id()) && !moved && fishing) {
            long used = known.left() - next.left();
            if (used > 0 && used <= MAX_STEP) {
                use(next.id(), used);
                changed = true;
            } else if (used < 0 && -used <= MAX_STEP && !caught.test(next.id())) {
                changed = refund(next.id(), -used) > 0;
            }
        }
        known = next;
        moved = false;
        previewAt = clock.millis();
        return changed;
    }

    /** The part of an inventory gain that is not the preview appearing. */
    int gained(String key, int count) {
        return count - shift.getOrDefault(key, 0);
    }

    boolean lost(String id, String key, int count) {
        int real = count + shift.getOrDefault(key, 0);
        if (!BaitReadings.bait(id) || real <= 0 || real > MAX_STEP || previewed(id)) return false;
        use(id, real);
        return true;
    }

    private boolean previewed(String id) {
        return known != null && known.id().equals(id) && within(previewAt, PREVIEW_MS);
    }

    /** A sack message covers up to half a minute. It only counts where no preview was seen. */
    boolean sack(String id, long used) {
        if (previewed(id) || used == 0) return false;
        if (used < 0) return refund(id, -used) > 0;
        use(id, used);
        return true;
    }

    private void use(String id, long count) {
        if (!id.equals(bait)) refundable = 0;
        bait = id;
        baitAt = clock.millis();
        refundable = Math.min(MAX_STEP, refundable + count);
        String name = BaitReadings.name(id);
        tracker.count(BAIT_USED, count);
        tracker.count("used." + name, count);
        spend(id, name, count, BAIT_COST);
    }

    /** Bait that was not spent comes back. Returns how many of these are that. */
    long refund(String id, long count) {
        if (!id.equals(bait) || !within(baitAt, REFUND_MS)) return 0;
        long back = Math.min(count, refundable);
        if (back <= 0) return 0;
        refundable -= back;
        String name = BaitReadings.name(id);
        tracker.count(BAIT_USED, -back);
        tracker.count("used." + name, -back);
        double coins = Math.min(back * price(id), tracker.session("cost." + name));
        if (coins > 0) {
            tracker.count(BAIT_COST, -coins);
            tracker.count("cost." + name, -coins);
        } else if (tracker.session(UNPRICED) >= back) {
            tracker.count(UNPRICED, -back);
        }
        return back;
    }

    /** Something other than bait. */
    void spend(String id, String name, long count) {
        spend(id, name, count, OTHER_COST);
    }

    private void spend(String id, String name, long count, String counter) {
        double unit = price(id);
        if (unit <= 0) {
            tracker.count(UNPRICED, count);
            return;
        }
        tracker.count(counter, count * unit);
        tracker.count("cost." + name, count * unit);
    }

    /** What replacing one costs. Where only NPC prices count, what an NPC would have paid for it. */
    private double price(String id) {
        if (prices.valuation() == Valuation.NPC || TrophyInventory.fillet(id) > 0) return loot.value(id);
        return prices.bazaarBuy(id).orElseGet(() -> FishingProfit.price(prices, id));
    }

    double session() {
        return Math.max(0, tracker.session(BAIT_COST)) + tracker.session(OTHER_COST);
    }

    double total() {
        return Math.max(0, tracker.total(BAIT_COST)) + tracker.total(OTHER_COST);
    }

    double perHour() {
        return Math.max(0, tracker.perHour(BAIT_COST)) + tracker.perHour(OTHER_COST);
    }

    /** Whether a cost of 0 is one that came back, and not a session that just began. */
    static boolean counted(Tracker tracker) {
        var counters = tracker.sessionCounters();
        return counters.contains(BAIT_COST) || counters.contains(OTHER_COST);
    }

    /** Loot counts for the bait in use. */
    void earned(double coins) {
        if (bait != null && within(baitAt, IN_USE_MS)) tracker.count("earned." + BaitReadings.name(bait), coins);
    }

    /** The bait in use once it has cost more than everything caught with it. */
    Optional<Loss> loss() {
        if (bait == null || !within(baitAt, IN_USE_MS)) return Optional.empty();
        String name = BaitReadings.name(bait);
        if (tracker.session("used." + name) < LOSS_AFTER) return Optional.empty();
        long coins = Math.round(tracker.session("cost." + name) - tracker.session("earned." + name));
        return coins > 0 ? Optional.of(new Loss(name, coins)) : Optional.empty();
    }
}
