package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.GameContextLeaving;
import io.github.maltenn.skyblockultimate.api.feature.SharedListener;
import io.github.maltenn.skyblockultimate.api.feature.SharedReading;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.skyblock.DyePatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.HelmetDrops;
import io.github.maltenn.skyblockultimate.api.skyblock.HelmetDrops.Outcome;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Reads the rare drops in chat, waits for the helmet and for the book that says which book it is, and fires
 * {@code drop.rare} and {@code drop.deleted}. The Collection log and Diana's loot count them too, so the reading does
 * not end with the drop alerts: {@link ChatAlerts} says and keeps what a drop means to the player while it is on.
 */
final class RareDrops implements Feature {
    static final SharedReading<RareDrops> READING = new SharedReading<>(RareDrops::new);
    static final SharedListener<Listener> ALERTS = new SharedListener<>();

    /** How long a book may take to arrive after its line. */
    private static final int BOOK_TICKS = 20;
    private static final long BOOK_MS = 1000;

    /** @param line the drop as it was won: twice as many when the helmet doubled it */
    record Drop(DropLine line, Outcome outcome, Optional<String> priceKey, OptionalDouble price, boolean shared, long at) {
        boolean doubled() {
            return outcome == Outcome.DOUBLED;
        }
    }

    /** The drop alerts. Both answers run after the trigger was fired. */
    interface Listener {
        /** The book of an unnamed line is known. */
        void book(DropLine line, String title, long at);

        /** Adds what only its own history knows to {@code fields}. */
        Runnable won(Drop drop, Map<String, Object> fields);

        Runnable deleted(DropLine line, OptionalDouble price);
    }

    private Values values;
    private Prices prices;
    private Triggers triggers;
    private InstantSource clock;
    private Scheduler scheduler;
    private HelmetDrops helmet;
    private final Deque<UnnamedBook> books = new ArrayDeque<>();
    private String lastBook;
    private long lastBookAt;
    /** Two unnamed books at once: which line is which book is a guess, so chat stays plain. */
    private long crowdedUntil;
    private Long sharedAt;
    private boolean betweenProfiles;
    /** Nothing can wait any longer: a warp ends the feature. */
    private boolean closing;

