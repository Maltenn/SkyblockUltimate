package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.MuseumBook.Status.DONATED;
import static io.github.maltenn.skyblockultimate.features.items.MuseumBook.Status.MISSING;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.SharedListener;
import io.github.maltenn.skyblockultimate.api.feature.SharedReading;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.MuseumEntry;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.feature.ServerChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * What the Museum menu showed as donated and missing, kept per profile. Clean out and dungeon salvage count on it, so it
 * does not end with {@link Museum}, whose panel, tooltip and question belong to that feature alone.
 */
final class MuseumReading implements Feature {
    static final SharedReading<MuseumReading> READING = new SharedReading<>(MuseumReading::new);
    static final SharedListener<Listener> LISTENER = new SharedListener<>();
    /** Named after the feature that first kept the pages. */
    private static final Id TRACKER = Id.of("items.museum");

    /** What the Museum feature hears of it. */
    interface Listener {
        /** Another profile, or none known. */
        void switched(String profile);
        /** What is donated or missing, or its price, is new. */
        void changed();
        void opened(MuseumMenuRead page, String title);
        void closed();
    }

    private final Map<String, ValuePublisher<Long>> counts = new HashMap<>();
    private ValuePublisher<Double> percent, value;
    private ValuePublisher<String> goalName;
    private ValuePublisher<MuseumNeeds> needs;
    private Values values;
    private Prices prices;
    private ItemUpgrades items;
    private Tracker tracker;
    private InstantSource clock;
    private Triggers triggers;
    private String profile, island;
    private MuseumGoal goal;
    private MuseumBook book = new MuseumBook();
    private List<MuseumEntry> catalog = List.of();
    private MuseumChains chains = new MuseumChains(catalog);
    private Set<String> covered = Set.of();
    private final Set<String> witnessed = new HashSet<>();
    private final Map<String, Boolean> categories = new HashMap<>();
    private Collection<SkyblockItem> inventory = List.of();
    private boolean dirty;
    private final Map<String, MuseumBook> unsaved = new HashMap<>();

    private MuseumReading() {}

    @Override
    public void activate(FeatureContext ctx) {
        items = ItemValue.upgrades(ctx);
        if (items == null) return; // Replay environments may omit the platform catalogue.
        prices = ctx.service(Prices.class);
        clock = ctx.service(InstantSource.class);
        triggers = ctx.service(Triggers.class);
        tracker = ctx.service(Trackers.class).tracker(TRACKER);
        values = ctx.service(Values.class);
        for (String key : List.of("donated", "total", "special", "milestone", "xp", "xp_total", "goal_xp", "missing")) {
            counts.put(key, ctx.own(values.publish(ValueKey.of("items.museum_" + key, Long.class))));
        }
        percent = ctx.own(values.publish(ValueKey.of("items.museum_percent", Double.class)));
        value = ctx.own(values.publish(ValueKey.of("items.museum_value", Double.class)));
        needs = ctx.own(values.publish(MuseumNeeds.KEY));
        goalName = ctx.own(values.publish(ValueKey.of("items.museum_goal", String.class)));
        identify(values.get(SkyblockValues.PROFILE_ID).orElse(null));
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, id -> identify(id.orElse(null))));
        ctx.own(values.observe(SkyblockValues.ISLAND, mode -> {
            String next = mode.map(Islands::id).orElse("");
            if (!next.equals(island)) baseline();
            island = next;
        }));
        ctx.on(ServerChanged.class, ignored -> baseline());
        ctx.on(MenuChanged.class, event -> {
            if (event.menu().isEmpty()) listener().ifPresent(Listener::closed);
            if (profile == null || !event.contentsArrived()) return;
            var menu = event.menu().orElseThrow();
            var read = MuseumMenuRead.read(menu, catalog(), prices);
            if (read == null) return;
            learn(read);
            listener().ifPresent(museum -> {
                if (read.panel) museum.opened(read, menu.title());
                else museum.changed();
            });
        });
        // Saved pages can be there before the item list and the prices are.
        ctx.on(PricesUpdated.class, ignored -> {
            if (profile == null) return;
            catalog();
            publish();
            listener().ifPresent(Listener::changed);
        });
        ctx.on(InventorySnapshot.class, snapshot -> {
            inventory = snapshot.slots().values();
            if (profile != null) flag(inventory);
        });
        ctx.scheduler().every(1200, this::save);
        ctx.own((Subscription) this::save);
    }

    private Optional<Listener> listener() { return LISTENER.of(values); }

    boolean ready() { return profile != null; }
    MuseumBook book() { return book; }
    MuseumGoal goal() { return goal; }
    Collection<SkyblockItem> inventory() { return inventory; }

    MuseumChains catalog() {
        var current = items.museumEntries();
        if (current != catalog) {
            catalog = current;
            chains = new MuseumChains(current);
            covered = book.covered(chains, clock.millis());
        }
        return chains;
    }

    /** Not donated, and no better version of it is. */
    boolean missing(String id) { return !covered.contains(id) && book.status(id, clock.millis()) == MISSING; }

    private void baseline() {
        witnessed.clear();
        categories.clear();
        listener().ifPresent(Listener::closed);
    }

    private void identify(String id) {
        // After a warp the id arrives after the inventory, and the next snapshot only comes with a change.
        boolean first = profile == null && id != null;
        baseline();
        // A warp withdraws the ID while the tracker still belongs to this profile, then restarts the feature.
        if (id == null) save();
        // Trackers already point at a different new profile when the observer runs.
        else if (dirty && profile != null) unsaved.put(profile, book);
        profile = id;
        if (!first) inventory = List.of();
        book = id == null ? new MuseumBook() : MuseumBook.decode(tracker.label("museum").orElse(""));
        dirty = unsaved.containsKey(id);
        if (dirty) book = unsaved.remove(id);
        listener().ifPresent(museum -> museum.switched(id));
        catalog();
        publish();
        if (first) flag(inventory);
    }

    private void save() {
        if (dirty && profile != null) tracker.setLabel("museum", book.encode());
        dirty = false;
    }

    /** An item that says it was donated proves it. */
    void flag(Collection<SkyblockItem> seen) {
        var flags = new MuseumMenuRead();
        for (var item : seen) {
            if (!MuseumTooltip.donated(item)) continue;
            var keys = catalog().keys(item.id());
            if (keys.size() == 1 && book.status(keys.getFirst(), clock.millis()) != DONATED) flags.states.put(keys.getFirst(), DONATED);
        }
        if (flags.states.isEmpty()) return;
        learn(flags);
        listener().ifPresent(Listener::changed);
    }

    private void learn(MuseumMenuRead read) {
        long now = clock.millis();
        book.apply(read, chains, now);
        dirty = true;
        publish();
        read.complete.forEach((name, full) -> {
            if (Boolean.FALSE.equals(categories.put(name, full)) && full) {
                triggers.fire(Id.of("items.museum_category_complete"), Map.of("category", name));
            }
        });
        read.states.forEach((id, state) -> {
            if (state == MISSING && !covered.contains(id)) witnessed.add(id);
            if (state != DONATED || !witnessed.remove(id)) return;
            var entry = chains.entries.get(id);
            triggers.fire(Id.of("items.museum_donated"), Map.of("id", id, "name", MuseumRanking.name(entry, prices),
                    "xp", (long) entry.xp(), "category", entry.skill()));
        });
        witnessed.removeAll(covered);
    }

    private void count(String key, Long number) {
        if (number == null) counts.get(key).clear();
        else counts.get(key).set(number);
    }

    private void publish() {
        count("donated", book.done);
        count("total", book.total);
        count("special", book.special);
        count("milestone", book.milestone);
        goal = MuseumGoal.next(book);
        count("goal_xp", goal == null ? null : goal.left());
        if (goal == null) goalName.clear();
        else goalName.set(goal.name());
        count("xp", book.xp);
        count("xp_total", book.xpTotal);
        if (book.percent != null) percent.set(book.percent);
        else if (book.total != null && book.total > 0) percent.set(100.0 * book.done / book.total);
        else percent.clear();
        long now = clock.millis();
        covered = book.covered(chains, now);
        double worth = 0;
        long missing = 0;
        boolean known = false;
        var wanted = new HashSet<String>();
        for (String key : book.observed()) {
            var entry = chains.entries.get(key);
            if (entry == null) continue;
            var status = book.status(key, now);
            if (status == DONATED) {
                known = true;
                for (String piece : entry.pieces()) worth += prices.worthOf(piece).orElse(0);
            } else if (status == MISSING && !covered.contains(entry.id())) {
                missing++;
                wanted.addAll(entry.pieces());
                known = true;
            }
        }
        count("missing", known ? missing : null);
        if (wanted.isEmpty()) needs.clear();
        else needs.set(new MuseumNeeds(Set.copyOf(wanted), chains));
        if (worth > 0) value.set(worth);
        else value.clear();
    }
}