    private record UnnamedBook(DropLine line, Outcome outcome, long at) {}

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        prices = context.service(Prices.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        scheduler = context.scheduler();
        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            if (id.isEmpty()) settle();
            betweenProfiles = id.isEmpty();
            sharedAt = null;
        }));
        context.own(triggers.listen(Id.of("fishing.lootshare_received"), ignored -> sharedAt = clock.millis()));
        var dyes = new DyeFinds(context);
        context.own(chat.on(context.featureId(), ChatAlerts.RARE_DROP, m -> offer(DropLine.of(m), clock.millis())));
        context.own(chat.on(context.featureId(), DyePatterns.FOUND, m -> dye(dyes, m, false)));
        context.own(chat.on(context.featureId(), DyePatterns.SHARED, m -> dye(dyes, m, true)));
        context.on(ItemGained.class, this::gained);
        context.own((Subscription) this::unnamed);
        // Last, so that it closes first: what it still holds may be a book.
        helmet = HelmetDrops.open(context);
        // After the helmet's own: what it held may be a book.
        context.on(GameContextLeaving.class, ignored -> unnamed());
        context.own((Subscription) () -> {
            closing = true;
            dyes.close();
        });
    }

    /** What still waits for its helmet line or its book counts now, on the profile that is still known. */
    void settle() {
        if (helmet != null) helmet.settleAll();
        unnamed();
    }

    private void dye(DyeFinds dyes, TextMatch match, boolean shared) {
        long at = clock.millis();
        helmet.offer(match.group("dye"), settled -> dyes.found(match.group("player"),
                () -> drop(DropLine.dye(match), settled.outcome(), at, shared, false)));
    }

    /** Counted once the helmet and, for a book without a name, the book itself have had their say. */
    private void offer(DropLine line, long at) {
        helmet.offer(line.item(), settled -> {
            DropLine named = line.as(settled.item(), line.count());
            if (!DropNames.unnamedBook(named.item())) {
                if (DropNames.unnamedBook(line.item())) {
                    DropNames.bookTitle(named.item()).ifPresent(title -> bookWord(line, title, at));
                }
                drop(named, settled.outcome(), at, false, false);
                return;
            }
            var book = new UnnamedBook(named, settled.outcome(), at);
            // A slayer's line can come just after its book.
            if (books.isEmpty() && lastBook != null && at >= lastBookAt && at - lastBookAt <= BOOK_MS) {
                String key = lastBook;
                lastBook = null;
                name(book, key);
                return;
            }
            if (!books.isEmpty()) crowdedUntil = clock.millis() + 2 * BOOK_MS;
            books.addLast(book);
            if (closing) return;
            scheduler.after(BOOK_TICKS, () -> {
                if (books.remove(book)) drop(book.line, book.outcome, book.at, false, false);
            });
        });
    }

    private void gained(ItemGained event) {
        if (event.priceKey() == null || DropNames.titleOf(event.priceKey()).isEmpty()) return;
        if (books.isEmpty()) {
            lastBook = event.priceKey();
            lastBookAt = clock.millis();
        } else {
            name(books.removeFirst(), event.priceKey());
        }
    }

    private void name(UnnamedBook book, String priceKey) {
        String title = DropNames.titleOf(priceKey).orElseThrow();
        if (clock.millis() >= crowdedUntil) bookWord(book.line, title, book.at);
        drop(book.line.as(DropNames.BOOK + " (" + title + ")", book.line.count()), book.outcome, book.at, false, true);
    }

    private void unnamed() {
        while (!books.isEmpty()) {
            var book = books.removeFirst();
            drop(book.line, book.outcome, book.at, false, false);
        }
    }

    private void bookWord(DropLine line, String title, long at) {
        ALERTS.of(values).ifPresent(alerts -> alerts.book(line, title, at));
    }

    private void drop(DropLine dropped, Outcome outcome, long now, boolean lootshared, boolean namedByItem) {
        String item = dropped.item();
        if (betweenProfiles || item.isBlank()) return;
        var alerts = ALERTS.of(values);
        var id = DropNames.priceKey(dropped, prices);
        var price = id.map(prices::worthOf).orElse(OptionalDouble.empty());
        Map<String, Object> fields = new HashMap<>();
        fields.put("kind", dropped.kind());
        fields.put("item", item);
        fields.put("name", dropped.name());
        if (outcome == Outcome.DELETED) {
            // The player never had it: no drop.rare.
            var told = alerts.map(a -> a.deleted(dropped, price));
            fields.put("count", dropped.count());
            price.ifPresent(each -> fields.put("value", each * dropped.count()));
            triggers.fire(Id.of("drop.deleted"), Map.copyOf(fields));
            told.ifPresent(Runnable::run);
            return;
        }
        DropLine line = dropped.as(item, outcome.count(dropped.count()));
        boolean shared = lootshared || sharedAt != null && now >= sharedAt && now - sharedAt <= 3000 && !line.dug();
        line.petRarity().ifPresent(r -> fields.put("pet_rarity", r.display()));
        fields.put("doubled", outcome == Outcome.DOUBLED);
        fields.put("named_by_item", namedByItem);
        fields.put("line", line.raw());
        fields.put("rarity", line.rarity());
        fields.put("count", line.count());
        line.magicFind().ifPresent(n -> fields.put("magic_find", n));
        line.bonus().ifPresent(n -> fields.put("bonus", n));
        id.ifPresent(key -> fields.put("item_id", key));
        price.ifPresent(each -> {
            fields.put("price", each);
            fields.put("value", each * line.count());
        });
        fields.put("lootshare", shared);
        var told = alerts.map(a -> a.won(new Drop(line, outcome, id, price, shared, now), fields));
        triggers.fire(Id.of("drop.rare"), Map.copyOf(fields));
        told.ifPresent(Runnable::run);
    }
}
